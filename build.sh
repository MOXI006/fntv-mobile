#!/bin/bash
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
APP="$ROOT/app"
OUT="$ROOT/build"

TOOLCHAIN="${FNTV_TOOLCHAIN:-/d/fntv-tc}"
SDK="$TOOLCHAIN/sdk"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"

JAVA_HOME="${FNTV_JDK:-$TOOLCHAIN/jdk-17.0.20.1+1}"
if [ ! -x "$JAVA_HOME/bin/javac" ] && [ ! -x "$JAVA_HOME/bin/javac.exe" ]; then
    for d in "$TOOLCHAIN"/jdk-17*; do
        if [ -x "$d/bin/javac" ] || [ -x "$d/bin/javac.exe" ]; then
            JAVA_HOME="$d"
            break
        fi
    done
fi
JAVA="$JAVA_HOME/bin/java"
JAVAC="$JAVA_HOME/bin/javac"
JAR="$JAVA_HOME/bin/jar"
KEYTOOL="$JAVA_HOME/bin/keytool"

PY="${FNTV_PYTHON:-C:/Users/Administrator/.workbuddy-ai/binaries/python/versions/3.13.12/python.exe}"
if [ ! -x "$PY" ]; then
    for c in python3 python; do
        if command -v "$c" >/dev/null 2>&1; then
            PY="$(command -v "$c")"
            break
        fi
    done
fi

for need in "$BT/aapt2.exe" "$ANDROID_JAR" "$JAVAC" "$PY"; do
    if [ ! -e "$need" ]; then
        echo "缺少构建依赖: $need" >&2
        echo "用 FNTV_TOOLCHAIN / FNTV_JDK / FNTV_PYTHON 指到正确位置" >&2
        exit 1
    fi
done

VERSION_CODE=3
VERSION_NAME="$(sed -n 's/.*VERSION = "\([0-9.]*\)".*/\1/p' "$APP/src/com/fntv/mobile/MainActivity.java" | head -1)"
if [ -z "$VERSION_NAME" ]; then
    echo "取不到版本名（MainActivity.java 里的 VERSION 字段）" >&2
    exit 1
fi
echo "==> 版本 $VERSION_NAME ($VERSION_CODE)"

echo "==> 清理"
mkdir -p "$OUT"
find "$OUT" -mindepth 1 -delete
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "==> 1/7 编译资源"
sed -e "s/android:versionCode=\"[0-9]*\"/android:versionCode=\"$VERSION_CODE\"/" \
    -e "s/android:versionName=\"[^\"]*\"/android:versionName=\"$VERSION_NAME\"/" \
    "$APP/AndroidManifest.xml" > "$OUT/AndroidManifest.xml"
"$BT/aapt2.exe" compile --dir "$APP/res" -o "$OUT/res.zip"

echo "==> 2/7 链接资源与清单"
"$BT/aapt2.exe" link \
    -o "$OUT/base.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$OUT/AndroidManifest.xml" \
    -A "$APP/assets" \
    --java "$OUT/gen" \
    --min-sdk-version 26 \
    --target-sdk-version 34 \
    --version-code "$VERSION_CODE" \
    --version-name "$VERSION_NAME" \
    "$OUT/res.zip"

echo "==> 3/7 编译 Java"
find "$APP/src" "$OUT/gen" -name "*.java" | while IFS= read -r f; do
    printf '"%s"\n' "$(cygpath -m "$f")"
done > "$OUT/sources.txt"

LIBS="$ROOT/libs"
JARLIST="$OUT/libs.txt"
: > "$JARLIST"
if [ -d "$LIBS" ]; then
    find "$LIBS" -name "*.jar" | while IFS= read -r j; do
        printf '%s\n' "$(cygpath -m "$j")" >> "$JARLIST"
    done
fi
CP="$ANDROID_JAR"
while IFS= read -r j; do
    [ -n "$j" ] && CP="$CP;$j"
done < "$JARLIST"

"$JAVAC" -encoding UTF-8 -nowarn -source 8 -target 8 \
    -bootclasspath "$ANDROID_JAR" -classpath "$CP" \
    -d "$OUT/classes" @"$OUT/sources.txt"

echo "==> 4/7 打包 class 并转 dex"
"$JAR" cf "$OUT/classes.jar" -C "$OUT/classes" .
D8_INPUTS=("$OUT/classes.jar")
while IFS= read -r j; do
    [ -n "$j" ] && D8_INPUTS+=("$j")
done < "$JARLIST"
"$JAVA" -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
    --release --min-api 26 --lib "$ANDROID_JAR" \
    --output "$OUT/dex" "${D8_INPUTS[@]}"

echo "==> 5/7 合并 dex 和 native 库到 APK"
"$PY" "$ROOT/tools/add_dex.py" "$OUT/base.apk" "$OUT/dex/classes.dex" "$OUT/unsigned.apk" "$LIBS"

echo "==> 6/7 对齐"
"$BT/zipalign.exe" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "==> 7/7 签名"
KS="$ROOT/keystore/fntv.jks"
if [ ! -f "$KS" ]; then
    mkdir -p "$ROOT/keystore"
    "$KEYTOOL" -genkeypair -keystore "$KS" -alias fntv -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass fntv123456 -keypass fntv123456 \
        -dname "CN=FnTv Mobile, OU=Dev, O=FnTv, L=Beijing, ST=Beijing, C=CN" >/dev/null 2>&1
fi

mkdir -p "$ROOT/dist"
FINAL="$ROOT/dist/FnTvMobile_${VERSION_NAME}.apk"
rm -f "$FINAL"
"$JAVA" -jar "$BT/lib/apksigner.jar" sign \
    --ks "$KS" --ks-key-alias fntv \
    --ks-pass pass:fntv123456 --key-pass pass:fntv123456 \
    --out "$FINAL" "$OUT/aligned.apk"

echo ""
echo "==> 完成: $FINAL"
ls -lh "$FINAL"
"$JAVA" -jar "$BT/lib/apksigner.jar" verify --print-certs "$FINAL" | head -4

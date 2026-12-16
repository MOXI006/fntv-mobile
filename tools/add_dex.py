import os
import sys
import zipfile

src, dex, dst = sys.argv[1], sys.argv[2], sys.argv[3]
libs_dir = sys.argv[4] if len(sys.argv) > 4 else ""

so_files = []
if libs_dir and os.path.isdir(libs_dir):
    for root, _dirs, files in os.walk(libs_dir):
        for f in files:
            if not f.endswith(".so"):
                continue
            full = os.path.join(root, f)
            abi = os.path.basename(os.path.dirname(full))
            so_files.append((full, "lib/" + abi + "/" + f))

with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w") as zout:
    for info in zin.infolist():
        data = zin.read(info.filename)
        ct = info.compress_type
        if info.filename == "resources.arsc":
            ct = zipfile.ZIP_STORED
        zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        zi.compress_type = ct
        zi.external_attr = info.external_attr
        zi.internal_attr = info.internal_attr
        zi.create_system = info.create_system
        zout.writestr(zi, data)

    with open(dex, "rb") as f:
        dex_data = f.read()
    zi = zipfile.ZipInfo("classes.dex", date_time=(2024, 1, 1, 0, 0, 0))
    zi.compress_type = zipfile.ZIP_DEFLATED
    zi.external_attr = 0o644 << 16
    zout.writestr(zi, dex_data)

    for full, name in sorted(so_files):
        with open(full, "rb") as f:
            data = f.read()
        zi = zipfile.ZipInfo(name, date_time=(2024, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        zi.external_attr = 0o644 << 16
        zout.writestr(zi, data)

with zipfile.ZipFile(dst) as zf:
    names = zf.namelist()
    bad = zf.testzip()
print("entries:", len(names))
print("has classes.dex:", "classes.dex" in names)
print("has index.html:", "assets/www/index.html" in names)
print("has hls:", "assets/www/hls.min.js" in names)
print("native libs:", len([n for n in names if n.startswith("lib/")]))
print("zip integrity:", "ok" if bad is None else ("broken: " + bad))

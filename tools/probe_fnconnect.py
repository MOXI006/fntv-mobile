import hashlib
import http.cookiejar
import json
import random
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

AUTHX_PREFIX = "NDzZTVxnRKP8Z0jXg1VAMonaG8akvh"
API_SECRET = "16CCEB3D-AB42-077D-36A1-F355324E4237"
FN_CONNECT_API_KEY = "zIGtkc3dqZnJpd29qZXJqa2w7c"

LOCATOR = "https://fnos.net/api/v1/fn/con"
APP_PATH = "/v/"
UA = ("Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36")

def md5(s):
    return hashlib.md5(s.encode("utf-8")).hexdigest()

def sha256(s):
    return hashlib.sha256(s.encode("utf-8")).hexdigest()

def authx(path, sig_data, secret=API_SECRET):
    nonce = str(100000 + random.randint(0, 899999))
    ts = str(int(time.time() * 1000))
    raw = "_".join([AUTHX_PREFIX, path, nonce, ts, md5(sig_data), secret])
    return "nonce=%s&timestamp=%s&sign=%s" % (nonce, ts, md5(raw))

def dump(label, status, body, limit=400):
    print("== %s ==" % label)
    print("HTTP", status)
    print(body[:limit])
    print()

def step1_locate(fnid):
    body = json.dumps({"fnId": fnid}, separators=(",", ":"))
    ts = str(int(time.time() * 1000))
    req = urllib.request.Request(LOCATOR, data=body.encode(), method="POST")
    req.add_header("Accept", "application/json, text/plain, */*")
    req.add_header("Content-Type", "application/json")
    req.add_header("authx", authx("/api/v1/fn/con", body, FN_CONNECT_API_KEY))
    req.add_header("fn-sign", sha256("trim_connect`%s`%s`anna" % (fnid, ts)))
    req.add_header("User-Agent", UA)
    with urllib.request.urlopen(req, timeout=15) as r:
        raw = r.read().decode("utf-8", "replace")
        status = r.status
    data = json.loads(raw)
    dump("1 定位 fn/con", status, raw)
    if str(data.get("code")) != "0":
        raise SystemExit("定位失败：%s" % raw)
    return data.get("data") or {}

def step2_activate(opener, fnid, relay):
    url = "https://%s%s" % (relay, APP_PATH)
    req = urllib.request.Request(url)
    req.add_header("Accept", "text/html,application/xhtml+xml")
    req.add_header("Origin", "https://fnos.net")
    req.add_header("Referer", "https://fnos.net/%s%s" % (fnid, APP_PATH))
    req.add_header("User-Agent", UA)
    with opener.open(req, timeout=20) as r:
        body = r.read().decode("utf-8", "replace")
        status = r.status
    dump("2 激活 relay", status, "title/len: %s / %d" % (
        body.split("<title>")[1].split("</title>")[0] if "<title>" in body else "?", len(body)))
    return "https://%s" % relay

def step3_login(opener, base, user, pw):
    path = "/v/api/v1/login"
    body = json.dumps({"app_name": "trimemedia-web", "username": user, "password": pw},
                      separators=(",", ":"))
    req = urllib.request.Request(base + path, data=body.encode(), method="POST")
    req.add_header("Content-Type", "application/json")
    req.add_header("Accept-Encoding", "identity")
    req.add_header("authx", authx(path, body))
    req.add_header("x-trim-client", "web")
    req.add_header("x-trim-client-version", "608")
    req.add_header("User-Agent", UA)
    with opener.open(req, timeout=20) as r:
        raw = r.read().decode("utf-8", "replace")
        status = r.status
    try:
        d = json.loads(raw)
    except Exception:
        dump("3 登录", status, raw)
        raise SystemExit("登录返回不是 JSON")
    ok = str(d.get("code")) == "0"
    tok = (d.get("data") or {}).get("token") or (d.get("data") or {}).get("user_token") or ""
    print("== 3 登录 ==")
    print("HTTP", status, "code=", d.get("code"), "msg=", d.get("msg"))
    print("token:", (tok[:16] + "…") if tok else "(无)")
    print()
    return ok, tok, raw

def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    fnid = sys.argv[1]
    user = sys.argv[2] if len(sys.argv) > 2 else ""
    pw = sys.argv[3] if len(sys.argv) > 3 else ""

    cj = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cj))

    data = step1_locate(fnid)
    relays = [r for r in (data.get("fn") or []) if isinstance(r, str)]
    lan = data.get("ipv4") or []
    ports = data.get("port") or {}
    print("relay 候选:", relays)
    print("局域网:", lan, "端口:", ports)
    print()
    if not relays:
        raise SystemExit("没有 relay 地址")

    base = step2_activate(opener, fnid, relays[0])
    print("base =", base)
    print("cookies:", [(c.name, c.value[:12]) for c in cj])
    print()

    if user and pw:
        ok, tok, _ = step3_login(opener, base, user, pw)
        print("结论:", "登录成功" if ok else "登录失败")
        if not ok:
            raise SystemExit(1)
    else:
        print("（没给账号密码，跳过登录）")

if __name__ == "__main__":
    main()

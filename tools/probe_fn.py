import hashlib, json, os, random, sys, time
import urllib.request, urllib.error

API_KEY = "NDzZTVxnRKP8Z0jXg1VAMonaG8akvh"
API_SECRET = "16CCEB3D-AB42-077D-36A1-F355324E4237"

BASE = os.environ.get("FN_BASE", "http://192.168.1.10:5666")

def md5(s):
    return hashlib.md5(s.encode("utf-8")).hexdigest()

def authx(path, sig_data):
    nonce = str(100000 + random.randint(0, 899999))
    ts = str(int(time.time() * 1000))
    raw = "_".join([API_KEY, path, nonce, ts, md5(sig_data), API_SECRET])
    return "nonce=%s&timestamp=%s&sign=%s" % (nonce, ts, md5(raw))

def call(method, path, body=None, cookie="mode=relay"):
    data = None
    if body is not None:
        data = json.dumps(body, separators=(",", ":")).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Authx", authx(path, "" if body is None else json.dumps(body, separators=(",", ":"))))
    req.add_header("Content-Type", "application/json")
    req.add_header("Accept-Encoding", "identity")
    req.add_header("Cookie", cookie)
    req.add_header("x-trim-client", "web")
    req.add_header("x-trim-client-version", "608")
    req.add_header("User-Agent", "Mozilla/5.0 FnTvMobile/probe")
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:
        return "ERR", "%s: %s" % (type(e).__name__, e)

if __name__ == "__main__":
    print("== sys/config (signed) ==")
    s, b = call("GET", "/v/api/v1/sys/config")
    print(s, b[:800])
    print()

    if len(sys.argv) > 1 and sys.argv[1] == "login":
        user = sys.argv[2] if len(sys.argv) > 2 else "admin"
        pw = sys.argv[3] if len(sys.argv) > 3 else ""
        print("== login %s ==" % user)
        s, b = call("POST", "/v/api/v1/login",
                    {"app_name": "trimemedia-web", "username": user, "password": pw})
        print(s, b[:800])

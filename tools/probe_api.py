import json
import os
import sys
import urllib.error
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from probe_fn import BASE, authx

USER = os.environ.get("FN_USER", "admin")
PW = os.environ.get("FN_PASS", "")
TOKEN = None

if not PW:
    raise SystemExit("请先设置环境变量 FN_PASS（和可选的 FN_USER / FN_BASE）")

def call(method, path, body=None, token=None):
    data = None
    if body is not None:
        data = json.dumps(body, separators=(",", ":")).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Authx", authx(path, "" if body is None else json.dumps(body, separators=(",", ":"))))
    req.add_header("Content-Type", "application/json")
    req.add_header("Accept-Encoding", "identity")
    req.add_header("Cookie", "mode=relay")
    req.add_header("x-trim-client", "web")
    req.add_header("x-trim-client-version", "608")
    req.add_header("User-Agent", "Mozilla/5.0 FnTvMobile/probe")
    if token:
        req.add_header("Authorization", token)
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:
        return "ERR", "%s: %s" % (type(e).__name__, e)

def api(method, path, body=None):
    s, b = call(method, path, body, TOKEN)
    try:
        return s, json.loads(b)
    except Exception:
        return s, b

def brief(o, n=600):
    return json.dumps(o, ensure_ascii=False)[:n]

if __name__ == "__main__":
    s, b = call("POST", "/v/api/v1/login",
                {"app_name": "trimemedia-web", "username": USER, "password": PW})
    r = json.loads(b)
    TOKEN = ((r or {}).get("data") or {}).get("token")
    print("login", s, "token?", bool(TOKEN))

    s, r = api("GET", "/v/api/v1/user/info")
    print("\n== user/info ==", s, brief(r, 700))

    s, r = api("GET", "/v/api/v1/mediadb/list")
    libs = (r or {}).get("data") or []
    print("\n== mediadb/list ==", s, "n=", len(libs))
    if libs:
        print("  keys:", list(libs[0].keys()))
        print("  sample:", brief(libs[0], 600))

    s, r = api("GET", "/v/api/v1/mediadb/sum")
    print("\n== mediadb/sum ==", s, brief(r, 600))

    s, r = api("GET", "/v/api/v1/play/list")
    pl = (r or {}).get("data") or []
    print("\n== play/list ==", s, "n=", len(pl))
    if pl:
        print("  keys:", list(pl[0].keys()))
        print("  sample:", brief(pl[0], 1200))

    if not libs:
        sys.exit(0)

    guid = libs[0].get("guid")
    print("\n### 用库 %s (%s) 试 item/list 排序" % (libs[0].get("name"), guid))
    for col in ("sort_title", "add_time", "create_time", "update_time", "sort_rating", "year"):
        s, r = api("POST", "/v/api/v1/item/list",
                   {"parent_guid": guid, "exclude_folder": 1,
                    "sort_column": col, "sort_type": "DESC"})
        d = (r or {}).get("data") or {}
        lst = d.get("list") or []
        print("  %-12s -> %s total=%s list=%s %s" % (
            col, s, d.get("total"), len(lst),
            ("first=" + str(lst[0].get("title"))) if lst else brief(r, 200)))
        if col == "sort_title" and lst:
            print("    item keys:", list(lst[0].keys()))
            print("    sample:", brief(lst[0], 1200))

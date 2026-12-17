import json
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse, parse_qs

ROOT = Path(__file__).resolve().parent.parent
WWW = ROOT / "app" / "assets" / "www"

TITLES = ["星际穿越", "沙丘 2", "繁花", "漫长的季节", "奥本海默", "坠落的审判", "三体", "看不见的客人",
          "宇宙探索编辑部", "海边的曼彻斯特", "沙丘", "请以你的名字呼唤我"]
KINDS = ["Movie", "Movie", "TV", "TV", "Movie", "Movie", "TV", "Movie", "Movie", "Movie", "Movie", "Movie"]

LIBS = [
    {"guid": "lib_movie", "title": "电影", "category": "Movies"},
    {"guid": "lib_tv", "title": "电视剧", "category": "TV Shows"},
    {"guid": "lib_anime", "title": "动漫", "category": "Anime"},
]

NATIVE_STUB = """
<script>
window.Native = {
  getConfig: function () {
    if (new URLSearchParams(location.search).get('setup')) {
      return JSON.stringify({
        baseUrl: '', token: '', account: '', mode: '', fnid: '', serverName: '',
        hasToken: false, version: '1.0.0',
        history: [{ baseUrl: 'http://192.168.1.10:5666', account: 'demo', mode: 'lan' }]
      });
    }
    return JSON.stringify({
      baseUrl: 'http://192.168.1.10:5666', token: 'mock-token', account: 'demo',
      mode: 'lan', fnid: '', serverName: '我的飞牛 NAS', hasToken: true,
      version: '1.0.0', history: []
    });
  },
  saveConfig: function () {}, clearConfig: function () {},
  setLandscape: function () {}, setKeepAwake: function () {}, setImmersiveUi: function () {},
  startFnIdLogin: function () {}, toast: function (m) { console.log('toast:', m); },
  openExternal: function () {}, restart: function () {}, version: function () { return '1.1.0'; },
  danmuConfig: function () {
    var d = window.__danmu || (window.__danmu = { on: true, saved: '' });
    return JSON.stringify({ on: d.on, url: d.saved || 'http://192.168.1.10:9321', saved: d.saved });
  },
  setDanmuConfig: function (j) {
    var d = window.__danmu || (window.__danmu = { on: true, saved: '' });
    try {
      var o = JSON.parse(j || '{}');
      if (o.hasOwnProperty('on')) d.on = !!o.on;
      if (o.hasOwnProperty('url')) d.saved = String(o.url || '');
    } catch (e) { }
    console.log('setDanmuConfig:', j);
  }
};
(function () {
  var auto = new URLSearchParams(location.search).get('auto');
  var diag = new URLSearchParams(location.search).get('diag');
  if (diag) {
    setTimeout(function () {
      var tb = document.querySelector('.tabbar');
      var head = document.querySelector('.section-head');
      var btn = document.querySelector('.tabbar button');
      document.title = 'DIAG ' + JSON.stringify({
        iw: window.innerWidth,
        bodyW: document.body.scrollWidth,
        appW: document.getElementById('app').scrollWidth,
        tabW: tb ? tb.getBoundingClientRect().width : -1,
        tabScrollW: tb ? tb.scrollWidth : -1,
        btns: document.querySelectorAll('.tabbar button').length,
        btnW: btn ? btn.getBoundingClientRect().width : -1,
        headW: head ? head.getBoundingClientRect().width : -1,
        headScrollW: head ? head.scrollWidth : -1
      });
    }, 2500);
    return;
  }
  if (!auto) return;
  function q(s) { return document.querySelector(s); }
  setTimeout(function () {
    if (auto === 'me') { var t = q('[data-tab="me"]'); if (t) t.click(); return; }
    if (auto === 'search') { var t2 = q('[data-tab="search"]'); if (t2) t2.click(); return; }
    if (auto === 'lib') {
      var tb = q('[data-tab="lib"]'); if (tb) tb.click();
      setTimeout(function () { var r = q('[data-lib]'); if (r) r.click(); }, 700);
      return;
    }
    var card = q('[data-item]');
    if (!card) return;
    card.click();
    if (auto === 'player') {
      setTimeout(function () {
        var b = q('#btnPlay');
        if (b) b.click();
        setTimeout(fakeVideo, 1600);
      }, 900);
    }
  }, 1600);

  function fakeVideo() {
    var l = q('#pLoading'); if (l) l.classList.add('hidden');
    var v = q('#video');
    if (!v) return;
    try {
      Object.defineProperty(v, 'duration', { value: 7200, configurable: true });
      Object.defineProperty(v, 'currentTime', { value: 1830, writable: true, configurable: true });
    } catch (e) {}
    var f = q('#pFill'); if (f) f.style.width = '25.4%';
    var k = q('#pKnob'); if (k) k.style.left = '25.4%';
    var c = q('#pCur'); if (c) c.textContent = '30:30';
    var d = q('#pDur'); if (d) d.textContent = '2:00:00';
  }
})();
</script>
"""

def item(lib, i):
    t = TITLES[i % len(TITLES)]
    kind = KINDS[i % len(KINDS)]
    return {
        "guid": "%s_%d" % (lib, i),
        "title": t,
        "type": kind,
        "poster": "/poster/%d.jpg" % (i % 12),
        "posters": "/poster/%d.jpg" % (i % 12),
        "vote_average": "%.1f" % (7 + (i % 3) * 0.6),
        "runtime": 100 + i * 3,
        "duration": 7200,
        "watched_ts": (i * 420) if i % 3 == 0 else 0,
        "watched": 1 if i % 4 == 0 else 0,
        "is_watched": 1 if i % 4 == 0 else 0,
        "number_of_episodes": 12 if kind == "TV" else 0,
        "overview": "在不久的未来，人类为了寻找新的家园，穿越虫洞前往遥远星系。这是一段关于时间、亲情与选择的旅程。",
        "air_date": "2024-0%d-01" % (1 + i % 9),
        "backdrops": "/poster/%d.jpg" % (i % 12),
    }

class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        pass

    def send_json(self, obj, code=200):
        data = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def send_ok(self, data):
        self.send_json({"code": 0, "msg": "", "data": data})

    def send_bytes(self, data, ctype):
        self.send_response(200)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def poster_svg(self, idx):
        palette = [("#1f3a6e", "#3d8bff"), ("#4a2b5c", "#a06bff"), ("#1d4a3f", "#3fbf8f"),
                   ("#5c2b2b", "#ff7a59"), ("#2b3a5c", "#5b9bff"), ("#3f3a1d", "#d4b13f")]
        a, b = palette[idx % len(palette)]
        svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="300" height="450" viewBox="0 0 300 450">'
               '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">'
               '<stop offset="0" stop-color="%s"/><stop offset="1" stop-color="%s"/></linearGradient></defs>'
               '<rect width="300" height="450" fill="url(#g)"/>'
               '<circle cx="150" cy="190" r="46" fill="rgba(255,255,255,0.16)"/>'
               '<path d="M136 166 L136 214 L176 190 Z" fill="rgba(255,255,255,0.9)"/>'
               '<text x="150" y="300" font-family="sans-serif" font-size="26" fill="rgba(255,255,255,0.9)" '
               'text-anchor="middle">%s</text></svg>') % (a, b, TITLES[idx % len(TITLES)])
        return svg.encode("utf-8")

    def do_POST(self):
        u = urlparse(self.path)
        length = int(self.headers.get("Content-Length") or 0)
        if length:
            self.rfile.read(length)
        self.route(u, post=True)

    def do_GET(self):
        u = urlparse(self.path)
        self.route(u, post=False)

    def route(self, u, post):
        p = u.path

        if p == "/__log":
            self.send_json({"lines": [
                "21:03:11 GET /v/api/v1/sys/config -> 200",
                "21:03:11 GET /v/api/v1/mediadb/list -> 200",
                "21:03:14 POST /v/api/v1/play/info -> 200  |  {\"item_guid\":\"x\"}",
                "21:03:14 GET /v/api/v1/stream/list/x?before_play=1 -> 200  |  before_play=1",
                "21:03:15 POST /v/api/v1/play/play -> 200  |  {\"media_guid\":\"m1\",...}",
            ]})
            return

        if p.startswith("/v/api/v1/sys/img"):
            idx = 0
            try:
                idx = int(p.rsplit("/", 1)[-1].split(".")[0])
            except Exception:
                pass
            self.send_bytes(self.poster_svg(idx), "image/svg+xml")
            return

        if p == "/v/api/v1/play/list":
            self.send_ok([dict(item("lib_movie", i), parent_guid="lib_movie_%d" % i) for i in (0, 4, 6)])
            return

        if p == "/v/api/v1/mediadb/list":
            self.send_ok(LIBS)
            return

        if p == "/v/api/v1/item/list":
            lib = (u.query or "")
            self.send_ok({"list": [item("x", i) for i in range(18)], "total": 18})
            return

        if p.startswith("/v/api/v1/item/"):
            guid = p.rsplit("/", 1)[-1]
            base = dict(item("x", abs(hash(guid)) % 12))
            base["guid"] = guid
            self.send_ok(base)
            return

        if p.startswith("/v/api/v1/episode/list/"):
            self.send_ok([{"guid": "ep_%d" % i, "title": "第 %d 集" % (i + 1), "episode_number": i + 1,
                           "duration": 2700, "watched_ts": 600 if i == 0 else 0} for i in range(12)])
            return

        if p.startswith("/v/api/v1/season/list/"):
            self.send_ok([{"guid": "season_1", "title": "第 1 季", "season_number": 1}])
            return

        if p == "/v/api/v1/play/info":
            self.send_ok({
                "ts": 1830,
                "play_config": {"skip_opening": 95, "skip_ending": 6900},
                "item": {"guid": "x", "title": "星际穿越", "duration": 7200},
            })
            return

        if p.startswith("/v/api/v1/stream/list/"):
            self.send_ok({
                "files": [{"guid": "m1", "path": "/vol1/1000/media/movie.mkv"}],
                "video_streams": [{"guid": "v1", "codec_name": "hevc", "bps": 8000000,
                                   "resolution_type": "1080p"}],
                "audio_streams": [{"guid": "a1", "codec_name": "aac", "channels": 2}],
                "subtitle_streams": [],
            })
            return

        if p == "/v/api/v1/play/quality":
            self.send_ok([{"resolution": "1080p", "bitrate": 8000000},
                          {"resolution": "720p", "bitrate": 3000000}])
            return

        if p == "/v/api/v1/play/play":
            self.send_ok({"play_link": "/mock/stream.m3u8"})
            return

        if p in ("/v/api/v1/play/record", "/v/api/v1/user/info", "/v/api/v1/login"):
            self.send_ok({})
            return

        if p == "/v/api/v1/sys/config":
            self.send_ok({"server_name": "我的飞牛 NAS"})
            return

        if p.startswith("/mock/"):
            self.send_bytes(b"#EXTM3U\n#EXT-X-VERSION:3\n", "application/vnd.apple.mpegurl")
            return

        name = "index.html" if p == "/" else p.lstrip("/")
        f = WWW / name
        if not f.exists() or not f.is_file():
            self.send_json({"code": 404, "msg": "not found"}, 404)
            return
        data = f.read_bytes()
        if name == "index.html":
            data = data.decode("utf-8").replace(
                '<script src="app.js"></script>',
                NATIVE_STUB + '<script src="app.js"></script>'
            ).encode("utf-8")
        ctype = {
            ".html": "text/html; charset=utf-8",
            ".js": "application/javascript; charset=utf-8",
            ".css": "text/css; charset=utf-8",
            ".svg": "image/svg+xml",
        }.get(f.suffix, "application/octet-stream")
        self.send_bytes(data, ctype)

def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8899
    srv = ThreadingHTTPServer(("127.0.0.1", port), Handler)
    print("preview: http://127.0.0.1:%d/" % port)
    srv.serve_forever()

if __name__ == "__main__":
    main()

const { execFile } = require('child_process');
const ADB = 'D:/Program Files/leidian/LDPlayer14/adb.exe';
const tapX = process.argv[2] || '800';
const tapY = process.argv[3] || '2100';

function sh(c, a) { return new Promise((r, j) => execFile(c, a, (e, o) => e ? j(e) : r(o))); }
async function getWs() {
  const l = await (await fetch('http://127.0.0.1:9222/json')).json();
  return l.filter(x => x.type === 'page')[0].webSocketDebuggerUrl;
}
function connect(url) {
  return new Promise((res, rej) => {
    const ws = new WebSocket(url); let id = 0; const p = new Map();
    ws.onopen = () => res({ send(m, pr) { return new Promise((ok, bad) => { const i = ++id; p.set(i, { ok, bad }); ws.send(JSON.stringify({ id: i, method: m, params: pr || {} })); }); }, close() { ws.close(); } });
    ws.onerror = rej;
    ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id && p.has(m.id)) { const q = p.get(m.id); p.delete(m.id); m.error ? q.bad(new Error(JSON.stringify(m.error))) : q.ok(m.result); } };
  });
}

const INJECT = `
(function(){
  window.__t = [];
  var shell = document.querySelector('#app > .shell');
  var on = true;
  function tx(el){
    if (!el) return null;
    var m = getComputedStyle(el).transform;
    if (!m || m === 'none') return 0;
    var p = m.match(/matrix\\(([^)]+)\\)/);
    if (!p) return 0;
    return +(+p[1].split(',')[4]).toFixed(2);
  }
  var lastShell = shell;
  function tick(t){
    if (!on) return;
    var g = document.querySelector('.page-ghost');
    var imgs = g ? g.querySelectorAll('img') : [];
    var broken = 0;
    for (var i=0;i<imgs.length;i++){ if (!imgs[i].complete || !imgs[i].naturalWidth) broken++; }
    window.__t.push({
      t: +t.toFixed(1),
      sh: tx(document.querySelector('#app > .shell')),
      gh: tx(g),
      n: imgs.length,
      broken: broken
    });
    requestAnimationFrame(tick);
  }
  requestAnimationFrame(tick);
  'ok';
})();
`;

(async () => {
  const ws = await connect(await getWs());
  await ws.send('Runtime.enable');
  await ws.send('Runtime.evaluate', { expression: INJECT, returnByValue: true });
  await new Promise(r => setTimeout(r, 300));
  await sh(ADB, ['shell', 'input', 'tap', tapX, tapY]);
  await new Promise(r => setTimeout(r, 1000));
  const r = await ws.send('Runtime.evaluate', {
    expression: 'window.__t;',
    returnByValue: true
  });
  const rows = r.result.value || [];
  const first = rows.findIndex(x => x.gh !== null && x.gh !== 0 || x.sh !== 0);
  const base = rows[0] ? rows[0].t : 0;
  const seg = rows.filter(x => x.t >= base + (rows[Math.max(0, first - 3)] ? rows[Math.max(0, first - 3)].t - base : 0));
  console.log('t(ms)  shellX  ghostX  ghostImg  未加载');
  seg.forEach(x => {
    console.log(String((x.t - base).toFixed(0)).padStart(5), String(x.sh).padStart(7), String(x.gh).padStart(7), String(x.n).padStart(8), String(x.broken).padStart(7));
  });
  ws.close();
})().catch(e => { console.error('ERR', e.message); process.exit(1); });

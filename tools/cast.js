const { execFile } = require('child_process');
const fs = require('fs');
const path = require('path');
const ADB = 'D:/Program Files/leidian/LDPlayer14/adb.exe';
const tapX = process.argv[2] || '800';
const tapY = process.argv[3] || '2100';
const prefix = process.argv[4] || 'cast';

function sh(c, a) { return new Promise((r, j) => execFile(c, a, (e, o) => e ? j(e) : r(o))); }
async function getWs() {
  const l = await (await fetch('http://127.0.0.1:9222/json')).json();
  return l.filter(x => x.type === 'page')[0].webSocketDebuggerUrl;
}
function connect(url, onEvent) {
  return new Promise((res, rej) => {
    const ws = new WebSocket(url); let id = 0; const p = new Map();
    ws.onopen = () => res({ send(m, pr) { return new Promise((ok, bad) => { const i = ++id; p.set(i, { ok, bad }); ws.send(JSON.stringify({ id: i, method: m, params: pr || {} })); }); }, close() { ws.close(); } });
    ws.onerror = rej;
    ws.onmessage = e => {
      const m = JSON.parse(e.data);
      if (m.id && p.has(m.id)) { const q = p.get(m.id); p.delete(m.id); m.error ? q.bad(new Error(JSON.stringify(m.error))) : q.ok(m.result); }
      else if (m.method && onEvent) onEvent(m.method, m.params);
    };
  });
}

(async () => {
  const outDir = path.join(__dirname, '..', 'shots');
  const frames = [];
  let t0 = 0;
  const ws = await connect(await getWs(), (method, params) => {
    if (method === 'Page.screencastFrame') {
      frames.push({ t: Date.now() - t0, data: params.data });
      ws.send('Page.screencastFrameAck', { sessionId: params.sessionId });
    }
  });
  await ws.send('Page.enable');
  await ws.send('Page.startScreencast', { format: 'png', everyNthFrame: 1, maxWidth: 720, maxHeight: 1280 });
  await new Promise(r => setTimeout(r, 200));
  t0 = Date.now();
  if (tapX === 'back') { await sh(ADB, ['shell', 'input', 'keyevent', '4']); }
  else { await sh(ADB, ['shell', 'input', 'tap', tapX, tapY]); }
  await new Promise(r => setTimeout(r, 900));
  await ws.send('Page.stopScreencast');
  ws.close();

  console.log('帧数', frames.length);
  frames.forEach((f, i) => {
    const name = `${prefix}_${String(i).padStart(2, '0')}_${f.t}ms.png`;
    fs.writeFileSync(path.join(outDir, name), Buffer.from(f.data, 'base64'));
    console.log(i, f.t + 'ms');
  });
})().catch(e => { console.error('ERR', e.message); process.exit(1); });

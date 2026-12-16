const http = require('http');

function getTargets() {
    return new Promise(function (resolve, reject) {
        http.get('http://127.0.0.1:9222/json', function (res) {
            let buf = '';
            res.on('data', function (c) { buf += c; });
            res.on('end', function () {
                try { resolve(JSON.parse(buf)); } catch (e) { reject(e); }
            });
        }).on('error', reject);
    });
}

function connect(url) {
    const net = require('net');
    const crypto = require('crypto');
    const u = new URL(url);
    return new Promise(function (resolve, reject) {
        const sock = net.connect(Number(u.port), u.hostname, function () {
            const key = crypto.randomBytes(16).toString('base64');
            sock.write(
                'GET ' + u.pathname + ' HTTP/1.1\r\n' +
                'Host: ' + u.host + '\r\n' +
                'Upgrade: websocket\r\n' +
                'Connection: Upgrade\r\n' +
                'Sec-WebSocket-Key: ' + key + '\r\n' +
                'Sec-WebSocket-Version: 13\r\n\r\n'
            );
            let handshake = Buffer.alloc(0);
            function onData(d) {
                handshake = Buffer.concat([handshake, d]);
                const idx = handshake.indexOf('\r\n\r\n');
                if (idx < 0) { return; }
                sock.removeListener('data', onData);
                const head = handshake.slice(0, idx).toString();
                if (head.indexOf('101') < 0) { reject(new Error(head)); return; }
                let rest = handshake.slice(idx + 4);
                const api = makeApi(sock);
                if (rest.length) { api._feed(rest); }
                sock.on('data', function (d) { api._feed(d); });
                resolve(api);
            }
            sock.on('data', onData);
        });
        sock.on('error', reject);
    });
}

function makeApi(sock) {
    let buf = Buffer.alloc(0);
    const waiters = {};
    let nextId = 1;
    const api = {
        _feed(d) {
            buf = Buffer.concat([buf, d]);
            while (buf.length >= 2) {
                const b1 = buf[1];
                let len = b1 & 0x7f;
                let off = 2;
                if (len === 126) {
                    if (buf.length < 4) { return; }
                    len = buf.readUInt16BE(2); off = 4;
                } else if (len === 127) {
                    if (buf.length < 10) { return; }
                    len = Number(buf.readBigUInt64BE(2)); off = 10;
                }
                if (buf.length < off + len) { return; }
                const payload = buf.slice(off, off + len).toString('utf8');
                buf = buf.slice(off + len);
                let msg;
                try { msg = JSON.parse(payload); } catch (e) { continue; }
                if (msg.id && waiters[msg.id]) {
                    waiters[msg.id](msg);
                    delete waiters[msg.id];
                }
            }
        },
        send(method, params) {
            const id = nextId++;
            const body = JSON.stringify({ id: id, method: method, params: params || {} });
            const data = Buffer.from(body, 'utf8');
            const mask = require('crypto').randomBytes(4);
            let header;
            if (data.length < 126) {
                header = Buffer.alloc(6);
                header[1] = 0x80 | data.length;
            } else if (data.length < 65536) {
                header = Buffer.alloc(8);
                header[1] = 0x80 | 126;
                header.writeUInt16BE(data.length, 2);
            } else {
                header = Buffer.alloc(14);
                header[1] = 0x80 | 127;
                header.writeBigUInt64BE(BigInt(data.length), 2);
            }
            header[0] = 0x81;
            mask.copy(header, header.length - 4);
            const masked = Buffer.alloc(data.length);
            for (let i = 0; i < data.length; i++) { masked[i] = data[i] ^ mask[i % 4]; }
            sock.write(Buffer.concat([header, masked]));
            return new Promise(function (resolve) { waiters[id] = resolve; });
        },
        close() { try { sock.destroy(); } catch (e) {} }
    };
    return api;
}

(async function () {
    const expr = process.argv[2];
    if (!expr) { console.error('用法: node cdp_eval.js "<js>"'); process.exit(1); }
    const targets = await getTargets();
    const page = targets.filter(function (t) { return t.type === 'page'; })[0];
    if (!page) { console.error('没有找到页面'); process.exit(1); }
    const api = await connect(page.webSocketDebuggerUrl);
    const r = await api.send('Runtime.evaluate', {
        expression: expr, returnByValue: true, awaitPromise: true
    });
    api.close();
    if (r.result && r.result.exceptionDetails) {
        console.log('EXCEPTION: ' + JSON.stringify(r.result.exceptionDetails));
    } else {
        const v = r.result && r.result.result;
        console.log(typeof v.value === 'string' ? v.value : JSON.stringify(v, null, 1));
    }
    process.exit(0);
})().catch(function (e) { console.error('ERR ' + e.message); process.exit(1); });

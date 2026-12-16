import base64
import json
import os
import socket
import struct
import sys
import urllib.request

HOST, PORT = "127.0.0.1", 9222

def targets():
    r = urllib.request.urlopen(f"http://{HOST}:{PORT}/json", timeout=5)
    return json.loads(r.read().decode("utf-8"))

def ws_connect(path):
    s = socket.create_connection((HOST, PORT), timeout=90)
    s.settimeout(90)
    key = base64.b64encode(os.urandom(16)).decode()
    req = (
        f"GET {path} HTTP/1.1\r\n"
        f"Host: {HOST}:{PORT}\r\n"
        "Upgrade: websocket\r\n"
        "Connection: Upgrade\r\n"
        f"Sec-WebSocket-Key: {key}\r\n"
        "Sec-WebSocket-Version: 13\r\n\r\n"
    )
    s.sendall(req.encode())
    buf = b""
    while b"\r\n\r\n" not in buf:
        chunk = s.recv(4096)
        if not chunk:
            raise RuntimeError("握手失败")
        buf += chunk
    head = buf.split(b"\r\n\r\n")[0].decode("utf-8", "replace")
    if "101" not in head.split("\r\n")[0]:
        raise RuntimeError("握手被拒: " + head.split("\r\n")[0])
    return s, buf.split(b"\r\n\r\n", 1)[1]

def send_text(s, text):
    data = text.encode("utf-8")
    header = bytearray([0x81])
    n = len(data)
    if n < 126:
        header.append(0x80 | n)
    elif n < 65536:
        header.append(0x80 | 126)
        header += struct.pack(">H", n)
    else:
        header.append(0x80 | 127)
        header += struct.pack(">Q", n)
    mask = os.urandom(4)
    header += mask
    masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
    s.sendall(bytes(header) + masked)

def recv_frame(s, pending):
    def need(n):
        nonlocal pending
        while len(pending) < n:
            chunk = s.recv(65536)
            if not chunk:
                raise RuntimeError("连接关闭")
            pending += chunk
        out, pending = pending[:n], pending[n:]
        return out

    b0, b1 = need(2)
    fin = b0 & 0x80
    opcode = b0 & 0x0F
    length = b1 & 0x7F
    if length == 126:
        length = struct.unpack(">H", need(2))[0]
    elif length == 127:
        length = struct.unpack(">Q", need(8))[0]
    payload = need(length)
    return fin, opcode, payload, pending

def recv_text(s, pending):
    out = b""
    while True:
        fin, opcode, payload, pending = recv_frame(s, pending)
        if opcode == 0x8:
            raise RuntimeError("服务端关闭")
        if opcode == 0x9:
            continue
        out += payload
        if fin:
            return out.decode("utf-8", "replace"), pending

def main():
    expr = sys.argv[1]
    page = next(t for t in targets() if t.get("type") == "page")
    s, pending = ws_connect(page["webSocketDebuggerUrl"].split(str(PORT), 1)[1])
    msg = {
        "id": 1,
        "method": "Runtime.evaluate",
        "params": {
            "expression": expr,
            "returnByValue": True,
            "awaitPromise": True,
        },
    }
    send_text(s, json.dumps(msg))
    for _ in range(60):
        text, pending = recv_text(s, pending)
        try:
            obj = json.loads(text)
        except Exception:
            continue
        if obj.get("id") != 1:
            continue
        res = obj.get("result", {})
        if "exceptionDetails" in res:
            print("EXCEPTION:", json.dumps(res["exceptionDetails"], ensure_ascii=False)[:600])
            return
        print(json.dumps(res.get("result", {}).get("value"), ensure_ascii=False, indent=1))
        return
    print("(没有拿到结果)")

if __name__ == "__main__":
    main()

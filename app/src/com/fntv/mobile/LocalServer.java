package com.fntv.mobile;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LocalServer {
    private static final String TAG = "FntvLocal";
    private static final Charset LATIN1 = Charset.forName("ISO-8859-1");
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final int MAX_BUFFER = 16 * 1024 * 1024;

    private final Context ctx;
    private final AssetManager assets;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private ServerSocket server;
    private ServerSocket lanServer;
    private int lanPort;
    private volatile int port;

    private static final int LOG_MAX = 300;
    private final java.util.ArrayDeque<String> recent = new java.util.ArrayDeque<String>();

    private void note(String line) {
        synchronized (recent) {
            recent.addLast(line);
            while (recent.size() > LOG_MAX) {
                recent.removeFirst();
            }
        }
    }

    private String logJson() {
        StringBuilder sb = new StringBuilder("{\"lines\":[");
        synchronized (recent) {
            boolean first = true;
            for (String s : recent) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append('"').append(jsonEscape(s)).append('"');
            }
        }
        return sb.append("]}").toString();
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    break;
                case '\t':
                    sb.append(' ');
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(' ');
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    public LocalServer(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.assets = this.ctx.getAssets();
    }

    public int getPort() {
        return port;
    }

    public void start() {
        try {
            InetAddress loop = InetAddress.getByName("127.0.0.1");
            try {
                server = new ServerSocket(8787, 64, loop);
            } catch (IOException busy) {
                server = new ServerSocket(0, 64, loop);
            }
            port = server.getLocalPort();
            serve(server, "fntv-accept");
            Log.i(TAG, "listening 127.0.0.1:" + port);
        } catch (IOException e) {
            Log.e(TAG, "start failed", e);
        }
    }

    public synchronized int openLan() {
        if (lanServer != null && !lanServer.isClosed()) {
            return lanPort;
        }
        try {
            lanServer = new ServerSocket(0);
            lanPort = lanServer.getLocalPort();
            serve(lanServer, "fntv-lan");
            Log.i(TAG, "listening 0.0.0.0:" + lanPort);
            return lanPort;
        } catch (IOException e) {
            Log.e(TAG, "openLan failed", e);
            lanServer = null;
            lanPort = 0;
            return 0;
        }
    }

    public synchronized void closeLan() {
        try {
            if (lanServer != null) {
                lanServer.close();
            }
        } catch (IOException ignored) {
        }
        lanServer = null;
        lanPort = 0;
    }

    public int getLanPort() {
        return lanPort;
    }

    public void stop() {
        try {
            if (server != null) {
                server.close();
            }
        } catch (IOException ignored) {
        }
        closeLan();
        pool.shutdownNow();
    }

    private void serve(final ServerSocket ss, String name) {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop(ss);
            }
        }, name);
        t.setDaemon(true);
        t.start();
    }

    private void acceptLoop(final ServerSocket ss) {
        while (ss != null && !ss.isClosed()) {
            try {
                final Socket socket = ss.accept();
                socket.setSoTimeout(120000);
                pool.execute(new Runnable() {
                    @Override
                    public void run() {
                        handle(socket);
                    }
                });
            } catch (IOException e) {
                if (ss != null && !ss.isClosed()) {
                    Log.w(TAG, "accept: " + e.getMessage());
                }
            }
        }
    }

    private void handle(Socket socket) {
        OutputStream out = null;
        try {
            socket.setTcpNoDelay(true);
            BufferedInputStream in = new BufferedInputStream(socket.getInputStream(), 32768);
            out = new BufferedOutputStream(socket.getOutputStream(), 65536);

            String requestLine = readLine(in);
            if (requestLine == null || requestLine.length() == 0) {
                return;
            }
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) {
                return;
            }
            String method = parts[0].toUpperCase(Locale.ROOT);
            String target = parts[1];

            Map<String, String> headers = new LinkedHashMap<String, String>();
            String line;
            while ((line = readLine(in)) != null && line.length() > 0) {
                int idx = line.indexOf(':');
                if (idx > 0) {
                    headers.put(line.substring(0, idx).trim().toLowerCase(Locale.ROOT),
                            line.substring(idx + 1).trim());
                }
            }

            byte[] body = readBody(in, headers);

            String path = target;
            String query = null;
            int q = target.indexOf('?');
            if (q >= 0) {
                path = target.substring(0, q);
                query = target.substring(q + 1);
            }

            if ("OPTIONS".equals(method)) {
                writeEmpty(out, 204);
            } else if (path.startsWith("/v/")) {
                proxy(method, path, query, headers, body, out);
            } else if (path.startsWith("/__")) {
                control(method, path, query, headers, body, out);
            } else if ("/".equals(path) || path.isEmpty()) {
                serveAsset("index.html", out);
            } else {
                serveAsset(path.substring(1), out);
            }
            out.flush();
        } catch (Exception e) {
            Log.w(TAG, "handle: " + e);
        } finally {
            try {
                if (out != null) {
                    out.flush();
                }
            } catch (Exception ignored) {
            }
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(128);
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                bos.write(c);
            }
        }
        if (c == -1 && bos.size() == 0) {
            return null;
        }
        return new String(bos.toByteArray(), LATIN1);
    }

    private static byte[] readBody(InputStream in, Map<String, String> headers) throws IOException {
        String len = headers.get("content-length");
        if (len == null) {
            return new byte[0];
        }
        int n;
        try {
            n = Integer.parseInt(len.trim());
        } catch (NumberFormatException e) {
            return new byte[0];
        }
        if (n <= 0) {
            return new byte[0];
        }
        byte[] buf = new byte[n];
        int read = 0;
        while (read < n) {
            int r = in.read(buf, read, n - read);
            if (r < 0) {
                break;
            }
            read += r;
        }
        if (read == n) {
            return buf;
        }
        byte[] shorter = new byte[read];
        System.arraycopy(buf, 0, shorter, 0, read);
        return shorter;
    }

    private void control(String method, String path, String query, Map<String, String> reqHeaders,
                         byte[] body, OutputStream out) throws Exception {
        if (path.startsWith("/__proxy")) {
            cloudProxy(method, query, reqHeaders, out);
            return;
        }
        if (path.startsWith("/__cfg")) {
            if ("POST".equals(method)) {
                String raw = new String(body, UTF8);
                JSONObject in = raw.length() == 0 ? new JSONObject() : new JSONObject(raw);
                Config.apply(ctx, in);
            }
            writeJson(out, 200, Config.snapshotPublic(ctx).toString());
            return;
        }
        if (path.startsWith("/__clear")) {
            Config.clear(ctx);
            writeJson(out, 200, "{\"ok\":true}");
            return;
        }
        if (path.startsWith("/__log")) {
            writeJson(out, 200, logJson());
            return;
        }
        writeJson(out, 404, "{\"error\":\"not_found\"}");
    }

    private static final String CLOUD_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/87.0.4280.88 Safari/537.36";

    private void cloudProxy(String method, String query, Map<String, String> reqHeaders,
                            OutputStream out) throws Exception {
        Map<String, String> q = parseQuery(query);
        String target = q.get("u");
        if (target == null || target.length() == 0) {
            writeJson(out, 400, "{\"error\":\"missing_u\"}");
            return;
        }
        String ua = q.get("ua");
        String ref = q.get("ref");

        String hdrRaw = q.get("h");
        JSONObject hdr = parseCloudHeaders(hdrRaw);
        String range = reqHeaders == null ? null : reqHeaders.get("range");
        boolean head = "HEAD".equals(method);

        String current = target;
        for (int hop = 0; hop < 6; hop++) {
            URL url = new URL(current);
            HttpURLConnection conn = Net.open(url);
            conn.setRequestMethod(head ? "HEAD" : "GET");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(false);

            applyCloudHeaders(conn, hdr, ua, ref);
            conn.setRequestProperty("Accept-Encoding", "identity");
            if (range != null && range.length() > 0) {
                conn.setRequestProperty("Range", range);
            }

            int code = conn.getResponseCode();
            String loc = conn.getHeaderField("Location");
            if (code >= 300 && code < 400 && loc != null && loc.length() > 0) {
                current = new URL(url, loc).toString();
                Log.i(TAG, "cloud redirect -> " + current);
                conn.disconnect();
                continue;
            }

            String ct = conn.getHeaderField("Content-Type");

            if (!head && looksLikePlaylist(url, ct)) {
                InputStream pin = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = pin == null ? "" : Net.readAll(pin);
                try {
                    if (pin != null) {
                        pin.close();
                    }
                } catch (Exception ignored) {
                }
                conn.disconnect();
                if (text.length() == 0) {
                    writeJson(out, 502, "{\"error\":\"empty_playlist\"}");
                    return;
                }
                byte[] data = rewritePlaylist(text, current, hdrRaw, ua, ref).getBytes(UTF8);
                StringBuilder h = new StringBuilder();
                h.append("HTTP/1.1 200 OK\r\n");
                h.append("Content-Type: application/vnd.apple.mpegurl\r\n");
                h.append("Content-Length: ").append(data.length).append("\r\n");
                h.append("Access-Control-Allow-Origin: *\r\n");
                h.append("Cache-Control: no-store\r\n");
                h.append("Connection: close\r\n\r\n");
                out.write(h.toString().getBytes(LATIN1));
                out.write(data);
                out.flush();
                Log.i(TAG, "cloud playlist rewritten, " + data.length + " bytes <- " + current);
                return;
            }

            long len = -1;
            String cl = conn.getHeaderField("Content-Length");
            if (cl != null) {
                try {
                    len = Long.parseLong(cl.trim());
                } catch (NumberFormatException ignored) {
                }
            }
            String cr = conn.getHeaderField("Content-Range");
            String ar = conn.getHeaderField("Accept-Ranges");

            StringBuilder h = new StringBuilder();
            h.append("HTTP/1.1 ").append(code).append(' ').append(reason(code)).append("\r\n");
            h.append("Content-Type: ")
                    .append(ct != null ? ct : guessMime(url.getPath())).append("\r\n");
            if (len >= 0) {
                h.append("Content-Length: ").append(len).append("\r\n");
            }
            if (cr != null) {
                h.append("Content-Range: ").append(cr).append("\r\n");
            }
            h.append("Accept-Ranges: ").append(ar != null ? ar : "bytes").append("\r\n");
            h.append("Access-Control-Allow-Origin: *\r\n");
            h.append("Cache-Control: no-store\r\n");
            h.append("Connection: close\r\n\r\n");
            out.write(h.toString().getBytes(LATIN1));

            if (head || code == 204 || code == 304) {
                out.flush();
                conn.disconnect();
                return;
            }
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (in != null) {
                BufferedInputStream bin = new BufferedInputStream(in, 65536);
                byte[] buf = new byte[65536];
                int n;
                try {
                    while ((n = bin.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                } catch (IOException e) {
                    Log.i(TAG, "cloud stream closed: " + e.getMessage());
                } finally {
                    try {
                        bin.close();
                    } catch (Exception ignored) {
                    }
                }
            }
            out.flush();
            conn.disconnect();
            return;
        }
        writeJson(out, 502, "{\"error\":\"too_many_redirects\"}");
    }

    private static final String[] CLOUD_HDR_SKIP = {
            "host", "connection", "content-length", "transfer-encoding",
            "accept-encoding", "range", "upgrade", "keep-alive", "proxy-connection"
    };

    private static JSONObject parseCloudHeaders(String raw) {
        if (raw == null || raw.length() == 0) {
            return null;
        }
        try {
            return new JSONObject(raw);
        } catch (Exception e) {
            Log.w(TAG, "cloud header json 解析失败: " + e.getMessage());
            return null;
        }
    }

    private static void applyCloudHeaders(HttpURLConnection conn, JSONObject hdr,
                                          String ua, String ref) {
        boolean hasUa = false;
        boolean hasRef = false;
        if (hdr != null) {
            java.util.Iterator<String> keys = hdr.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String lk = k.toLowerCase(Locale.ROOT);
                if (isSkippedCloudHdr(lk)) {
                    continue;
                }
                String val = cloudHeaderValue(hdr.opt(k));
                if (val == null || val.length() == 0) {
                    continue;
                }
                if ("user-agent".equals(lk)) {
                    hasUa = true;
                } else if ("referer".equals(lk)) {
                    hasRef = true;
                }
                conn.setRequestProperty(k, val);
            }
        }
        if (!hasUa) {
            conn.setRequestProperty("User-Agent", ua != null && ua.length() > 0 ? ua : CLOUD_UA);
        }
        if (!hasRef && ref != null && ref.length() > 0) {
            conn.setRequestProperty("Referer", ref);
        }
    }

    private static boolean isSkippedCloudHdr(String lowerKey) {
        for (int i = 0; i < CLOUD_HDR_SKIP.length; i++) {
            if (CLOUD_HDR_SKIP[i].equals(lowerKey)) {
                return true;
            }
        }
        return false;
    }

    private static String cloudHeaderValue(Object v) {
        if (v == null || v == JSONObject.NULL) {
            return null;
        }
        if (v instanceof org.json.JSONArray) {
            org.json.JSONArray a = (org.json.JSONArray) v;
            return a.length() == 0 ? null : a.optString(0, "");
        }
        return String.valueOf(v);
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        if (query == null || query.length() == 0) {
            return m;
        }
        for (String kv : query.split("&")) {
            if (kv.length() == 0) {
                continue;
            }
            int i = kv.indexOf('=');
            String k = i < 0 ? kv : kv.substring(0, i);
            String v = i < 0 ? "" : kv.substring(i + 1);
            try {
                m.put(URLDecoder.decode(k, "UTF-8"), URLDecoder.decode(v, "UTF-8"));
            } catch (Exception e) {
                m.put(k, v);
            }
        }
        return m;
    }

    private static boolean looksLikePlaylist(URL url, String contentType) {
        if (contentType != null) {
            String c = contentType.toLowerCase(Locale.ROOT);
            if (c.indexOf("mpegurl") >= 0 || c.indexOf("m3u") >= 0) {
                return true;
            }
        }
        String p = url.getPath();
        return p != null && p.toLowerCase(Locale.ROOT).endsWith(".m3u8");
    }

    private static String toProxyUrl(String abs, String hdrRaw, String ua, String ref) {
        StringBuilder sb = new StringBuilder("/__proxy?u=");
        try {
            sb.append(URLEncoder.encode(abs, "UTF-8"));

            if (hdrRaw != null && hdrRaw.length() > 0) {
                sb.append("&h=").append(URLEncoder.encode(hdrRaw, "UTF-8"));
            }
            if (ua != null && ua.length() > 0) {
                sb.append("&ua=").append(URLEncoder.encode(ua, "UTF-8"));
            }
            if (ref != null && ref.length() > 0) {
                sb.append("&ref=").append(URLEncoder.encode(ref, "UTF-8"));
            }
        } catch (Exception e) {
            return abs;
        }
        return sb.toString();
    }

    private static String absolutize(URL base, String ref) {
        try {
            return new URL(base, ref).toString();
        } catch (Exception e) {
            return ref;
        }
    }

    private static String rewritePlaylist(String text, String baseUrl, String hdrRaw,
                                          String ua, String ref) {
        URL base;
        try {
            base = new URL(baseUrl);
        } catch (Exception e) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length() + 1024);
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.length() == 0) {
                sb.append('\n');
                continue;
            }
            if (line.charAt(0) == '#') {
                sb.append(rewriteAttrUris(line, base, hdrRaw, ua, ref)).append('\n');
                continue;
            }
            sb.append(toProxyUrl(absolutize(base, line), hdrRaw, ua, ref)).append('\n');
        }
        return sb.toString();
    }

    private static String rewriteAttrUris(String line, URL base, String hdrRaw,
                                          String ua, String ref) {
        StringBuilder sb = new StringBuilder(line.length() + 128);
        int from = 0;
        while (true) {
            int i = line.indexOf("URI=\"", from);
            if (i < 0) {
                sb.append(line, from, line.length());
                break;
            }
            int j = line.indexOf('"', i + 5);
            if (j < 0) {
                sb.append(line, from, line.length());
                break;
            }
            sb.append(line, from, i)
                    .append("URI=\"")
                    .append(toProxyUrl(absolutize(base, line.substring(i + 5, j)),
                            hdrRaw, ua, ref))
                    .append('"');
            from = j + 1;
        }
        return sb.toString();
    }

    private void proxy(String method, String path, String query, Map<String, String> reqHeaders,
                       byte[] body, OutputStream out) throws Exception {
        String base = Config.baseUrl(ctx);
        if (base == null || base.length() == 0) {
            writeJson(out, 400, "{\"error\":\"no_server\"}");
            return;
        }

        boolean isMedia = path.startsWith("/v/api/v1/media/") || path.startsWith("/v/api/v1/subtitle/");
        boolean isImage = path.startsWith("/v/api/v1/sys/img");

        if (isMedia) {
            streamProxy(method, base, path, query, reqHeaders, body, out);
        } else {
            jsonProxy(method, base, path, query, reqHeaders, body, isImage, out);
        }
    }

    private static final class Call {
        int code;
        byte[] data = new byte[0];
        String contentType;
        String contentRange;
        String acceptRanges;
        String location;
        boolean buffered;
        InputStream stream;
        long length = -1;
        String signUsed;
    }

    private Call perform(URL url, String method, Map<String, String> reqHeaders, byte[] body,
                         String token, String authx, String range) throws Exception {
        Call r = new Call();
        r.signUsed = authx;
        HttpURLConnection conn = Net.open(url);
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(120000);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept-Encoding", "identity");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Authx", authx);
        if (token != null && token.length() > 0) {
            conn.setRequestProperty("Authorization", token);
        }
        conn.setRequestProperty("Cookie", "mode=relay");

        conn.setRequestProperty("x-trim-client", "web");
        conn.setRequestProperty("x-trim-client-version", "608");
        conn.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/120.0.0.0 Mobile Safari/537.36");
        if (range != null && range.length() > 0) {
            conn.setRequestProperty("Range", range);
        }
        if (body != null && body.length > 0 && !"GET".equals(method) && !"HEAD".equals(method)) {
            conn.setDoOutput(true);
            conn.setFixedLengthStreamingMode(body.length);
            OutputStream os = conn.getOutputStream();
            try {
                os.write(body);
                os.flush();
            } finally {
                os.close();
            }
        }

        r.code = conn.getResponseCode();
        r.contentType = conn.getHeaderField("Content-Type");
        r.contentRange = conn.getHeaderField("Content-Range");
        r.acceptRanges = conn.getHeaderField("Accept-Ranges");
        r.location = conn.getHeaderField("Location");
        String cl = conn.getHeaderField("Content-Length");
        if (cl != null) {
            try {
                r.length = Long.parseLong(cl.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        if (r.location != null) {
            conn.disconnect();
            return r;
        }

        InputStream in;
        try {
            in = r.code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        } catch (IOException e) {
            in = conn.getErrorStream();
        }
        r.stream = in;
        return r;
    }

    private static boolean isInvalidSign(Call r) {
        if (r.data == null || r.data.length == 0) {
            return false;
        }
        String s = new String(r.data, UTF8);
        return s.indexOf("\"code\":5000") >= 0 && s.indexOf("invalid sign") >= 0;
    }

    private static List<String> signVariants(URL url, String base) {
        List<String> list = new ArrayList<String>(2);
        String full = url.getPath() == null ? "/" : url.getPath();
        add(list, signPath(url, base));
        add(list, full);
        return list;
    }

    private static void add(List<String> list, String v) {
        if (!list.contains(v)) {
            list.add(v);
        }
    }

    private void noteCall(String method, String path, String query, int code,
                          boolean badSign, String data) {
        if (path.startsWith("/v/api/v1/sys/img")) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(new java.text.SimpleDateFormat("HH:mm:ss", Locale.ROOT)
                        .format(new java.util.Date()))
                .append(' ').append(method).append(' ').append(path);
        if (query != null && query.length() > 0) {
            sb.append('?').append(query);
        }
        sb.append(" -> ").append(code);
        if (badSign) {
            sb.append(" [invalid sign]");
        }
        if (data != null && data.length() > 0) {
            sb.append("  |  ")
                    .append(data.length() > 90 ? data.substring(0, 90) + "…" : data);
        }
        note(sb.toString());
    }

    private void jsonProxy(String method, String base, String path, String query,
                           Map<String, String> reqHeaders, byte[] body, boolean isImage,
                           OutputStream out) throws Exception {
        String bodyStr = body.length == 0 ? "" : new String(body, UTF8);
        String range = reqHeaders.get("range");
        String current = base + path + (query == null ? "" : "?" + query);

        hop:
        for (int hop = 0; hop < 5; hop++) {
            URL url = new URL(current);
            String token = sameOrigin(url, base) ? Config.token(ctx) : "";
            List<String> variants = signVariants(url, base);

            String data = Sign.signData(method, url.getQuery(), bodyStr);

            for (int vi = 0; vi < variants.size(); vi++) {
                for (int attempt = 0; attempt < 2; attempt++) {
                    Call r = perform(url, method, reqHeaders, body, token,
                            Sign.authx(variants.get(vi), data), range);

                    if (r.location != null) {
                        current = resolveLocation(base, r.location);
                        Log.i(TAG, "redirect -> " + current);
                        continue hop;
                    }

                    readAll(r);
                    boolean retryable = isInvalidSign(r)
                            && (attempt + 1 < 2 || vi + 1 < variants.size());
                    if (retryable) {
                        Log.w(TAG, "invalid sign, retry | path=" + variants.get(vi)
                                + " variant=" + vi + " attempt=" + attempt);
                        sleep(60);
                        continue;
                    }
                    if (isInvalidSign(r)) {
                        Log.e(TAG, "invalid sign 最终失败 | " + variants);
                    }
                    noteCall(method, path, query, r.code, isInvalidSign(r), data);
                    writeCall(out, r, path, isImage);
                    return;
                }
            }
        }
        writeJson(out, 502, "{\"error\":\"too_many_redirects\"}");
    }

    private void streamProxy(String method, String base, String path, String query,
                             Map<String, String> reqHeaders, byte[] body,
                             OutputStream out) throws Exception {
        String bodyStr = body.length == 0 ? "" : new String(body, UTF8);
        String range = reqHeaders.get("range");
        String current = base + path + (query == null ? "" : "?" + query);

        hop:
        for (int hop = 0; hop < 5; hop++) {
            URL url = new URL(current);
            String token = sameOrigin(url, base) ? Config.token(ctx) : "";
            List<String> variants = signVariants(url, base);

            String data = Sign.signData(method, url.getQuery(), bodyStr);

            for (int vi = 0; vi < variants.size(); vi++) {
                Call r = perform(url, method, reqHeaders, body, token,
                        Sign.authx(variants.get(vi), data), range);

                if (r.location != null) {
                    current = resolveLocation(base, r.location);
                    Log.i(TAG, "media redirect -> " + current);
                    continue hop;
                }

                boolean jsonError = r.contentType != null
                        && r.contentType.toLowerCase(Locale.ROOT).indexOf("json") >= 0;

                if (jsonError) {
                    readAll(r);
                    if (isInvalidSign(r) && vi + 1 < variants.size()) {
                        Log.w(TAG, "media invalid sign, retry | " + variants.get(vi));
                        continue;
                    }
                    noteCall(method, path, query, r.code, isInvalidSign(r), data);
                    writeCall(out, r, path, false);
                    return;
                }

                noteCall(method, path, query, r.code, false,
                        "stream " + (r.contentType == null ? "?" : r.contentType)
                                + " len=" + r.length);
                streamCall(out, r, path);
                return;
            }
        }
        writeJson(out, 502, "{\"error\":\"too_many_redirects\"}");
    }

    private static void readAll(Call r) {
        if (r.stream == null) {
            r.buffered = true;
            return;
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream(4096);
        byte[] buf = new byte[8192];
        int n;
        try {
            while ((n = r.stream.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > MAX_BUFFER) {
                    break;
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "read: " + e.getMessage());
        } finally {
            try {
                r.stream.close();
            } catch (Exception ignored) {
            }
        }
        r.data = bos.toByteArray();
        r.buffered = true;
    }

    private void writeCall(OutputStream out, Call r, String path, boolean isImage) throws IOException {
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(r.code).append(' ').append(reason(r.code)).append("\r\n");
        head.append("Content-Type: ")
                .append(r.contentType != null ? r.contentType : guessMime(path)).append("\r\n");
        head.append("Content-Length: ").append(r.data.length).append("\r\n");
        if (r.contentRange != null) {
            head.append("Content-Range: ").append(r.contentRange).append("\r\n");
        }
        head.append("Accept-Ranges: ").append(r.acceptRanges != null ? r.acceptRanges : "bytes").append("\r\n");
        head.append("Access-Control-Allow-Origin: *\r\n");
        head.append("Cache-Control: ").append(isImage ? "max-age=86400" : "no-store").append("\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(LATIN1));
        out.write(r.data);
        out.flush();
    }

    private void streamCall(OutputStream out, Call r, String path) throws IOException {
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(r.code).append(' ').append(reason(r.code)).append("\r\n");
        head.append("Content-Type: ")
                .append(r.contentType != null ? r.contentType : guessMime(path)).append("\r\n");
        if (r.length >= 0) {
            head.append("Content-Length: ").append(r.length).append("\r\n");
        }
        if (r.contentRange != null) {
            head.append("Content-Range: ").append(r.contentRange).append("\r\n");
        }
        head.append("Accept-Ranges: ").append(r.acceptRanges != null ? r.acceptRanges : "bytes").append("\r\n");
        head.append("Access-Control-Allow-Origin: *\r\n");
        head.append("Cache-Control: no-store\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(LATIN1));

        if (r.stream == null) {
            out.flush();
            return;
        }
        BufferedInputStream bin = new BufferedInputStream(r.stream, 65536);
        byte[] buf = new byte[65536];
        int n;
        try {
            while ((n = bin.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        } catch (IOException readErr) {
            Log.i(TAG, "stream closed: " + readErr.getMessage());
        } finally {
            try {
                bin.close();
            } catch (Exception ignored) {
            }
        }
        out.flush();
    }

    private static String resolveLocation(String base, String loc) {
        if (loc.startsWith("http://") || loc.startsWith("https://")) {
            return loc;
        }
        if (loc.startsWith("/")) {
            return base + loc;
        }
        return base + "/" + loc;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static String signPath(URL url, String base) {
        String p = url.getPath();
        if (p == null || p.length() == 0) {
            return "/";
        }
        try {
            String basePath = new URL(base).getPath();
            if (basePath != null && basePath.length() > 1 && p.startsWith(basePath)) {
                p = p.substring(basePath.length());
                if (p.length() == 0) {
                    p = "/";
                }
            }
        } catch (Exception ignored) {
        }
        return p;
    }

    private static boolean sameOrigin(URL url, String base) {
        try {
            URL b = new URL(base);
            return b.getHost().equalsIgnoreCase(url.getHost()) && b.getPort() == url.getPort()
                    && b.getProtocol().equalsIgnoreCase(url.getProtocol());
        } catch (Exception e) {
            return false;
        }
    }

    private void serveAsset(String name, OutputStream out) throws IOException {
        if (name.indexOf("..") >= 0) {
            writeJson(out, 403, "{\"error\":\"forbidden\"}");
            return;
        }
        InputStream in;
        try {
            in = assets.open("www/" + name);
        } catch (IOException e) {
            writeJson(out, 404, "{\"error\":\"not_found\"}");
            return;
        }
        byte[] data = readFully(in);
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 200 OK\r\n");
        head.append("Content-Type: ").append(guessMime(name)).append("\r\n");
        head.append("Content-Length: ").append(data.length).append("\r\n");

        head.append("Cache-Control: no-store\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(LATIN1));
        out.write(data);
        out.flush();
    }

    private static byte[] readFully(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(16384);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        in.close();
        return bos.toByteArray();
    }

    private static void writeJson(OutputStream out, int code, String json) throws IOException {
        byte[] data = json.getBytes(UTF8);
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(code).append(' ').append(reason(code)).append("\r\n");
        head.append("Content-Type: application/json; charset=utf-8\r\n");
        head.append("Content-Length: ").append(data.length).append("\r\n");
        head.append("Access-Control-Allow-Origin: *\r\n");
        head.append("Cache-Control: no-store\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(LATIN1));
        out.write(data);
        out.flush();
    }

    private static void writeEmpty(OutputStream out, int code) throws IOException {
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(code).append(' ').append(reason(code)).append("\r\n");
        head.append("Access-Control-Allow-Origin: *\r\n");
        head.append("Access-Control-Allow-Headers: *\r\n");
        head.append("Access-Control-Allow-Methods: GET,POST,PUT,DELETE,OPTIONS\r\n");
        head.append("Content-Length: 0\r\n");
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes(LATIN1));
        out.flush();
    }

    private static String reason(int code) {
        switch (code) {
            case 200: return "OK";
            case 204: return "No Content";
            case 206: return "Partial Content";
            case 301: return "Moved Permanently";
            case 302: return "Found";
            case 304: return "Not Modified";
            case 400: return "Bad Request";
            case 401: return "Unauthorized";
            case 403: return "Forbidden";
            case 404: return "Not Found";
            case 416: return "Range Not Satisfiable";
            case 500: return "Internal Server Error";
            case 502: return "Bad Gateway";
            case 508: return "Loop Detected";
            default: return "OK";
        }
    }

    static String guessMime(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".html") || n.endsWith(".htm")) return "text/html; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".woff2")) return "font/woff2";
        if (n.endsWith(".m3u8")) return "application/vnd.apple.mpegurl";
        if (n.endsWith(".ts")) return "video/mp2t";
        if (n.endsWith(".mp4")) return "video/mp4";
        return "application/octet-stream";
    }
}

package com.fntv.mobile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public final class FnConnect {
    private static final String TAG = "FntvFnConnect";

    static final String CONNECT_SECRET = "zIGtkc3dqZnJpd29qZXJqa2w7c";

    private static final String LOCATOR = "https://fnos.net/api/v1/fn/con";
    private static final String LOCATOR_PATH = "/api/v1/fn/con";

    private static final String APP_PATH = "/v/";

    private static final String UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36";

    private FnConnect() {
    }

    public static final class Result {
        public String relayBase = "";

        public String lanBase = "";

        public String cookie = "mode=relay";
    }

    public static Result resolve(String fnId) throws Exception {
        String id = fnId == null ? "" : fnId.trim();
        if (id.length() < 6) {
            throw new Exception("FN ID 至少要 6 个字符");
        }

        JSONObject data = locate(id);
        List<String> relays = strings(data.optJSONArray("fn"));
        if (relays.isEmpty()) {
            throw new Exception("这个 FN ID 没有可用的中转地址");
        }

        Result r = new Result();

        String relay = null;
        for (String cand : relays) {
            if (isPermittedRelay(cand)) {
                relay = cand;
                break;
            }
        }
        if (relay == null) {
            throw new Exception("中转地址不可用：" + relays.get(0));
        }
        r.relayBase = "https://" + relay;

        List<String> lanIps = strings(data.optJSONArray("ipv4"));
        JSONObject port = data.optJSONObject("port");
        int httpPort = port == null ? 0 : port.optInt("httpPort", 0);
        if (!lanIps.isEmpty() && httpPort > 0) {
            r.lanBase = "http://" + lanIps.get(0) + ":" + httpPort;
        }

        activate(relay, id, r);
        android.util.Log.i(TAG, "定位成功 relay=" + r.relayBase + " lan=" + r.lanBase
                + " cookie=" + r.cookie);
        return r;
    }

    private static JSONObject locate(String fnId) throws Exception {
        String body = "{\"fnId\":\"" + escape(fnId) + "\"}";
        byte[] payload = body.getBytes("UTF-8");

        URL url = new URL(LOCATOR);
        HttpURLConnection c = Net.open(url);
        c.setRequestMethod("POST");
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(false);
        c.setDoOutput(true);
        c.setRequestProperty("Accept", "application/json, text/plain, */*");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept-Encoding", "identity");
        c.setRequestProperty("authx", Sign.authxWithSecret(LOCATOR_PATH, body, CONNECT_SECRET));

        c.setRequestProperty("fn-sign",
                Sign.sha256("trim_connect`" + fnId + "`" + System.currentTimeMillis() + "`anna"));
        c.setRequestProperty("User-Agent", UA);

        try {
            OutputStream out = c.getOutputStream();
            out.write(payload);
            out.flush();
            out.close();

            int status = c.getResponseCode();
            java.io.InputStream in = status == 200 ? c.getInputStream() : c.getErrorStream();
            String resp = in == null ? "" : Net.readAll(in);
            if (in != null) {
                in.close();
            }
            if (status != 200) {
                android.util.Log.w(TAG, "fn/con HTTP " + status + " " + resp);
                throw new Exception("FN ID 定位失败（HTTP " + status + "）");
            }
            JSONObject root = new JSONObject(resp);
            if (root.optInt("code", -1) != 0) {
                String msg = root.optString("msg", "");
                throw new Exception("FN ID 定位失败" + (msg.length() > 0 ? "：" + msg : ""));
            }
            JSONObject data = root.optJSONObject("data");
            if (data == null) {
                throw new Exception("FN ID 定位失败：没有返回地址");
            }
            return data;
        } finally {
            c.disconnect();
        }
    }

    private static void activate(String relay, String fnId, Result r) throws Exception {
        String url = "https://" + relay + APP_PATH;
        java.util.LinkedHashMap<String, String> jar = new java.util.LinkedHashMap<String, String>();

        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = Net.open(new URL(url));
            c.setRequestMethod("GET");
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml");

            c.setRequestProperty("Origin", "https://fnos.net");
            c.setRequestProperty("Referer", "https://fnos.net/" + fnId + APP_PATH);
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("User-Agent", UA);
            String cookie = joinCookies(jar);
            if (cookie.length() > 0) {
                c.setRequestProperty("Cookie", cookie);
            }

            int status;
            String location;
            try {
                status = c.getResponseCode();
                location = c.getHeaderField("Location");
                for (java.util.Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                    if (e.getKey() != null && "Set-Cookie".equalsIgnoreCase(e.getKey())) {
                        for (String raw : e.getValue()) {
                            String pair = raw.split(";", 2)[0].trim();
                            int eq = pair.indexOf('=');
                            if (eq > 0) {
                                jar.put(pair.substring(0, eq), pair.substring(eq + 1));
                            }
                        }
                    }
                }

                java.io.InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    in.close();
                }
            } finally {
                c.disconnect();
            }

            if (status >= 300 && status < 400 && location != null && location.length() > 0) {
                android.util.Log.i(TAG, "激活中转重定向 " + status + " -> " + location);
                url = new URL(new URL(url), location).toString();
                continue;
            }
            if (status != 200) {
                android.util.Log.w(TAG, "激活中转 HTTP " + status);
                throw new Exception("中转激活失败（HTTP " + status + "）");
            }
            break;
        }

        if (jar.containsKey("mode")) {
            r.cookie = joinCookies(jar);
        } else {
            android.util.Log.w(TAG, "激活后没有 mode Cookie，仍按默认值继续");
        }
    }

    private static String joinCookies(java.util.LinkedHashMap<String, String> jar) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : jar.entrySet()) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static boolean isPermittedRelay(String candidate) {
        if (candidate == null) {
            return false;
        }
        String s = candidate.trim().toLowerCase(java.util.Locale.ROOT);
        String host;
        String port;
        int i = s.lastIndexOf(':');
        if (i > 0) {
            host = s.substring(0, i);
            port = s.substring(i + 1);
        } else {
            host = s;
            port = "443";
        }
        if (!"443".equals(port)) {
            return false;
        }
        return host.endsWith(".fnos.net") || host.endsWith(".5ddd.com");
    }

    private static List<String> strings(JSONArray arr) {
        List<String> out = new ArrayList<String>();
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "");
            if (s.length() > 0) {
                out.add(s);
            }
        }
        return out;
    }

    private static String escape(String s) {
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
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }
}

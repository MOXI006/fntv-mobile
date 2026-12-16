package com.fntv.mobile;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class FnApi {
    private static final String CLIENT = "web";
    private static final String CLIENT_VER = "608";

    private FnApi() {
    }

    public static boolean verify(String baseUrl, String token) {
        return verify(baseUrl, token, null);
    }

    public static boolean verify(String baseUrl, String token, String extraCookie) {
        try {
            String base = Net.trimSlash(baseUrl);
            URL url = new URL(base + "/v/api/v1/user/info");
            HttpURLConnection c = Net.open(url);
            c.setRequestMethod("GET");
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Authx", Sign.authx("/v/api/v1/user/info", ""));
            c.setRequestProperty("Authorization", token);
            c.setRequestProperty("Cookie", cookieHeader(extraCookie));
            c.setRequestProperty("x-trim-client", CLIENT);
            c.setRequestProperty("x-trim-client-version", CLIENT_VER);
            int code = c.getResponseCode();
            if (code != 200) {
                return false;
            }
            InputStream in = c.getInputStream();
            String body = Net.readAll(in);
            in.close();
            return body != null && body.indexOf("\"code\":0") >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static String auth(String baseUrl, String code) {
        return auth(baseUrl, code, null);
    }

    public static String auth(String baseUrl, String code, String extraCookie) {
        HttpURLConnection c = null;
        try {
            String base = Net.trimSlash(baseUrl);
            if (base.length() == 0 || code == null || code.length() == 0) {
                return null;
            }
            String body = "{\"source\":\"Trim-NAS\",\"code\":\"" + escape(code) + "\"}";
            byte[] payload = body.getBytes("UTF-8");

            URL url = new URL(base + "/v/api/v1/auth");
            c = Net.open(url);
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(false);
            c.setDoOutput(true);
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Content-Length", String.valueOf(payload.length));

            c.setRequestProperty("Authx",
                    Sign.authx("/v/api/v1/auth", Sign.signData("POST", null, body)));
            c.setRequestProperty("Cookie", cookieHeader(extraCookie));
            c.setRequestProperty("x-trim-client", CLIENT);
            c.setRequestProperty("x-trim-client-version", CLIENT_VER);

            OutputStream out = c.getOutputStream();
            out.write(payload);
            out.flush();
            out.close();

            int status = c.getResponseCode();
            InputStream in = status == 200 ? c.getInputStream() : c.getErrorStream();
            String resp = in == null ? "" : Net.readAll(in);
            if (in != null) {
                in.close();
            }
            if (status != 200) {
                android.util.Log.w("FntvFnApi", "auth HTTP " + status + " " + resp);
                return null;
            }
            JSONObject json = new JSONObject(resp);
            if (json.optInt("code", -1) != 0) {
                android.util.Log.w("FntvFnApi", "auth 失败: " + json.optString("msg", resp));
                return null;
            }
            JSONObject data = json.optJSONObject("data");
            String token = data == null ? "" : data.optString("token", "");
            return token.length() == 0 ? null : token;
        } catch (Exception e) {
            android.util.Log.w("FntvFnApi", "auth 异常", e);
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static String login(String baseUrl, String user, String pass, String cookie) {
        HttpURLConnection c = null;
        try {
            String base = Net.trimSlash(baseUrl);
            if (base.length() == 0 || user == null || user.length() == 0) {
                return null;
            }

            String body = "{\"app_name\":\"trimemedia-web\",\"username\":\"" + escape(user)
                    + "\",\"password\":\"" + escape(pass == null ? "" : pass) + "\"}";
            byte[] payload = body.getBytes("UTF-8");

            URL url = new URL(base + "/v/api/v1/login");
            c = Net.open(url);
            c.setRequestMethod("POST");
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(false);
            c.setDoOutput(true);
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Content-Length", String.valueOf(payload.length));
            c.setRequestProperty("Authx",
                    Sign.authx("/v/api/v1/login", Sign.signData("POST", null, body)));
            c.setRequestProperty("Cookie", cookieHeader(cookie));
            c.setRequestProperty("x-trim-client", CLIENT);
            c.setRequestProperty("x-trim-client-version", CLIENT_VER);

            OutputStream out = c.getOutputStream();
            out.write(payload);
            out.flush();
            out.close();

            int status = c.getResponseCode();
            InputStream in = status == 200 ? c.getInputStream() : c.getErrorStream();
            String resp = in == null ? "" : Net.readAll(in);
            if (in != null) {
                in.close();
            }
            if (status != 200) {
                android.util.Log.w("FntvFnApi", "login HTTP " + status + " " + resp);
                return null;
            }
            JSONObject json = new JSONObject(resp);
            if (json.optInt("code", -1) != 0) {
                android.util.Log.w("FntvFnApi", "login 失败: " + json.optString("msg", resp));
                return null;
            }
            JSONObject data = json.optJSONObject("data");
            String token = data == null ? "" : data.optString("token", "");
            return token.length() == 0 ? null : token;
        } catch (Exception e) {
            android.util.Log.w("FntvFnApi", "login 异常", e);
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    public static String sysConfig(String baseUrl, String cookie) {
        HttpURLConnection c = null;
        try {
            String base = Net.trimSlash(baseUrl);
            if (base.length() == 0) {
                return null;
            }
            URL url = new URL(base + "/v/api/v1/sys/config");
            c = Net.open(url);
            c.setRequestMethod("GET");
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setRequestProperty("Authx", Sign.authx("/v/api/v1/sys/config", ""));
            c.setRequestProperty("Cookie", cookieHeader(cookie));
            c.setRequestProperty("x-trim-client", CLIENT);
            c.setRequestProperty("x-trim-client-version", CLIENT_VER);
            int status = c.getResponseCode();
            if (status != 200) {
                android.util.Log.w("FntvFnApi", "sysConfig HTTP " + status);
                return null;
            }
            InputStream in = c.getInputStream();
            String body = Net.readAll(in);
            in.close();
            return body;
        } catch (Exception e) {
            android.util.Log.w("FntvFnApi", "sysConfig 异常", e);
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private static String cookieHeader(String extra) {
        if (extra == null) {
            return "mode=relay";
        }
        String e = extra.trim();
        if (e.length() == 0) {
            return "mode=relay";
        }
        if (e.indexOf("mode=relay") >= 0) {
            return e;
        }
        return "mode=relay; " + e;
    }
}

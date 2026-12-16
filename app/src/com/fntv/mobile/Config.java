package com.fntv.mobile;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public final class Config {
    private static final String PREF = "fntv_mobile";
    private static final String K_BASE = "baseUrl";
    private static final String K_TOKEN = "token";
    private static final String K_ACCOUNT = "account";
    private static final String K_MODE = "mode";
    private static final String K_FNID = "fnid";
    private static final String K_PASS = "pass";
    private static final String K_REMEMBER = "remember";
    private static final String K_SERVER_NAME = "serverName";
    private static final String K_HISTORY = "history";

    private Config() {
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String baseUrl(Context ctx) {
        return sp(ctx).getString(K_BASE, "");
    }

    public static String token(Context ctx) {
        return sp(ctx).getString(K_TOKEN, "");
    }

    public static String account(Context ctx) {
        return sp(ctx).getString(K_ACCOUNT, "");
    }

    public static String accessCode(Context ctx) {
        return "";
    }

    public static String pass(Context ctx) {
        return sp(ctx).getString(K_PASS, "");
    }

    public static boolean remember(Context ctx) {
        return sp(ctx).getBoolean(K_REMEMBER, true);
    }

    public static void saveCredential(Context ctx, String pass, boolean remember) {
        sp(ctx).edit()
                .putBoolean(K_REMEMBER, remember)
                .putString(K_PASS, remember && pass != null ? pass : "")
                .apply();
    }

    public static void save(Context ctx, String baseUrl, String token, String account, String mode, String fnid) {
        String cleanBase = Net.trimSlash(baseUrl);
        sp(ctx).edit()
                .putString(K_BASE, cleanBase)
                .putString(K_TOKEN, token == null ? "" : token)
                .putString(K_ACCOUNT, account == null ? "" : account)
                .putString(K_MODE, mode == null ? "lan" : mode)
                .putString(K_FNID, fnid == null ? "" : fnid)
                .apply();
        pushHistory(ctx, cleanBase, account, mode);
    }

    public static void setServerName(Context ctx, String name) {
        if (name != null && name.length() > 0) {
            sp(ctx).edit().putString(K_SERVER_NAME, name).apply();
        }
    }

    public static void clear(Context ctx) {
        sp(ctx).edit()
                .remove(K_BASE)
                .remove(K_TOKEN)
                .remove(K_ACCOUNT)
                .remove(K_MODE)
                .remove(K_FNID)
                .remove(K_SERVER_NAME)
                .remove(K_PASS)
                .remove(K_REMEMBER)
                .apply();
    }

    public static void apply(Context ctx, JSONObject in) {
        String base = in.optString("baseUrl", baseUrl(ctx));
        String token = in.optString("token", token(ctx));
        String account = in.optString("account", account(ctx));
        String mode = in.optString("mode", sp(ctx).getString(K_MODE, "lan"));
        String fnid = in.optString("fnid", sp(ctx).getString(K_FNID, ""));
        save(ctx, base, token, account, mode, fnid);
        if (in.has("pass") || in.has("remember")) {
            boolean remember = in.optBoolean("remember", remember(ctx));
            String pass = in.has("pass") ? in.optString("pass", "") : pass(ctx);
            saveCredential(ctx, pass, remember);
        }
        String serverName = in.optString("serverName", "");
        if (serverName.length() > 0) {
            setServerName(ctx, serverName);
        }
    }

    public static JSONObject snapshotPublic(Context ctx) {
        JSONObject o = snapshot(ctx);
        o.remove("pass");
        return o;
    }

    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("baseUrl", baseUrl(ctx));
            o.put("token", token(ctx));
            o.put("account", account(ctx));
            o.put("mode", sp(ctx).getString(K_MODE, ""));
            o.put("fnid", sp(ctx).getString(K_FNID, ""));
            o.put("pass", pass(ctx));
            o.put("remember", remember(ctx));
            o.put("serverName", sp(ctx).getString(K_SERVER_NAME, ""));
            o.put("hasToken", token(ctx).length() > 0);
            o.put("version", MainActivity.VERSION);
            o.put("history", new JSONArray(sp(ctx).getString(K_HISTORY, "[]")));
        } catch (Exception ignored) {
        }
        return o;
    }

    private static void pushHistory(Context ctx, String base, String account, String mode) {        if (base == null || base.length() == 0) {
            return;
        }
        try {
            JSONArray old = new JSONArray(sp(ctx).getString(K_HISTORY, "[]"));
            JSONArray out = new JSONArray();
            JSONObject self = new JSONObject();
            self.put("baseUrl", base);
            self.put("account", account == null ? "" : account);
            self.put("mode", mode == null ? "lan" : mode);
            self.put("ts", System.currentTimeMillis());
            out.put(self);
            for (int i = 0; i < old.length() && out.length() < 8; i++) {
                JSONObject it = old.optJSONObject(i);
                if (it == null) {
                    continue;
                }
                if (base.equals(it.optString("baseUrl")) && account.equals(it.optString("account"))) {
                    continue;
                }
                out.put(it);
            }
            sp(ctx).edit().putString(K_HISTORY, out.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}

package com.fntv.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DanmuManager {
    private static final String TAG = "FntvDanmu";

    public static final String K_URL = "danmu_url";
    public static final String K_ON = "danmu_on";

    private static final String PREF = "fntv_danmu";
    private static final String K_EP_CACHE = "ep_cache";

    private static final int DEFAULT_PORT = 9321;
    private static final int MAX_COMMENTS = 50000;

    private static volatile int maxComments = MAX_COMMENTS;

    public static void setMaxComments(int n) {
        maxComments = Math.max(1000, Math.min(200000, n));
    }

    public static int maxComments() {
        return maxComments;
    }

    private static final Pattern EP_IN_TITLE = Pattern.compile("[Ee](\\d{1,4})");
    private static final Pattern EP_CN = Pattern.compile("第\\s*(\\d{1,4})\\s*[集话話]");

    private final Context ctx;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean cancelled;

    private static volatile String deadBase = "";
    private static volatile long deadAt;
    private static final long DEAD_TTL = 3 * 60 * 1000;

    private static final int CONNECT_TIMEOUT = 6000;
    private static final int READ_TIMEOUT = 30000;

    public interface Callback {
        void onStatus(String msg);

        void onLoaded(List<DanmuView.DanmuComment> list, String matchedName);

        void onFailed(String reason);
    }

    public DanmuManager(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public void cancel() {
        cancelled = true;
    }

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context ctx) {
        return prefs(ctx).getBoolean(K_ON, true);
    }

    public static void setEnabled(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean(K_ON, on).apply();
    }

    public static String serverUrl(Context ctx) {
        String saved = prefs(ctx).getString(K_URL, "");
        if (saved != null && saved.trim().length() > 0) {
            return Net.trimSlash(saved.trim());
        }
        String host = hostOf(Config.baseUrl(ctx));
        if (host.length() == 0) {
            return "";
        }
        return "http://" + host + ":" + DEFAULT_PORT;
    }

    public static void setServerUrl(Context ctx, String url) {
        prefs(ctx).edit().putString(K_URL, Net.trimSlash(url == null ? "" : url.trim())).commit();
    }

    private static String hostOf(String baseUrl) {
        if (baseUrl == null) {
            return "";
        }
        String s = baseUrl.replaceAll("^[a-zA-Z]+://", "");
        int slash = s.indexOf('/');
        if (slash >= 0) {
            s = s.substring(0, slash);
        }
        int colon = s.indexOf(':');
        if (colon >= 0) {
            s = s.substring(0, colon);
        }
        return s;
    }

    public static void applyTo(Context ctx, DanmuView v) {
        SharedPreferences p = prefs(ctx);
        setMaxComments(p.getInt("danmu_maxload", MAX_COMMENTS));
        v.setShowScroll(p.getBoolean("danmu_scroll", true));
        v.setShowTop(p.getBoolean("danmu_top", true));
        v.setShowBottom(p.getBoolean("danmu_bottom", true));
        v.setAreaPct(p.getInt("danmu_area", 35));
        v.setSpeedMul(p.getFloat("danmu_speed", 1.0f));
        v.setOpacity(p.getFloat("danmu_opacity", 0.85f));
        v.setFontSize(p.getFloat("danmu_fontsize", 22f));
        v.setShowOutline(p.getBoolean("danmu_outline", true));
        v.setMaxActive(p.getInt("danmu_maxactive", 40));
        v.setDensityPct(p.getInt("danmu_density", 100));
        v.setRowSpacing(p.getFloat("danmu_rowspacing", 1.8f));
        v.setTargetFps(p.getInt("danmu_fps", 60));
        v.setCustomFps(p.getBoolean("danmu_custom_fps", false));
        v.setTimeScale(p.getFloat("danmu_timescale", 1.0f));
    }

    public static int offsetSec(Context ctx) {
        return prefs(ctx).getInt("danmu_offset", 0);
    }

    public void loadAsync(final String itemGuid, final String fileName, final String series,
                          final String epTitle, final int epNumber, final Callback cb) {
        cancelled = false;
        final String base = serverUrl(ctx);
        if (base.length() == 0) {
            postFail(cb, "还没设置弹幕服务器地址");
            return;
        }
        Log.i(TAG, "load: base=" + base + " file=" + fileName
                + " series=" + series + " ep=" + epNumber);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    doLoad(base, itemGuid, fileName, series, epTitle, epNumber, cb);
                } catch (Exception e) {
                    Log.w(TAG, "load: " + e);
                    postFail(cb, "弹幕加载失败：" + e.getMessage());
                }
            }
        }, "danmu-load").start();
    }

    private void doLoad(String base, String itemGuid, String fileName, String series,
                        String epTitle, int epNumber, Callback cb) {
        if (base.equals(deadBase) && System.currentTimeMillis() - deadAt < DEAD_TTL) {
            long left = (DEAD_TTL - (System.currentTimeMillis() - deadAt)) / 1000;
            Log.w(TAG, "熔断中，还剩 " + left + "s");
            postFail(cb, "弹幕服务器连不上（" + left + " 秒后自动重试）");
            return;
        }
        if (!probe(base)) {
            deadBase = base;
            deadAt = System.currentTimeMillis();
            postFail(cb, "弹幕服务器连不上：" + base);
            return;
        }

        int cached = cachedEp(itemGuid);
        if (cached > 0) {
            postStatus(cb, "弹幕：使用上次匹配结果");
            if (download(base, cached, cb)) {
                return;
            }
        }

        postStatus(cb, "弹幕：正在匹配…");
        int epId = 0;
        String matchedName = "";
        for (String candidate : candidates(fileName, series, epTitle, epNumber)) {
            if (cancelled) {
                return;
            }
            Match m = match(base, candidate);
            if (m == null || m.episodeId <= 0) {
                Log.i(TAG, "match 无结果: " + candidate);
                continue;
            }

            int wantEp = epNumber > 0 ? epNumber : epNumberOf(candidate);
            if (wantEp > 0 && m.epNumber > 0 && m.epNumber != wantEp) {
                Log.i(TAG, "match 集数不符 " + m.epNumber + " != " + wantEp + " (" + candidate + ")");
                continue;
            }
            epId = m.episodeId;
            matchedName = m.animeTitle + (m.epTitle.length() > 0 ? " " + m.epTitle : "");
            Log.i(TAG, "match ok: " + candidate + " -> " + matchedName + " epId=" + epId);
            break;
        }

        if (epId <= 0 && series != null && series.trim().length() > 0) {
            if (cancelled) {
                return;
            }
            postStatus(cb, "弹幕：搜索「" + series + "」…");
            int animeId = searchAnime(base, series);
            if (animeId > 0) {
                epId = pickEpisode(base, animeId, epNumber);
                matchedName = series;
                Log.i(TAG, "search 兜底: animeId=" + animeId + " epId=" + epId);
            }
        }

        if (epId <= 0) {
            postFail(cb, "没有匹配到弹幕（可到「我的 → 弹幕」手动填服务器，或换个集数试试）");
            return;
        }

        cacheEp(itemGuid, epId);
        postStatus(cb, "弹幕：" + (matchedName.length() > 0 ? matchedName : "已匹配") + "，下载中…");
        if (!download(base, epId, cb)) {
            postFail(cb, "弹幕下载失败（epId=" + epId + "）");
        }
    }

    private static List<String> candidates(String fileName, String series, String epTitle,
                                           int epNumber) {
        List<String> out = new ArrayList<String>();
        String f = fileName == null ? "" : fileName.trim();
        String s = series == null ? "" : series.trim();
        String t = epTitle == null ? "" : epTitle.trim();

        if (f.length() > 0) {
            String noExt = f.replaceFirst("\\.[A-Za-z0-9]{2,5}$", "");
            out.add(noExt);
            if (!noExt.equals(f)) {
                out.add(f);
            }
        }
        if (s.length() > 0 && epNumber > 0) {
            String two = epNumber < 10 ? "0" + epNumber : String.valueOf(epNumber);
            out.add(s + " S01E" + two);
            out.add(s + " - " + two);
            out.add(s + " 第" + epNumber + "集");
            out.add(s + " " + two);
        }
        if (t.length() > 0) {
            out.add(t);
            if (s.length() > 0 && !t.contains(s)) {
                out.add(s + " " + t);
            }
        }
        if (s.length() > 0) {
            out.add(s);
        }

        List<String> uniq = new ArrayList<String>();
        for (String c : out) {
            if (c.length() > 0 && !uniq.contains(c)) {
                uniq.add(c);
            }
        }
        return uniq;
    }

    private static class Match {
        int animeId;
        int episodeId;
        int epNumber;
        String animeTitle = "";
        String epTitle = "";
    }

    private Match match(String base, String fileName) {
        Match best = null;
        long t0 = System.currentTimeMillis();
        try {
            String body = "{\"fileName\":" + JSONObject.quote(fileName) + "}";
            String raw = postJson(base + "/api/v2/match", body);
            JSONObject j = new JSONObject(raw);
            JSONArray arr = j.optJSONArray("matches");
            if (arr == null || arr.length() == 0) {
                Log.i(TAG, "match " + (System.currentTimeMillis() - t0) + "ms 无匹配: " + fileName);
                return null;
            }
            best = new Match();
            JSONObject o = arr.getJSONObject(0);
            best.animeId = o.optInt("animeId", 0);
            best.episodeId = o.optInt("episodeId", 0);
            best.animeTitle = o.optString("animeTitle", "");
            best.epTitle = o.optString("episodeTitle", "");
            best.epNumber = epNumberOf(best.epTitle);
            Log.i(TAG, "match " + (System.currentTimeMillis() - t0) + "ms -> "
                    + best.animeTitle + " / " + best.epTitle);
        } catch (Exception e) {
            Log.w(TAG, "match fail: " + e);
        }
        return best;
    }

    private int searchAnime(String base, String keyword) {
        try {
            String url = base + "/api/v2/search/anime?keyword=" + URLEncoder.encode(keyword, "UTF-8");
            String raw = get(url);
            JSONArray arr = null;
            String trimmed = raw.trim();
            if (trimmed.startsWith("{")) {
                JSONObject o = new JSONObject(trimmed);
                arr = o.optJSONArray("animes");
                if (arr == null) {
                    arr = o.optJSONArray("data");
                }
            } else if (trimmed.startsWith("[")) {
                arr = new JSONArray(trimmed);
            }
            if (arr == null || arr.length() == 0) {
                return 0;
            }
            JSONObject first = arr.getJSONObject(0);
            return first.optInt("animeId", first.optInt("id", 0));
        } catch (Exception e) {
            Log.d(TAG, "search fail: " + e);
            return 0;
        }
    }

    private int pickEpisode(String base, int animeId, int epNumber) {
        try {
            String raw = get(base + "/api/v2/bangumi/" + animeId);
            JSONObject j = new JSONObject(raw);
            JSONArray eps = null;
            JSONObject bangumi = j.optJSONObject("bangumi");
            if (bangumi != null) {
                eps = bangumi.optJSONArray("episodes");
            }
            if (eps == null) {
                JSONObject data = j.optJSONObject("data");
                if (data != null) {
                    eps = data.optJSONArray("episodes");
                }
            }
            if (eps == null) {
                eps = j.optJSONArray("episodes");
            }
            if (eps == null || eps.length() == 0) {
                return 0;
            }
            int fallback = 0;
            for (int i = 0; i < eps.length(); i++) {
                JSONObject e = eps.getJSONObject(i);
                int id = e.optInt("episodeId", e.optInt("id", 0));
                if (id <= 0) {
                    continue;
                }
                if (fallback == 0) {
                    fallback = id;
                }
                int num = e.optInt("episodeNumber", e.optInt("ep", 0));
                if (num <= 0) {
                    num = epNumberOf(e.optString("episodeTitle", ""));
                }
                if (epNumber > 0 && num == epNumber) {
                    return id;
                }
            }
            return fallback;
        } catch (Exception e) {
            Log.d(TAG, "bangumi fail: " + e);
            return 0;
        }
    }

    public static class Anime {
        public int id;
        public String title = "";
        public String type = "";
        public int year;
    }

    public static class Ep {
        public int id;
        public String title = "";
        public int number;
    }

    public interface ListCallback<T> {
        void onResult(List<T> list, String error);
    }

    public void searchAsync(final String keyword, final ListCallback<Anime> cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Anime> out = new ArrayList<Anime>();
                String err = null;
                try {
                    out.addAll(searchAnimeList(serverUrl(ctx), keyword));
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final String er = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(out, er);
                    }
                });
            }
        }, "fntv-danmu-search").start();
    }

    public void episodesAsync(final int animeId, final ListCallback<Ep> cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Ep> out = new ArrayList<Ep>();
                String err = null;
                try {
                    out.addAll(episodesList(serverUrl(ctx), animeId));
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final String er = err;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        cb.onResult(out, er);
                    }
                });
            }
        }, "fntv-danmu-eps").start();
    }

    public void loadEpisodeAsync(final String itemGuid, final int epId, final Callback cb) {
        cancelled = false;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (itemGuid != null && itemGuid.length() > 0 && epId > 0) {
                        cacheEp(itemGuid, epId);
                    }
                    if (!download(serverUrl(ctx), epId, cb)) {
                        postFail(cb, "弹幕下载失败（epId=" + epId + "）");
                    }
                } catch (Exception e) {
                    postFail(cb, "弹幕下载失败：" + e.getMessage());
                }
            }
        }, "fntv-danmu-manual").start();
    }

    private List<Anime> searchAnimeList(String base, String keyword) throws Exception {
        String url = base + "/api/v2/search/anime?keyword="
                + URLEncoder.encode(keyword, "UTF-8");
        String raw = get(url);
        List<Anime> out = new ArrayList<Anime>();
        String trimmed = raw == null ? "" : raw.trim();
        JSONArray arr = null;
        if (trimmed.startsWith("{")) {
            JSONObject o = new JSONObject(trimmed);
            arr = o.optJSONArray("animes");
            if (arr == null) {
                arr = o.optJSONArray("data");
            }
        } else if (trimmed.startsWith("[")) {
            arr = new JSONArray(trimmed);
        }
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Anime a = new Anime();
            a.id = o.optInt("animeId", o.optInt("id", 0));
            a.title = o.optString("animeTitle", "");
            if (a.title.length() == 0) {
                a.title = o.optString("animeTitleChs", o.optString("title", ""));
            }
            a.type = o.optString("typeDescription", o.optString("type", ""));
            a.year = o.optInt("year", 0);
            if (a.id > 0 && a.title.length() > 0) {
                out.add(a);
            }
        }
        return out;
    }

    private List<Ep> episodesList(String base, int animeId) throws Exception {
        String raw = get(base + "/api/v2/bangumi/" + animeId);
        JSONObject j = new JSONObject(raw);
        JSONArray eps = null;
        JSONObject bangumi = j.optJSONObject("bangumi");
        if (bangumi != null) {
            eps = bangumi.optJSONArray("episodes");
        }
        if (eps == null) {
            JSONObject data = j.optJSONObject("data");
            if (data != null) {
                eps = data.optJSONArray("episodes");
            }
        }
        if (eps == null) {
            eps = j.optJSONArray("episodes");
        }
        List<Ep> out = new ArrayList<Ep>();
        if (eps == null) {
            return out;
        }
        for (int i = 0; i < eps.length(); i++) {
            JSONObject e = eps.getJSONObject(i);
            Ep ep = new Ep();
            ep.id = e.optInt("episodeId", e.optInt("id", 0));
            ep.title = e.optString("episodeTitle", "");
            ep.number = e.optInt("episodeNumber", e.optInt("ep", 0));
            if (ep.number <= 0) {
                ep.number = epNumberOf(ep.title);
            }
            if (ep.id > 0) {
                out.add(ep);
            }
        }
        return out;
    }

    private boolean download(String base, int epId, Callback cb) {
        long t0 = System.currentTimeMillis();
        try {
            String raw = get(base + "/api/v2/comment/" + epId + "?format=json");
            Log.i(TAG, "comment " + (System.currentTimeMillis() - t0) + "ms "
                    + raw.length() + "B epId=" + epId);
            final List<DanmuView.DanmuComment> list = parseComments(raw, maxComments);
            if (list.isEmpty()) {
                return false;
            }
            Log.i(TAG, "解析出 " + list.size() + " 条弹幕");

            final String name = "共 " + list.size() + " 条";
            ui.post(new Runnable() {
                @Override
                public void run() {
                    if (!cancelled && cb != null) {
                        cb.onLoaded(list, name);
                    }
                }
            });
            return true;
        } catch (Exception e) {
            Log.d(TAG, "comment fail: " + e);
            return false;
        }
    }

    public static List<DanmuView.DanmuComment> parseComments(String raw, int maxComments)
            throws Exception {
        List<DanmuView.DanmuComment> list = new ArrayList<DanmuView.DanmuComment>();
        if (raw == null) {
            return list;
        }
        JSONArray arr = null;
        String trimmed = raw.trim();
        if (trimmed.startsWith("{")) {
            JSONObject j = new JSONObject(trimmed);
            arr = j.optJSONArray("comments");
            if (arr == null) {
                arr = j.optJSONArray("data");
            }
        } else if (trimmed.startsWith("[")) {
            arr = new JSONArray(trimmed);
        }
        if (arr == null || arr.length() == 0) {
            return list;
        }

        int total = arr.length();
        int cap = maxComments > 0 ? maxComments : total;
        float keep = total > cap ? (float) cap / total : 1f;

        for (int i = 0; i < total; i++) {
            if (keep < 1f && Math.random() >= keep) {
                continue;
            }
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            String text = o.optString("m", "");
            if (text.length() == 0) {
                continue;
            }
            DanmuView.DanmuComment c = new DanmuView.DanmuComment();
            c.text = text;
            String p = o.optString("p", "");
            if (p.indexOf(',') >= 0) {
                String[] parts = p.split(",");
                c.time = parseFloat(parts.length > 0 ? parts[0] : "0");
                c.type = parts.length > 1 ? (int) parseFloat(parts[1]) : 1;
                int rgb = parts.length > 2 ? (int) parseFloat(parts[2]) : 0xFFFFFF;
                c.color = 0xFF000000 | (rgb & 0xFFFFFF);
            } else {
                c.time = parseFloat(p.length() > 0 ? p : o.optString("t", "0"));
                c.type = o.optInt("type", 1);
                c.color = 0xFF000000 | (o.optInt("c", 0xFFFFFF) & 0xFFFFFF);
            }
            if (c.type != 4 && c.type != 5) {
                c.type = 1;
            }
            if (c.time < 0) {
                c.time = 0;
            }
            list.add(c);
        }
        return list;
    }

    private static float parseFloat(String s) {
        try {
            return Float.parseFloat(s.trim());
        } catch (Exception e) {
            return 0f;
        }
    }

    private static final Pattern XML_D =
            Pattern.compile("(?s)<d\\s+p\\s*=\\s*\"([^\"]*)\"[^>]*>(.*?)</d>");
    private static final Pattern XML_ENT =
            Pattern.compile("&(#[xX]?[0-9a-fA-F]+|amp|lt|gt|quot|apos);");
    private static final Pattern ASS_TAG = Pattern.compile("\\{[^}]*\\}");

    private static String extOf(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase();
    }

    public static List<DanmuView.DanmuComment> parseLocal(String raw, String fileName, int maxComments)
            throws Exception {
        List<DanmuView.DanmuComment> out = new ArrayList<DanmuView.DanmuComment>();
        if (raw == null) {
            return out;
        }
        String body = raw.trim();
        if (body.length() == 0) {
            return out;
        }

        if (body.charAt(0) == '\uFEFF') {
            body = body.substring(1).trim();
        }
        String ext = extOf(fileName);
        if ("ass".equals(ext) || "ssa".equals(ext)) {
            return cap(parseAss(body), maxComments);
        }
        if ("xml".equals(ext) || body.startsWith("<")) {
            return cap(parseXml(body), maxComments);
        }
        if ("json".equals(ext) || body.startsWith("{") || body.startsWith("[")) {
            boolean cStyle = body.contains("\"c\"") && !body.contains("\"p\"");
            out = cStyle ? parseCJson(body) : parseComments(body, maxComments);
            if (out.isEmpty()) {
                out = cStyle ? parseComments(body, maxComments) : parseCJson(body);
            }
            return cap(out, maxComments);
        }
        return out;
    }

    private static List<DanmuView.DanmuComment> cap(List<DanmuView.DanmuComment> list, int max) {
        if (max <= 0 || list.size() <= max) {
            return list;
        }
        List<DanmuView.DanmuComment> keep = new ArrayList<DanmuView.DanmuComment>(max);
        double step = (double) list.size() / max;
        for (int i = 0; i < max; i++) {
            keep.add(list.get((int) (i * step)));
        }
        return keep;
    }

    private static List<DanmuView.DanmuComment> parseXml(String body) {
        List<DanmuView.DanmuComment> out = new ArrayList<DanmuView.DanmuComment>();
        Matcher m = XML_D.matcher(body);
        while (m.find()) {
            String p = m.group(1);
            String text = unescapeXml(m.group(2)).trim();
            if (text.length() == 0) {
                continue;
            }
            String[] f = p.split(",");
            DanmuView.DanmuComment c = new DanmuView.DanmuComment();
            c.text = text;
            c.time = parseFloat(f.length > 0 ? f[0] : "0");

            c.type = f.length > 1 ? (int) parseFloat(f[1]) : 1;
            int rgb = f.length > 3 ? (int) parseFloat(f[3]) : 0xFFFFFF;
            c.color = 0xFF000000 | (rgb & 0xFFFFFF);
            if (c.type != 4 && c.type != 5) {
                c.type = 1;
            }
            if (c.time < 0) {
                c.time = 0;
            }
            out.add(c);
        }
        return out;
    }

    private static List<DanmuView.DanmuComment> parseCJson(String body) {
        List<DanmuView.DanmuComment> out = new ArrayList<DanmuView.DanmuComment>();
        try {
            JSONArray arr;
            if (body.startsWith("{")) {
                JSONObject root = new JSONObject(body);
                arr = root.optJSONArray("comments");
                if (arr == null) {
                    arr = root.optJSONArray("data");
                }
            } else {
                arr = new JSONArray(body);
            }
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String text = o.optString("m", "");
                String c = o.optString("c", "");
                if (text.length() == 0 || c.length() == 0) {
                    continue;
                }
                String[] f = c.split(",");
                DanmuView.DanmuComment d = new DanmuView.DanmuComment();
                d.text = text;
                d.time = Math.max(0f, parseFloat(f[0]));
                int rgb = f.length > 1 ? (int) parseFloat(f[1]) : 0xFFFFFF;
                d.color = 0xFF000000 | (rgb & 0xFFFFFF);
                d.type = f.length > 2 ? (int) parseFloat(f[2]) : 1;
                if (d.type != 4 && d.type != 5) {
                    d.type = 1;
                }
                out.add(d);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static List<DanmuView.DanmuComment> parseAss(String body) {
        List<DanmuView.DanmuComment> out = new ArrayList<DanmuView.DanmuComment>();
        String[] lines = body.split("\r?\n");
        for (String line : lines) {
            String s = line.trim();
            if (!s.startsWith("Dialogue:")) {
                continue;
            }
            String[] f = s.substring("Dialogue:".length()).split(",", 10);
            if (f.length < 10) {
                continue;
            }
            float t = assTime(f[1]);
            String text = ASS_TAG.matcher(f[9]).replaceAll("").trim();
            if (text.length() == 0) {
                continue;
            }
            DanmuView.DanmuComment c = new DanmuView.DanmuComment();
            c.text = text;
            c.time = Math.max(0f, t);
            c.color = 0xFFFFFFFF;
            c.type = 1;
            String tags = f[9];
            if (tags.contains("\\an8") || tags.contains("\\a6")) {
                c.type = 5;
            } else if (tags.contains("\\an2") || tags.contains("\\a2")) {
                c.type = 4;
            }
            out.add(c);
        }
        return out;
    }

    private static float assTime(String s) {
        String[] p = s.trim().split(":");
        if (p.length != 3) {
            return 0f;
        }
        try {
            return Integer.parseInt(p[0].trim()) * 3600f
                    + Integer.parseInt(p[1].trim()) * 60f
                    + Float.parseFloat(p[2].trim());
        } catch (Exception e) {
            return 0f;
        }
    }

    private static String unescapeXml(String s) {
        if (s == null || s.indexOf('&') < 0) {
            return s == null ? "" : s;
        }
        Matcher m = XML_ENT.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String g = m.group(1);
            String rep;
            if ("amp".equals(g)) {
                rep = "&";
            } else if ("lt".equals(g)) {
                rep = "<";
            } else if ("gt".equals(g)) {
                rep = ">";
            } else if ("quot".equals(g)) {
                rep = "\"";
            } else if ("apos".equals(g)) {
                rep = "'";
            } else {
                try {
                    int cp = g.charAt(1) == 'x' || g.charAt(1) == 'X'
                            ? Integer.parseInt(g.substring(2), 16)
                            : Integer.parseInt(g.substring(1));
                    rep = new String(Character.toChars(cp));
                } catch (Exception e) {
                    rep = m.group(0);
                }
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static int epNumberOf(String text) {
        if (text == null) {
            return 0;
        }
        Matcher m = EP_IN_TITLE.matcher(text);
        if (m.find()) {
            return (int) parseFloat(m.group(1));
        }
        m = EP_CN.matcher(text);
        if (m.find()) {
            return (int) parseFloat(m.group(1));
        }
        return 0;
    }

    private int cachedEp(String itemGuid) {
        if (itemGuid == null || itemGuid.length() == 0) {
            return 0;
        }
        try {
            JSONObject j = new JSONObject(prefs(ctx).getString(K_EP_CACHE, "{}"));
            return j.optInt(itemGuid, 0);
        } catch (Exception e) {
            return 0;
        }
    }

    private void cacheEp(String itemGuid, int epId) {
        if (itemGuid == null || itemGuid.length() == 0 || epId <= 0) {
            return;
        }
        try {
            JSONObject j = new JSONObject(prefs(ctx).getString(K_EP_CACHE, "{}"));
            j.put(itemGuid, epId);

            if (j.length() > 300) {
                j = new JSONObject();
                j.put(itemGuid, epId);
            }
            prefs(ctx).edit().putString(K_EP_CACHE, j.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private static String get(String url) throws Exception {
        return get(url, CONNECT_TIMEOUT, READ_TIMEOUT);
    }

    private static String get(String url, int connectMs, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setRequestProperty("Accept", "application/json");
        try {
            return readAll(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static String postJson(String url, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(CONNECT_TIMEOUT);
        c.setReadTimeout(READ_TIMEOUT);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Accept", "application/json");
        try {
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.flush();
            os.close();
            return readAll(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static boolean probe(String base) {
        String host;
        int port;
        try {
            URL u = new URL(base);
            host = u.getHost();
            port = u.getPort() > 0 ? u.getPort() : 80;
        } catch (Exception e) {
            Log.w(TAG, "probe 地址非法: " + base);
            return false;
        }
        java.net.Socket s = new java.net.Socket();
        long t0 = System.currentTimeMillis();
        try {
            s.connect(new java.net.InetSocketAddress(host, port), 3000);
            Log.i(TAG, "probe ok " + host + ":" + port
                    + " " + (System.currentTimeMillis() - t0) + "ms");
            return true;
        } catch (Exception e) {
            Log.w(TAG, "probe fail " + host + ":" + port + " -> " + e);
            return false;
        } finally {
            try {
                s.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static String readAll(InputStream in) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) {
            sb.append(line);
        }
        r.close();
        return sb.toString();
    }

    private void postStatus(final Callback cb, final String msg) {
        if (cb == null) {
            return;
        }
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!cancelled) {
                    cb.onStatus(msg);
                }
            }
        });
    }

    private void postFail(final Callback cb, final String msg) {
        if (cb == null) {
            return;
        }
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!cancelled) {
                    cb.onFailed(msg);
                }
            }
        });
    }
}

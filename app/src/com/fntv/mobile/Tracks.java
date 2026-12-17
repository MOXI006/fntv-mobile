package com.fntv.mobile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

public final class Tracks {
    private static final int PLAY_TIMEOUT_MS = 60000;

    public static class AudioTrack {
        public String guid = "";
        public String language = "";
        public String codecName = "";
        public String channelLayout = "";
        public int channels;
        public int bps;
        public int sampleRate;
        public boolean isDefault;

        public String label(int index) {
            StringBuilder sb = new StringBuilder();
            sb.append("音轨 ").append(index + 1);
            if (language.length() > 0) {
                sb.append("  ").append(prettyLang(language));
            }
            if (codecName.length() > 0) {
                sb.append("  ").append(codecName.toUpperCase());
            }
            if (channels > 0) {
                sb.append("  ").append(channels == 8 ? "7.1" : channels == 6 ? "5.1" : channels + "ch");
            }
            if (isDefault) {
                sb.append("  [默认]");
            }
            return sb.toString();
        }
    }

    public static class SubtitleTrack {
        public String guid = "";
        public String title = "";
        public String language = "";
        public String codecName = "";
        public String format = "";
        public boolean isExternal;
        public boolean isDefault;

        public boolean isBitmap;

        public String label(int index) {
            StringBuilder sb = new StringBuilder();
            sb.append("字幕 ").append(index + 1);
            if (title.length() > 0) {
                sb.append("  ").append(title);
            } else if (language.length() > 0) {
                sb.append("  ").append(prettyLang(language));
            }
            String fmt = format.length() > 0 ? format : codecName;
            if (fmt.length() > 0) {
                sb.append("  ").append(fmt.toUpperCase());
            }
            if (!isExternal) {
                sb.append("  [内嵌]");
            }
            if (isDefault) {
                sb.append("  [默认]");
            }
            return sb.toString();
        }
    }

    public static class Info {
        public final List<AudioTrack> audios = new ArrayList<AudioTrack>();
        public final List<SubtitleTrack> subtitles = new ArrayList<SubtitleTrack>();
        public String videoGuid = "";
        public String videoCodec = "";
        public String resolution = "";
        public int videoBps;
        public int duration;

        public String fileName = "";
    }

    public static class Quality {
        public String resolution = "";
        public int bitrate;

        public String label() {
            String res = resolution.length() > 0 ? resolution.toUpperCase() : "未知";
            if (bitrate > 0) {
                return res + "  " + Math.round(bitrate / 1000000f * 10) / 10f + " Mbps";
            }
            return res;
        }
    }

    public static class Episode {
        public String guid = "";
        public String title = "";
        public int number;
        public int duration;
        public int watchedTs;
    }

    public static class Season {
        public String guid = "";
        public String title = "";
        public int number;
        public int episodeCount;
    }

    private Tracks() {
    }

    public static String prettyLang(String lang) {
        String l = lang == null ? "" : lang.toLowerCase();

        if (l.length() == 0 || l.startsWith("zz") || l.equals("und") || l.equals("mul")
                || l.equals("zxx") || l.equals("mis") || l.contains("unknow")) {
            return "其他";
        }
        String c = iso2(l);
        if (c.equals("zh")) {
            return "中文";
        }
        if (c.equals("en")) {
            return "英语";
        }
        if (c.equals("ja")) {
            return "日语";
        }
        if (c.equals("ko")) {
            return "韩语";
        }
        if (c.equals("vi")) {
            return "越南语";
        }
        if (c.equals("th")) {
            return "泰语";
        }
        if (c.equals("fr")) {
            return "法语";
        }
        if (c.equals("de")) {
            return "德语";
        }
        if (c.equals("es")) {
            return "西班牙语";
        }
        if (c.equals("pt")) {
            return "葡萄牙语";
        }
        if (c.equals("ru")) {
            return "俄语";
        }
        if (c.equals("it")) {
            return "意大利语";
        }
        if (c.equals("ar")) {
            return "阿拉伯语";
        }
        if (c.equals("hi")) {
            return "印地语";
        }
        if (c.equals("id")) {
            return "印尼语";
        }
        if (c.equals("ms")) {
            return "马来语";
        }
        if (c.equals("tr")) {
            return "土耳其语";
        }
        if (c.equals("pl")) {
            return "波兰语";
        }
        if (c.equals("nl")) {
            return "荷兰语";
        }
        if (c.equals("sv")) {
            return "瑞典语";
        }
        if (c.equals("da")) {
            return "丹麦语";
        }
        if (c.equals("no")) {
            return "挪威语";
        }
        if (c.equals("fi")) {
            return "芬兰语";
        }
        if (c.equals("cs")) {
            return "捷克语";
        }
        if (c.equals("hu")) {
            return "匈牙利语";
        }
        if (c.equals("el")) {
            return "希腊语";
        }
        if (c.equals("he")) {
            return "希伯来语";
        }
        if (c.equals("uk")) {
            return "乌克兰语";
        }
        if (c.equals("ro")) {
            return "罗马尼亚语";
        }
        if (c.equals("bg")) {
            return "保加利亚语";
        }
        if (c.equals("hr")) {
            return "克罗地亚语";
        }
        if (c.equals("sr")) {
            return "塞尔维亚语";
        }
        if (c.equals("sk")) {
            return "斯洛伐克语";
        }
        if (c.equals("sl")) {
            return "斯洛文尼亚语";
        }
        if (c.equals("et")) {
            return "爱沙尼亚语";
        }
        if (c.equals("lv")) {
            return "拉脱维亚语";
        }
        if (c.equals("lt")) {
            return "立陶宛语";
        }
        if (c.equals("is")) {
            return "冰岛语";
        }
        return lang;
    }

    private static String iso2(String l) {
        if (l.startsWith("chi") || l.startsWith("zho")) {
            return "zh";
        }
        if (l.startsWith("eng")) {
            return "en";
        }
        if (l.startsWith("jpn")) {
            return "ja";
        }
        if (l.startsWith("kor")) {
            return "ko";
        }
        if (l.startsWith("vie")) {
            return "vi";
        }
        if (l.startsWith("tha")) {
            return "th";
        }
        if (l.startsWith("fre") || l.startsWith("fra")) {
            return "fr";
        }
        if (l.startsWith("ger") || l.startsWith("deu")) {
            return "de";
        }
        if (l.startsWith("spa")) {
            return "es";
        }
        if (l.startsWith("por")) {
            return "pt";
        }
        if (l.startsWith("rus")) {
            return "ru";
        }
        if (l.startsWith("ita")) {
            return "it";
        }
        if (l.startsWith("ara")) {
            return "ar";
        }
        if (l.startsWith("hin")) {
            return "hi";
        }
        if (l.startsWith("ind")) {
            return "id";
        }
        if (l.startsWith("may") || l.startsWith("msa")) {
            return "ms";
        }
        if (l.startsWith("tur")) {
            return "tr";
        }
        if (l.startsWith("pol")) {
            return "pl";
        }
        if (l.startsWith("dut") || l.startsWith("nld")) {
            return "nl";
        }
        if (l.startsWith("swe")) {
            return "sv";
        }
        if (l.startsWith("dan")) {
            return "da";
        }
        if (l.startsWith("nor")) {
            return "no";
        }
        if (l.startsWith("fin")) {
            return "fi";
        }
        if (l.startsWith("cze") || l.startsWith("ces")) {
            return "cs";
        }
        if (l.startsWith("hun")) {
            return "hu";
        }
        if (l.startsWith("gre") || l.startsWith("ell")) {
            return "el";
        }
        if (l.startsWith("heb")) {
            return "he";
        }
        if (l.startsWith("ukr")) {
            return "uk";
        }
        if (l.startsWith("rum") || l.startsWith("ron")) {
            return "ro";
        }
        if (l.startsWith("bul")) {
            return "bg";
        }
        if (l.startsWith("hrv")) {
            return "hr";
        }
        if (l.startsWith("srp")) {
            return "sr";
        }
        if (l.startsWith("slo") || l.startsWith("slk")) {
            return "sk";
        }
        if (l.startsWith("slv")) {
            return "sl";
        }
        if (l.startsWith("est")) {
            return "et";
        }
        if (l.startsWith("lav")) {
            return "lv";
        }
        if (l.startsWith("lit")) {
            return "lt";
        }
        if (l.startsWith("ice") || l.startsWith("isl")) {
            return "is";
        }
        return l.length() >= 2 ? l.substring(0, 2) : l;
    }

    public static Info fetch(String proxy, String itemGuid) throws Exception {
        String raw = null;
        try {
            raw = get(proxy + "/v/api/v1/stream/list/" + itemGuid + "?before_play=1");
        } catch (Exception e) {
            raw = get(proxy + "/v/api/v1/stream/list/" + itemGuid);
        }
        JSONObject root = new JSONObject(raw);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            data = root;
        }

        Info info = new Info();

        JSONArray files = data.optJSONArray("files");
        if (files != null) {
            String remote = "";
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.optJSONObject(i);
                if (f == null) {
                    continue;
                }
                String name = f.optString("file_name", "");
                String path = f.optString("path", "");
                if (name.length() == 0) {
                    int slash = path.lastIndexOf('/');
                    name = slash >= 0 ? path.substring(slash + 1) : path;
                }
                if (name.length() == 0) {
                    continue;
                }
                if (!path.matches("^\\d+-\\d+-.*")) {
                    info.fileName = name;
                    break;
                }
                if (remote.length() == 0) {
                    remote = name;
                }
            }
            if (info.fileName.length() == 0) {
                info.fileName = remote;
            }
        }

        JSONObject vs = firstOf(data, "video_streams", "video_stream");
        if (vs != null) {
            info.videoGuid = vs.optString("guid", "");
            info.videoCodec = vs.optString("codec_name", vs.optString("codec", ""));
            info.videoBps = vs.optInt("bps", 0);
            info.duration = vs.optInt("duration", 0);
            String res = vs.optString("resolution_type", "");
            if (res.length() == 0) {
                int w = vs.optInt("width", 0);
                int h = vs.optInt("height", 0);
                if (h >= 2000) {
                    res = "4k";
                } else if (h >= 1000) {
                    res = "1080p";
                } else if (h >= 700) {
                    res = "720p";
                } else if (h > 0) {
                    res = h + "p";
                }
            }
            info.resolution = res;
        }

        JSONArray as = arrayOf(data, "audio_streams");
        if (as != null) {
            for (int i = 0; i < as.length(); i++) {
                JSONObject o = as.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                AudioTrack t = new AudioTrack();
                t.guid = o.optString("guid", "");
                t.language = o.optString("language", "");
                t.codecName = o.optString("codec_name", o.optString("codec", ""));
                t.channelLayout = o.optString("channel_layout", "");
                t.channels = o.optInt("channels", 0);
                t.bps = o.optInt("bps", 0);
                t.sampleRate = o.optInt("sample_rate", 0);
                t.isDefault = o.optInt("is_default", 0) != 0;
                if (t.guid.length() > 0) {
                    info.audios.add(t);
                }
            }
        }

        JSONArray ss = arrayOf(data, "subtitle_streams");
        if (ss != null) {
            for (int i = 0; i < ss.length(); i++) {
                JSONObject o = ss.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                SubtitleTrack t = new SubtitleTrack();
                t.guid = o.optString("guid", "");
                t.title = o.optString("title", "");
                t.language = o.optString("language", "");
                t.codecName = o.optString("codec_name", "");
                t.format = o.optString("format", "");
                t.isExternal = o.optInt("is_external", 0) != 0;
                t.isDefault = o.optInt("is_default", 0) != 0;

                if (o.has("is_bitmap")) {
                    t.isBitmap = o.optInt("is_bitmap", 0) != 0;
                } else {
                    String cn = t.codecName.toLowerCase();
                    t.isBitmap = cn.contains("pgs") || cn.contains("dvd_sub")
                            || cn.contains("vobsub") || cn.contains("dvb_sub");
                }
                if (t.guid.length() > 0) {
                    info.subtitles.add(t);
                }
            }
        }

        return info;
    }

    private static JSONObject firstOf(JSONObject o, String arrayKey, String objectKey) {
        JSONArray arr = o.optJSONArray(arrayKey);
        if (arr != null && arr.length() > 0) {
            return arr.optJSONObject(0);
        }
        return o.optJSONObject(objectKey);
    }

    private static JSONArray arrayOf(JSONObject o, String key) {
        JSONArray arr = o.optJSONArray(key);
        if (arr != null) {
            return arr;
        }
        JSONObject single = o.optJSONObject(key);
        if (single != null) {
            JSONArray out = new JSONArray();
            out.put(single);
            return out;
        }
        return null;
    }

    public static String switchAudio(String proxy, String mediaGuid, Info info,
                                     AudioTrack audio, String subtitleGuid, int startSec) throws Exception {
        return requestStream(proxy, mediaGuid, info, audio, subtitleGuid,
                info == null ? "" : info.resolution, info == null ? 0 : info.videoBps, startSec);
    }

    public static String requestStream(String proxy, String mediaGuid, Info info, AudioTrack audio,
                                       String subtitleGuid, String resolution, int bitrate,
                                       int startSec) throws Exception {
        JSONObject body = new JSONObject();
        body.put("media_guid", mediaGuid);
        body.put("video_guid", info == null ? "" : info.videoGuid);
        String vc = info == null || info.videoCodec.length() == 0 ? "h264" : info.videoCodec;
        body.put("video_encoder", vc);
        body.put("resolution", resolution == null || resolution.length() == 0 ? "1080p" : resolution);
        body.put("bitrate", bitrate);
        body.put("startTimestamp", Math.max(0, startSec));
        if (audio != null) {
            body.put("audio_encoder", audio.codecName.length() > 0 ? audio.codecName : "aac");
            body.put("audio_guid", audio.guid);
            body.put("channels", audio.channels >= 6 ? 6 : 2);
        }
        body.put("subtitle_guid", subtitleGuid == null ? "" : subtitleGuid);

        String raw = postJson(proxy + "/v/api/v1/play/play", body.toString(), PLAY_TIMEOUT_MS);
        JSONObject root = new JSONObject(raw);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new Exception(root.optString("msg", "服务端没有返回播放地址"));
        }
        String link = data.optString("play_link", "");
        if (link.length() == 0) {
            throw new Exception(root.optString("msg", "服务端没有返回播放地址"));
        }
        return link;
    }

    public static List<Episode> episodes(String proxy, String seriesGuid) throws Exception {
        List<Episode> out = new ArrayList<Episode>();
        if (seriesGuid == null || seriesGuid.length() == 0) {
            return out;
        }
        String raw = get(proxy + "/v/api/v1/episode/list/" + seriesGuid);
        JSONObject root = new JSONObject(raw);
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) {
            JSONObject data = root.optJSONObject("data");
            if (data != null) {
                arr = data.optJSONArray("episodes");
            }
        }
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Episode e = new Episode();
            e.guid = o.optString("guid", "");
            e.title = o.optString("title", "");
            e.number = o.optInt("episode_number", 0);
            e.duration = o.optInt("duration", 0);
            e.watchedTs = o.optInt("watched_ts", 0);
            if (e.guid.length() > 0) {
                out.add(e);
            }
        }
        return out;
    }

    public static List<Season> seasons(String proxy, String seriesGuid) throws Exception {
        List<Season> out = new ArrayList<Season>();
        if (seriesGuid == null || seriesGuid.length() == 0) {
            return out;
        }
        String raw = get(proxy + "/v/api/v1/season/list/" + seriesGuid);
        JSONObject root = new JSONObject(raw);
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) {
            JSONObject data = root.optJSONObject("data");
            if (data != null) {
                arr = data.optJSONArray("seasons");
            }
        }
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Season s = new Season();
            s.guid = o.optString("guid", "");
            s.title = o.optString("title", "");
            s.number = o.optInt("season_number", 0);
            s.episodeCount = o.optInt("local_number_of_episodes", o.optInt("episode_number", 0));
            if (s.guid.length() > 0) {
                out.add(s);
            }
        }
        return out;
    }

    public static JSONObject playInfo(String proxy, String itemGuid) throws Exception {
        JSONObject body = new JSONObject();
        body.put("item_guid", itemGuid);
        String raw = postJson(proxy + "/v/api/v1/play/info", body.toString());
        JSONObject root = new JSONObject(raw);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new Exception(root.optString("msg", "没有拿到播放信息"));
        }
        return data;
    }

    public static List<Quality> qualities(String proxy, String mediaGuid) throws Exception {
        List<Quality> out = new ArrayList<Quality>();
        JSONObject body = new JSONObject();
        body.put("media_guid", mediaGuid);
        String raw = postJson(proxy + "/v/api/v1/play/quality", body.toString());
        JSONObject root = new JSONObject(raw);
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) {
            JSONObject data = root.optJSONObject("data");
            if (data != null) {
                arr = data.optJSONArray("qualities");
            }
        }
        if (arr == null) {
            return out;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Quality q = new Quality();
            q.resolution = o.optString("resolution", "");
            q.bitrate = o.optInt("bitrate", 0);
            if (q.resolution.length() > 0) {
                out.add(q);
            }
        }
        return out;
    }

    public static String downloadSubtitle(String proxy, String guid) throws Exception {
        byte[] bytes = getBytes(proxy + "/v/api/v1/subtitle/dl/" + guid);
        if (bytes == null || bytes.length == 0) {
            throw new Exception("字幕内容为空");
        }
        String utf8 = new String(bytes, Charset.forName("UTF-8"));
        if (utf8.indexOf('\uFFFD') >= 0) {
            try {
                return new String(bytes, Charset.forName("GBK"));
            } catch (Exception ignored) {
            }
        }
        return utf8;
    }

    private static String get(String url) throws Exception {
        return readAll(getStream(url));
    }

    private static InputStream getStream(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(20000);
        int code = c.getResponseCode();
        if (code >= 400) {
            throw new Exception("HTTP " + code);
        }
        return c.getInputStream();
    }

    private static byte[] getBytes(String url) throws Exception {
        InputStream in = getStream(url);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        in.close();
        return bos.toByteArray();
    }

    private static String postJson(String url, String body) throws Exception {
        return postJson(url, body, 20000);
    }

    private static String postJson(String url, String body, int readTimeoutMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(readTimeoutMs);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        OutputStream os = c.getOutputStream();
        os.write(body.getBytes("UTF-8"));
        os.flush();
        os.close();
        int code = c.getResponseCode();
        if (code >= 400) {
            throw new Exception("HTTP " + code);
        }
        return readAll(c.getInputStream());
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
}

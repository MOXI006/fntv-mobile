package com.fntv.mobile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Subtitle {
    public static class Cue {
        public long startMs;
        public long endMs;
        public String text = "";

        public Cue(long startMs, long endMs, String text) {
            this.startMs = startMs;
            this.endMs = endMs;
            this.text = text;
        }
    }

    private static final Pattern TS = Pattern.compile(
            "(?:(\\d{1,3}):)?(\\d{1,2}):(\\d{1,2})[,.](\\d{1,3})");
    private static final Pattern ASS_TAG = Pattern.compile("\\{[^}]*\\}");

    private Subtitle() {
    }

    public static List<Cue> parse(String content, String format) {
        List<Cue> out = new ArrayList<Cue>();
        if (content == null || content.length() == 0) {
            return out;
        }
        String body = content.replace("\r\n", "\n").replace('\r', '\n');
        String fmt = format == null ? "" : format.toLowerCase();
        boolean looksAss = body.contains("[Events]") || body.contains("Dialogue:");
        if (fmt.contains("ass") || fmt.contains("ssa") || looksAss) {
            parseAss(body, out);
        }
        if (out.isEmpty()) {
            parseSrtLike(body, out);
        }
        Collections.sort(out, new Comparator<Cue>() {
            @Override
            public int compare(Cue a, Cue b) {
                return Long.compare(a.startMs, b.startMs);
            }
        });
        return out;
    }

    private static void parseAss(String body, List<Cue> out) {
        int idxStart = 1;
        int idxEnd = 2;
        int idxText = 9;
        int fieldCount = 10;
        boolean inEvents = false;

        String[] lines = body.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.length() == 0) {
                continue;
            }
            if (line.startsWith("[")) {
                inEvents = line.toLowerCase().startsWith("[events]");
                continue;
            }
            if (!inEvents) {
                continue;
            }
            if (line.regionMatches(true, 0, "Format:", 0, 7)) {
                String[] cols = line.substring(7).split(",");
                fieldCount = cols.length;
                for (int i = 0; i < cols.length; i++) {
                    String c = cols[i].trim().toLowerCase();
                    if (c.equals("start")) {
                        idxStart = i;
                    } else if (c.equals("end")) {
                        idxEnd = i;
                    } else if (c.equals("text")) {
                        idxText = i;
                    }
                }
                continue;
            }
            if (!line.regionMatches(true, 0, "Dialogue:", 0, 9)) {
                continue;
            }
            String rest = line.substring(9);
            String[] parts = rest.split(",", fieldCount);
            if (parts.length <= idxText || parts.length <= idxEnd) {
                continue;
            }
            long start = parseTs(parts[idxStart]);
            long end = parseTs(parts[idxEnd]);
            if (end <= start) {
                continue;
            }
            String text = cleanAss(parts[idxText]);
            if (text.length() == 0) {
                continue;
            }
            out.add(new Cue(start, end, text));
        }
    }

    private static String cleanAss(String s) {
        String t = ASS_TAG.matcher(s).replaceAll("");
        t = t.replace("\\N", "\n").replace("\\n", "\n");
        t = t.replace("\\h", " ");
        return t.trim();
    }

    private static void parseSrtLike(String body, List<Cue> out) {
        String[] blocks = body.split("\n\\s*\n");
        for (String block : blocks) {
            String[] lines = block.trim().split("\n");
            int arrowLine = -1;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].contains("-->")) {
                    arrowLine = i;
                    break;
                }
            }
            if (arrowLine < 0) {
                continue;
            }
            String[] times = lines[arrowLine].split("-->");
            if (times.length < 2) {
                continue;
            }
            long start = parseTs(times[0]);
            long end = parseTs(times[1]);
            if (end <= start) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = arrowLine + 1; i < lines.length; i++) {
                String t = lines[i].trim();
                if (t.length() == 0) {
                    continue;
                }

                if (t.startsWith("NOTE") || t.startsWith("STYLE") || t.startsWith("REGION")) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(t);
            }
            String text = sb.toString().replaceAll("<[^>]+>", "").trim();
            if (text.length() == 0) {
                continue;
            }
            out.add(new Cue(start, end, text));
        }
    }

    private static long parseTs(String s) {
        Matcher m = TS.matcher(s == null ? "" : s);
        if (!m.find()) {
            return 0;
        }
        long h = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
        long min = Long.parseLong(m.group(2));
        long sec = Long.parseLong(m.group(3));
        String ms = m.group(4);
        long milli;
        if (ms.length() == 1) {
            milli = Long.parseLong(ms) * 100;
        } else if (ms.length() == 2) {
            milli = Long.parseLong(ms) * 10;
        } else {
            milli = Long.parseLong(ms);
        }
        return ((h * 60 + min) * 60 + sec) * 1000 + milli;
    }
}

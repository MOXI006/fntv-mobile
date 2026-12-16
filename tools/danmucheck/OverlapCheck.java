package com.fntv.mobile;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class OverlapCheck {
    private static final int W = 1080;
    private static final int H = 1920;
    private static final float DENSITY = 3f;
    private static final float FONT_DP = 22f;
    private static final float ROW_SPACING = 1.8f;
    private static final float TEXT_H = FONT_DP * DENSITY;
    private static final float LINE_H = TEXT_H * ROW_SPACING;
    private static final int MAX_ACTIVE = 40;
    private static final float PLAYBACK = 1f;
    private static final float SPEED_MUL = 1f;
    private static final float PASS_SEC = DanmuRows.PASS_SEC;

    private static int fails;

    public static void main(String[] args) {
        run("正常密度 20 条/秒", 20, 1);
        run("高密度 60 条/秒", 60, 2);
        run("慢速 0.4x", 20, 3, 0.4f);
        run("快速 2.0x", 40, 4, 2.0f);
        run("全是长弹幕", 15, 5, 1f, 40, 80);
        System.out.println();
        System.out.println(fails == 0 ? ("全部通过") : ("失败 " + fails + " 项"));
        if (fails > 0) {
            System.exit(1);
        }
    }

    private static void run(String name, int perSec, long seed) {
        run(name, perSec, seed, 1f, 1, 80);
    }

    private static void run(String name, int perSec, long seed, float speedMul) {
        run(name, perSec, seed, speedMul, 1, 80);
    }

    private static void run(String name, int perSec, long seed, float speedMul,
                            int minLen, int maxLen) {
        Random rnd = new Random(seed);
        List<DanmuView.Item> pool = buildPool(rnd, perSec, minLen, maxLen);
        List<DanmuView.Item> scroll = new ArrayList<DanmuView.Item>();
        List<DanmuView.Item> statics = new ArrayList<DanmuView.Item>();

        int maxRow = Math.max(1, (int) (H * 35 / 100f / LINE_H));
        int maxRowBottom = Math.max(1, Math.min(3, (int) (H / LINE_H)));

        int cursor = 0;
        int emittedScroll = 0;
        int emittedStatic = 0;
        int dropped = 0;
        int overlapHits = 0;
        String firstCase = null;

        float playTime = 0f;
        float dt = 1f / 60f;
        int frames = (int) (60 / dt);

        for (int f = 0; f < frames; f++) {
            playTime += dt;

            while (cursor < pool.size()) {
                DanmuView.Item src = pool.get(cursor);
                float diff = playTime - src.time;
                if (diff > 1.5f) {
                    cursor++;
                    continue;
                }
                if (diff < 0) {
                    break;
                }
                if (diff < rnd.nextFloat() * 0.3f) {
                    break;
                }
                if (scroll.size() + statics.size() >= MAX_ACTIVE) {
                    break;
                }

                DanmuView.Item a = new DanmuView.Item();
                a.text = src.text;
                a.time = src.time;
                a.type = src.type;
                a.color = src.color;
                a.tw = src.tw;

                if (src.type == 4 || src.type == 5) {
                    a.ttl = 5.0f;
                    a.speed = 0;
                    int seq = emittedScroll + emittedStatic + dropped;
                    float rowY = src.type == 5
                            ? DanmuRows.topRow(statics, LINE_H, maxRow, seq)
                            : DanmuRows.bottomRow(statics, H, LINE_H, maxRowBottom, seq);
                    a.y = rowY;
                    a.x = W / 2f - a.tw / 2f;
                    statics.add(a);
                    cursor++;
                    emittedStatic++;
                } else {
                    a.speed = (W + a.tw) / (PASS_SEC / speedMul) * Math.max(1f, PLAYBACK);
                    float gap = (20f + rnd.nextFloat() * 40f) * DENSITY;
                    float rowY = DanmuRows.scrollRow(scroll, null,
                            W, LINE_H, maxRow, a.speed, gap);
                    if (rowY < 0) {
                        cursor++;
                        dropped++;
                        continue;
                    }
                    a.y = rowY;
                    a.x = W + 5;
                    scroll.add(a);
                    cursor++;
                    emittedScroll++;
                }
            }

            for (int i = scroll.size() - 1; i >= 0; i--) {
                DanmuView.Item a = scroll.get(i);
                a.x -= a.speed * dt;
                if (a.x + a.tw < -100) {
                    scroll.remove(i);
                }
            }
            for (int i = statics.size() - 1; i >= 0; i--) {
                DanmuView.Item a = statics.get(i);
                a.ttl -= dt;
                if (a.ttl <= 0) {
                    statics.remove(i);
                }
            }

            String hit = findOverlap(scroll, statics);
            if (hit != null) {
                overlapHits++;
                if (firstCase == null) {
                    firstCase = String.format("t=%.2fs %s", playTime, hit);
                }
            }
        }

        boolean ok = overlapHits == 0;
        if (!ok) {
            fails++;
        }
        System.out.printf("%s %s  滚动发射=%d 顶/底发射=%d 滚动丢弃=%d 滚动重叠帧=%d%n",
                ok ? "  ok  " : "  FAIL", name, emittedScroll, emittedStatic, dropped, overlapHits);
        if (!ok) {
            System.out.println("        首次重叠：" + firstCase);
        }
    }

    private static String findOverlap(List<DanmuView.Item> scroll, List<DanmuView.Item> statics) {
        for (int i = 0; i < scroll.size(); i++) {
            DanmuView.Item a = scroll.get(i);
            for (int j = i + 1; j < scroll.size(); j++) {
                DanmuView.Item b = scroll.get(j);
                if (Math.abs(a.y - b.y) >= LINE_H * 0.5f) {
                    continue;
                }
                boolean xOverlap = visibleOverlap(a, b);
                if (xOverlap) {
                    return String.format("「%s」type=%d tw=%.0f v=%.0f (y=%.0f,x=%.0f) 与 「%s」type=%d tw=%.0f v=%.0f (y=%.0f,x=%.0f)",
                            trim(a.text), a.type, a.tw, a.speed, a.y, a.x,
                            trim(b.text), b.type, b.tw, b.speed, b.y, b.x);
                }
            }
        }
        return null;
    }

    private static boolean visibleOverlap(DanmuView.Item a, DanmuView.Item b) {
        float aL = Math.max(0, a.x);
        float aR = Math.min(W, a.x + a.tw);
        float bL = Math.max(0, b.x);
        float bR = Math.min(W, b.x + b.tw);
        return Math.min(aR, bR) - Math.max(aL, bL) > 1f;
    }

    private static String trim(String s) {
        return s.length() > 8 ? s.substring(0, 8) + "…" : s;
    }

    private static List<DanmuView.Item> buildPool(Random rnd, int perSec, int minLen, int maxLen) {
        List<DanmuView.Item> list = new ArrayList<DanmuView.Item>();
        int total = perSec * 60;
        for (int i = 0; i < total; i++) {
            DanmuView.Item it = new DanmuView.Item();
            it.time = i / (float) perSec + rnd.nextFloat() * 0.02f;
            int len = minLen + rnd.nextInt(Math.max(1, maxLen - minLen + 1));
            it.text = repeat(len);
            it.tw = len * TEXT_H * 0.95f;
            int roll = rnd.nextInt(100);
            it.type = roll < 80 ? 1 : (roll < 88 ? 5 : 4);
            list.add(it);
        }
        return list;
    }

    private static String repeat(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            sb.append('弹');
        }
        return sb.toString();
    }
}

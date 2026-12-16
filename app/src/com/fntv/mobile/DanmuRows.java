package com.fntv.mobile;

import java.util.List;

final class DanmuRows {
    static final float PASS_SEC = 5.5f;

    private DanmuRows() {
    }

    private static boolean sameRow(float y1, float y2, float lineH) {
        return Math.abs(y1 - y2) < lineH * 0.5f;
    }

    static float scrollRow(List<DanmuView.Item> scroll, DanmuView.Item paused,
                           int screenW, float lineH, int maxRow,
                           float newSpeed, float gap) {
        for (int r = 0; r < maxRow; r++) {
            float rowY = lineH + r * lineH;

            if (paused != null && sameRow(paused.y, rowY, lineH)) {
                continue;
            }

            DanmuView.Item tail = null;
            for (int i = 0; i < scroll.size(); i++) {
                DanmuView.Item a = scroll.get(i);
                if (!sameRow(a.y, rowY, lineH)) {
                    continue;
                }
                if (tail == null || a.x > tail.x) {
                    tail = a;
                }
            }
            if (tail == null || tail.x + tail.tw <= 0) {
                return rowY;                 
            }

            if (tail.paused || tail.x + tail.tw + gap > screenW) {
                continue;
            }

            if (newSpeed <= tail.speed) {
                return rowY;
            }

            float catchSec = ((screenW + 5f) - (tail.x + tail.tw) - gap) / (newSpeed - tail.speed);

            float exitSec = (tail.x + tail.tw) / tail.speed;
            if (catchSec >= exitSec) {
                return rowY;
            }
        }
        return -1;
    }

    static float topRow(List<DanmuView.Item> statics, float lineH, int maxRow, int seq) {
        return leastCrowded(statics, 0, lineH, maxRow, seq, false);
    }

    static float bottomRow(List<DanmuView.Item> statics, int screenH, float lineH,
                           int maxRow, int seq) {
        return leastCrowded(statics, screenH, lineH, maxRow, seq, true);
    }

    private static float leastCrowded(List<DanmuView.Item> statics, int screenH,
                                      float lineH, int maxRow, int seq, boolean bottom) {
        int best = Integer.MAX_VALUE;
        for (int r = 0; r < maxRow; r++) {
            int c = countAt(statics, rowY(r, screenH, lineH, bottom), lineH);
            if (c < best) {
                best = c;
            }
        }
        int ties = 0;
        for (int r = 0; r < maxRow; r++) {
            if (countAt(statics, rowY(r, screenH, lineH, bottom), lineH) == best) {
                ties++;
            }
        }
        int target = ties <= 1 ? 0 : (seq & 0x7fffffff) % ties;
        int seen = 0;
        for (int r = 0; r < maxRow; r++) {
            float y = rowY(r, screenH, lineH, bottom);
            if (countAt(statics, y, lineH) != best) {
                continue;
            }
            if (seen == target) {
                return y;
            }
            seen++;
        }
        return rowY(0, screenH, lineH, bottom);
    }

    private static float rowY(int r, int screenH, float lineH, boolean bottom) {
        return bottom ? screenH - lineH * 0.2f - r * lineH : lineH + r * lineH;
    }

    private static int countAt(List<DanmuView.Item> statics, float rowY, float lineH) {
        int n = 0;
        for (int i = 0; i < statics.size(); i++) {
            if (sameRow(statics.get(i).y, rowY, lineH)) {
                n++;
            }
        }
        return n;
    }
}

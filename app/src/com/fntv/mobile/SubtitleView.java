package com.fntv.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class SubtitleView extends View {
    private static final int MAX_LINES = 4;

    private final Paint paint;
    private final Paint outline;
    private final float density;

    private List<Subtitle.Cue> cues = new ArrayList<Subtitle.Cue>();
    private long timeMs;
    private long offsetMs;

    private float fontSize = 18f;   
    private float bottomPad = 48f;  
    private boolean outlineOn = true;

    private String cachedKey = "";
    private final List<String> lines = new ArrayList<String>();

    private String liveText = "";
    private final List<String> liveBuf = new ArrayList<String>();

    public SubtitleView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(fontSize * density);

        outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        outline.setTypeface(Typeface.DEFAULT_BOLD);
        outline.setTextAlign(Paint.Align.CENTER);
        outline.setTextSize(fontSize * density);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(2.2f * density);
        outline.setStrokeJoin(Paint.Join.ROUND);
        outline.setColor(0xFF000000);
    }

    public void setCues(List<Subtitle.Cue> list) {
        cues = list == null ? new ArrayList<Subtitle.Cue>() : list;
        cachedKey = "";
        invalidate();
    }

    public void setLiveText(String text) {
        String t = text == null ? "" : text;
        if (t.equals(liveText)) {
            return;
        }
        liveText = t;
        invalidate();
    }

    public boolean hasLiveText() {
        return liveText.length() > 0;
    }

    public void clear() {
        setCues(null);
        liveText = "";
        invalidate();
    }

    public int cueCount() {
        return cues.size();
    }

    public void setOffsetMs(long v) {
        offsetMs = v;
        cachedKey = "";
    }

    public void setFontSize(float dp) {
        fontSize = Math.max(10f, dp);
        paint.setTextSize(fontSize * density);
        outline.setTextSize(fontSize * density);
        cachedKey = "";
        invalidate();
    }

    public void setBottomPad(float dp) {
        bottomPad = dp;
        invalidate();
    }

    public void setTimeMs(long ms) {
        timeMs = ms;
        String key = buildLines();
        if (!key.equals(cachedKey)) {
            cachedKey = key;
            invalidate();
        }
    }

    private String buildLines() {
        long t = timeMs - offsetMs;
        lines.clear();
        for (int i = 0; i < cues.size(); i++) {
            Subtitle.Cue c = cues.get(i);
            if (c.startMs > t) {
                break;   
            }
            if (t >= c.startMs && t <= c.endMs && c.text.length() > 0) {
                String[] parts = c.text.split("\n");
                for (String p : parts) {
                    String s = p.trim();
                    if (s.length() > 0 && lines.size() < MAX_LINES) {
                        lines.add(s);
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String s : lines) {
            sb.append(s).append('\u0001');
        }
        return sb.toString();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        List<String> show = liveText.length() > 0 ? splitLive() : lines;
        if (show.isEmpty()) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float lineH = fontSize * density * 1.25f;
        float baseline = h - bottomPad * density - (show.size() - 1) * lineH;
        float cx = w / 2f;

        paint.setTextSize(fontSize * density);
        outline.setTextSize(fontSize * density);

        for (int i = 0; i < show.size(); i++) {
            String text = show.get(i);

            float maxW = w - 32 * density;
            if (paint.measureText(text) > maxW) {
                text = ellipsize(text, maxW);
            }
            float y = baseline + i * lineH;
            if (outlineOn) {
                canvas.drawText(text, cx, y, outline);
            }
            paint.setColor(0xFFFFFFFF);
            canvas.drawText(text, cx, y, paint);
        }
    }

    private List<String> splitLive() {
        liveBuf.clear();
        String[] parts = liveText.split("\n");
        for (String p : parts) {
            String s = p.trim();
            if (s.length() > 0 && liveBuf.size() < MAX_LINES) {
                liveBuf.add(s);
            }
        }
        return liveBuf;
    }

    private String ellipsize(String text, float maxW) {
        int lo = 1;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (paint.measureText(text, 0, mid) <= maxW - paint.measureText("…")) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, Math.max(1, lo)) + "…";
    }
}

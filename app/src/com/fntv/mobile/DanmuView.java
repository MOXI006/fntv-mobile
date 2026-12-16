package com.fntv.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class DanmuView extends View {
    private static final int TYPE_SCROLL = 1;
    private static final int TYPE_BOTTOM = 4;
    private static final int TYPE_TOP = 5;

    private static final float MAX_STEP_SEC = 0.1f;
    private static final float NOMINAL_STEP_SEC = 0.016f;

    private static final float MIN_VSYNC_HZ = 48f;

    private static final int MIN_TIMER_INTERVAL_MS = 4;

    private static final float EXPIRE_AGE_SEC = 1.5f;

    private static final float JITTER_SEC = 0.3f;

    private static final float FIXED_LIFE_SEC = 5.0f;

    private static final float OFFSCREEN_MARGIN = -100f;

    public static class DanmuComment {
        public String text;
        public float time;      
        public int color = 0xFFFFFFFF;
        public int type = 1;    
    }

    static class Item {
        String text;
        float time;
        int color;
        int type;
        float x, y, speed, tw, ttl;
        boolean paused;
    }

    private static final Comparator<Item> TIME_ORDER = new Comparator<Item>() {
        @Override
        public int compare(Item a, Item b) {
            return Float.compare(a.time, b.time);
        }
    };

    private final Paint paint;
    private final float density;

    private final List<Item> source = new ArrayList<Item>();

    private final List<Item> scrolling = new ArrayList<Item>();

    private final List<Item> fixed = new ArrayList<Item>();

    private int nextIndex = 0;       
    private int drawnIndex = -1;     

    private int emitSeq;
    private boolean wasEmpty;
    private boolean running;
    private volatile float playTime;

    private boolean showScroll = true;
    private boolean showTop = true;
    private boolean showBottom = true;
    private int areaPct = 35;        
    private float speedMul = 1f;
    private float opacity = 0.85f;
    private float fontSize = 22f;    
    private boolean showOutline = true;
    private int maxActive = 40;
    private int densityPct = 100;
    private float rowSpacing = 1.8f;
    private int targetFps = 60;
    private boolean customFps;
    private float playbackSpeed = 1f;

    private float timeScale = 1f;

    private Item pausedItem;

    private final FrameClock clock = new FrameClock();

    public DanmuView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        updateTextSize();
    }

    private void updateTextSize() {
        paint.setTextSize(fontSize * density);
    }

    public void setShowScroll(boolean v) {
        showScroll = v;
    }

    public void setShowTop(boolean v) {
        showTop = v;
    }

    public void setShowBottom(boolean v) {
        showBottom = v;
    }

    public void setAreaPct(int v) {
        areaPct = Math.max(10, Math.min(100, v));
    }

    public void setSpeedMul(float v) {
        speedMul = Math.max(0.2f, v);
    }

    public void setOpacity(float v) {
        opacity = Math.max(0.1f, Math.min(1f, v));
    }

    public void setFontSize(float dp) {
        fontSize = Math.max(10f, dp);
        updateTextSize();
    }

    public void setShowOutline(boolean v) {
        showOutline = v;
    }

    public void setMaxActive(int v) {
        maxActive = Math.max(4, v);
    }

    public void setDensityPct(int v) {
        densityPct = Math.max(5, Math.min(100, v));
    }

    public void setRowSpacing(float v) {
        rowSpacing = Math.max(1f, v);
    }

    public void setTargetFps(int v) {
        targetFps = Math.max(1, Math.min(120, v));
    }

    public void setCustomFps(boolean v) {
        customFps = v;
    }

    public void setPlaybackSpeed(float s) {
        playbackSpeed = Math.max(0.25f, s);
    }

    public void setTimeScale(float s) {
        timeScale = Math.max(0.5f, Math.min(2f, s));
    }

    public int getMaxActive() {
        return maxActive;
    }

    public int loadedCount() {
        return source.size();
    }

    private final class FrameClock implements Choreographer.FrameCallback, DisplayManager.DisplayListener {
        private final Handler timer = new Handler(Looper.getMainLooper());

        private boolean timerDriven;

        private boolean observing;

        private long prevNanos;

        private final Runnable beat = new Runnable() {
            @Override
            public void run() {
                if (!running || !timerDriven) {
                    return;
                }
                pump();
                timer.postDelayed(this, intervalMs());
            }
        };

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running || timerDriven) {
                return;
            }
            pump();
            Choreographer.getInstance().postFrameCallback(this);
        }

        void begin() {
            enter(customFps || displayIsSlow());
        }

        void end() {
            cancelPending();
        }

        private void enter(boolean useTimer) {
            timerDriven = useTimer;
            cancelPending();
            prevNanos = System.nanoTime();
            if (useTimer) {
                timer.post(beat);
            } else {
                Choreographer.getInstance().postFrameCallback(this);
            }
        }

        private void cancelPending() {
            Choreographer.getInstance().removeFrameCallback(this);
            timer.removeCallbacks(beat);
        }

        private void pump() {
            long now = System.nanoTime();
            float dt = (now - prevNanos) / 1000000000f;
            prevNanos = now;
            if (!(dt > 0f) || dt > MAX_STEP_SEC) {
                dt = NOMINAL_STEP_SEC;
            }
            frame(dt);
        }

        private int intervalMs() {
            return Math.max(MIN_TIMER_INTERVAL_MS, 1000 / targetFps);
        }

        private boolean displayIsSlow() {
            Display d = getDisplay();
            if (d == null) {
                return false;
            }
            try {
                return d.getRefreshRate() < MIN_VSYNC_HZ;
            } catch (Exception e) {
                return false;
            }
        }

        void watchDisplay() {
            if (observing) {
                return;
            }
            DisplayManager dm = (DisplayManager) getContext().getSystemService(Context.DISPLAY_SERVICE);
            if (dm == null) {
                return;
            }
            dm.registerDisplayListener(this, timer);
            observing = true;
        }

        void ignoreDisplay() {
            if (!observing) {
                return;
            }
            DisplayManager dm = (DisplayManager) getContext().getSystemService(Context.DISPLAY_SERVICE);
            if (dm != null) {
                dm.unregisterDisplayListener(this);
            }
            observing = false;
        }

        @Override
        public void onDisplayAdded(int displayId) {
        }

        @Override
        public void onDisplayRemoved(int displayId) {
        }

        @Override
        public void onDisplayChanged(int displayId) {
            if (!running || customFps) {
                return;
            }
            boolean useTimer = displayIsSlow();
            if (useTimer != timerDriven) {
                enter(useTimer);
            }
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        clock.watchDisplay();

        if (running) {
            clock.begin();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        clock.ignoreDisplay();
        clock.end();
        super.onDetachedFromWindow();
    }

    public void load(List<DanmuComment> list, int offsetSec) {
        source.clear();
        scrolling.clear();
        fixed.clear();
        pausedItem = null;
        if (list != null) {
            for (DanmuComment c : list) {
                if (c.text == null || c.text.trim().length() == 0) {
                    continue;
                }
                Item it = new Item();
                it.text = c.text;
                it.time = c.time + offsetSec;
                it.color = c.color != 0 ? c.color : 0xFFFFFFFF;
                it.type = c.type;
                source.add(it);
            }
        }
        Collections.sort(source, TIME_ORDER);
        nextIndex = 0;
        invalidate();
    }

    public void clear() {
        source.clear();
        scrolling.clear();
        fixed.clear();
        pausedItem = null;
        nextIndex = 0;
        invalidate();
    }

    public void setPlayTime(long ms) {
        playTime = ms / 1000f * timeScale;
    }

    public void seekToTime(long ms) {
        playTime = ms / 1000f * timeScale;
        scrolling.clear();
        fixed.clear();
        pausedItem = null;

        int lo = 0;
        int hi = source.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (source.get(mid).time <= playTime) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        nextIndex = lo;
        invalidate();
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        clock.begin();
    }

    public void pause() {
        running = false;
        clock.end();
    }

    public void stop() {
        pause();
    }

    private void frame(float dt) {
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        final float lineH = fontSize * density * rowSpacing;
        final int scrollRows = Math.max(1, (int) (h * areaPct / 100f / lineH));
        final int fixedRows = Math.max(1, Math.min(3, (int) (h / lineH)));

        spawnDue(w, h, lineH, scrollRows, fixedRows);
        advance(dt);

        final boolean idle = scrolling.isEmpty() && fixed.isEmpty();
        final boolean cursorMoved = nextIndex != drawnIndex;
        if (!idle || cursorMoved || !wasEmpty) {
            wasEmpty = idle;
            drawnIndex = nextIndex;
            invalidate();
        }
    }

    private void spawnDue(int w, int h, float lineH, int scrollRows, int fixedRows) {
        while (nextIndex < source.size()) {
            Item src = source.get(nextIndex);
            float age = playTime - src.time;

            if (age > EXPIRE_AGE_SEC) {
                nextIndex++;
                continue;
            }

            if (age < 0f || age < Math.random() * JITTER_SEC) {
                break;
            }

            if (Math.random() * 100 >= densityPct) {
                nextIndex++;
                continue;
            }

            if (onScreenCount() >= maxActive) {
                break;
            }
            if (!shownByType(src.type)) {
                nextIndex++;
                continue;
            }

            if (src.type == TYPE_BOTTOM || src.type == TYPE_TOP) {
                placeFixed(src, w, h, lineH, scrollRows, fixedRows);
            } else if (!placeScrolling(src, w, lineH, scrollRows)) {
                nextIndex++;
                continue;
            }
            nextIndex++;
        }
    }

    private int onScreenCount() {
        return scrolling.size() + fixed.size();
    }

    private boolean shownByType(int type) {
        if (type == TYPE_SCROLL) {
            return showScroll;
        }
        if (type == TYPE_TOP) {
            return showTop;
        }
        if (type == TYPE_BOTTOM) {
            return showBottom;
        }
        return true;
    }

    private void placeFixed(Item src, int w, int h, float lineH, int scrollRows, int fixedRows) {
        Item it = copyForDisplay(src);
        it.ttl = FIXED_LIFE_SEC;
        it.speed = 0f;
        float rowY = src.type == TYPE_TOP
                ? DanmuRows.topRow(fixed, lineH, scrollRows, emitSeq++)
                : DanmuRows.bottomRow(fixed, h, lineH, fixedRows, emitSeq++);
        it.y = rowY;
        it.x = w * 0.5f - it.tw * 0.5f;
        fixed.add(it);
    }

    private boolean placeScrolling(Item src, int w, float lineH, int scrollRows) {
        Item it = copyForDisplay(src);
        it.speed = (w + it.tw) / (DanmuRows.PASS_SEC / speedMul) * Math.max(1f, playbackSpeed);

        float gap = (20f + (float) Math.random() * 40f) * density;
        float rowY = DanmuRows.scrollRow(scrolling, pausedItem, w, lineH, scrollRows, it.speed, gap);
        if (rowY < 0f) {
            return false;
        }
        it.y = rowY;
        it.x = w + 5f;
        scrolling.add(it);
        return true;
    }

    private Item copyForDisplay(Item src) {
        Item it = new Item();
        it.text = src.text;
        it.color = src.color;
        it.type = src.type;
        it.time = src.time;
        it.tw = paint.measureText(src.text);
        return it;
    }

    private void advance(float dt) {
        for (int i = scrolling.size() - 1; i >= 0; i--) {
            Item it = scrolling.get(i);
            if (!it.paused) {
                it.x -= it.speed * dt;
            }
            if (it.x + it.tw < OFFSCREEN_MARGIN) {
                scrolling.remove(i);
            }
        }
        for (int i = fixed.size() - 1; i >= 0; i--) {
            Item it = fixed.get(i);
            if (it == pausedItem) {
                continue;
            }
            it.ttl -= dt;
            if (it.ttl <= 0f) {
                fixed.remove(i);
            }
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        paint.setTextSize(fontSize * density);

        for (int i = 0; i < scrolling.size(); i++) {
            drawOne(c, scrolling.get(i));
        }
        for (int i = 0; i < fixed.size(); i++) {
            drawOne(c, fixed.get(i));
        }

        if (pausedItem != null) {
            drawPausedTip(c, pausedItem);
        }
    }

    private void drawOne(Canvas c, Item it) {
        int alpha = (int) (255 * opacity * (it.paused ? 0.6f : 1f));
        if (showOutline) {
            applyStrokeStyle(alpha);
            c.drawText(it.text, it.x, it.y, paint);
        }
        applyFillStyle(alpha, it.color);
        c.drawText(it.text, it.x, it.y, paint);
    }

    private void applyStrokeStyle(int alpha) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.9f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(Color.argb(alpha, 0, 0, 0));
    }

    private void applyFillStyle(int alpha, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)));
    }

    private void drawPausedTip(Canvas c, Item a) {
        int sec = (int) a.time;
        String time = (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
        String mode = a.type == 5 ? "顶部" : (a.type == 4 ? "底部" : "滚动");
        String info = "已暂停 · " + time + " · " + mode + "（点空白处继续）";

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(13 * density);
        float tw = p.measureText(info);
        float textH = 13 * density;
        float bgW = tw + 24 * density;
        float bgH = textH + 16 * density;
        float bgX = a.x;
        float bgY = a.y - textH - 24 * density;
        if (bgX + bgW > getWidth()) {
            bgX = getWidth() - bgW;
        }
        if (bgX < 0) {
            bgX = 0;
        }
        if (bgY < 0) {
            bgY = a.y + 8 * density;
        }

        Paint bg = new Paint();
        bg.setColor(0xDD000000);
        c.drawRoundRect(bgX, bgY, bgX + bgW, bgY + bgH, 8 * density, 8 * density, bg);
        p.setColor(0xFFDDDDDD);
        c.drawText(info, bgX + 12 * density, bgY + 13 * density + 6 * density, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            if (pausedItem != null) {
                pausedItem.paused = false;
                pausedItem = null;
                invalidate();
                return true;
            }
            float tx = e.getX();
            float ty = e.getY();
            float textH = fontSize * density;
            Item hit = hitTest(scrolling, tx, ty, textH);
            if (hit == null) {
                hit = hitTest(fixed, tx, ty, textH);
            }
            if (hit != null) {
                hit.paused = true;
                pausedItem = hit;
                invalidate();
                return true;
            }
        }

        return false;
    }

    private Item hitTest(List<Item> list, float tx, float ty, float textH) {
        for (int i = 0; i < list.size(); i++) {
            Item a = list.get(i);
            if (tx >= a.x && tx <= a.x + a.tw && ty >= a.y - textH && ty <= a.y) {
                return a;
            }
        }
        return null;
    }

    public boolean hasPausedItem() {
        return pausedItem != null;
    }
}

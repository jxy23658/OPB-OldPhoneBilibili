package com.opb.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Lightweight scrolling danmaku layer. Runs at ~30 fps and avoids per-frame allocations. */
public class DanmakuView extends View {
    public interface PositionProvider {
        long getPositionMs();
    }

    private static final int MODE_SCROLL = 0;
    private static final int MODE_BOTTOM = 1;
    private static final int MODE_TOP = 2;

    private final Paint paint = new Paint();
    private final Handler handler = new Handler();
    private final ArrayList<DanmakuItem> comments = new ArrayList<DanmakuItem>();
    private final ArrayList<Active> active = new ArrayList<Active>();
    private final ArrayList<Active> tmpRemove = new ArrayList<Active>();

    private PositionProvider provider;
    private boolean running;
    private boolean enabled = true;
    private boolean scheduled;
    private long lastPos;
    private int nextIndex;
    private long lastSpawnedTime = -1L;
    private long pendingReset = -1;

    private int baseTextSize;
    private int alphaValue = 210;
    private int durationMs = 8000;
    private int laneHeight;
    private int lanes;
    private int topLanes = 3;
    private int bottomLanes = 3;
    private long[] scrollReady;
    private long[] topReady;
    private long[] bottomReady;
    private int topPad;
    private boolean lowPerformance;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            scheduled = false;
            if (!running || !enabled || getWidth() <= 0) {
                return;
            }
            long pos = provider == null ? 0 : provider.getPositionMs();
            if (pos < lastPos - 1200L) {
                resetTo(pos);
            }
            spawn(pos);
            updateActive(pos);
            invalidate();
            lastPos = pos;
            schedule();
        }
    };

    public DanmakuView(Context context) {
        super(context);
        init();
    }

    public DanmakuView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DanmakuView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init();
    }

    private void init() {
        baseTextSize = (int) (16 * getResources().getDisplayMetrics().scaledDensity);
        topPad = (int) (8 * getResources().getDisplayMetrics().density);
        paint.setAntiAlias(true);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setShadowLayer(Math.max(1, (int) (1.2f * getResources().getDisplayMetrics().density)),
                0, 1, 0xB3000000);
        setWillNotDraw(false);
    }

    public void setLowPerformance(boolean on) {
        lowPerformance = on;
        if (on) {
            paint.clearShadowLayer();
        } else {
            paint.setShadowLayer(Math.max(1, (int) (1.2f * getResources().getDisplayMetrics().density)),
                    0, 1, 0xB3000000);
        }
        rebuildLanes();
        if (running) {
            resetTo(provider == null ? 0 : provider.getPositionMs());
        }
    }

    public void setPositionProvider(PositionProvider p) {
        provider = p;
    }

    public void setConfig(int textSizeSp, int alpha, int speed) {
        baseTextSize = (int) (textSizeSp * getResources().getDisplayMetrics().scaledDensity);
        alphaValue = Math.max(30, Math.min(255, alpha));
        if (speed <= 0) {
            durationMs = 10000;
        } else if (speed >= 2) {
            durationMs = 6200;
        } else {
            durationMs = 8000;
        }
        rebuildLanes();
        if (running) {
            resetTo(provider == null ? 0 : provider.getPositionMs());
        }
    }

    public void setDanmakuOn(boolean on) {
        enabled = on;
        if (!on) {
            active.clear();
            invalidate();
        } else {
            resetTo(provider == null ? 0 : provider.getPositionMs());
            if (running) {
                schedule();
            }
        }
    }

    public void setComments(List<DanmakuItem> list) {
        comments.clear();
        if (list != null) {
            comments.addAll(list);
            Collections.sort(comments);
        }
        resetTo(provider == null ? 0 : provider.getPositionMs());
    }

    public void addComments(List<DanmakuItem> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        comments.addAll(list);
        Collections.sort(comments);
        if (getWidth() > 0) {
            nextIndex = upperBound(lastSpawnedTime);
        }
    }

    public void resetTo(long pos) {
        if (getWidth() <= 0) {
            pendingReset = pos;
            return;
        }
        active.clear();
        lastPos = pos;
        lastSpawnedTime = pos - 1;
        nextIndex = lowerBound(pos - 1200L);
        if (scrollReady != null) {
            for (int i = 0; i < scrollReady.length; i++) {
                scrollReady[i] = 0;
            }
            for (int i = 0; i < topReady.length; i++) {
                topReady[i] = 0;
                bottomReady[i] = 0;
            }
        }
        invalidate();
    }

    public void start() {
        running = true;
        schedule();
    }

    public void pause() {
        running = false;
        handler.removeCallbacks(ticker);
        scheduled = false;
    }

    public void stop() {
        pause();
        active.clear();
    }

    private void schedule() {
        if (scheduled) {
            return;
        }
        scheduled = true;
        handler.postDelayed(ticker, lowPerformance ? 50L : 33L);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildLanes();
        if (pendingReset >= 0) {
            long p = pendingReset;
            pendingReset = -1;
            resetTo(p);
        } else {
            resetTo(provider == null ? 0 : provider.getPositionMs());
        }
        if (running) {
            schedule();
        }
    }

    private void rebuildLanes() {
        laneHeight = Math.max(1, baseTextSize + (int) (7 * getResources().getDisplayMetrics().density));
        float fraction = lowPerformance ? 0.62f : 0.72f;
        lanes = Math.max(1, (int) ((getHeight() * fraction) / laneHeight));
        scrollReady = new long[lanes];
        topReady = new long[topLanes];
        bottomReady = new long[bottomLanes];
        active.clear();
    }

    private void spawn(long pos) {
        int guard = 0;
        while (nextIndex < comments.size() && guard++ < 300) {
            DanmakuItem item = comments.get(nextIndex);
            if (item.timeMs > pos) {
                break;
            }
            nextIndex++;
            lastSpawnedTime = item.timeMs;
            if (pos - item.timeMs > 1500L) {
                continue;
            }
            addActive(item, pos);
        }
    }

    private void addActive(DanmakuItem item, long pos) {
        if (active.size() > (lowPerformance ? 55 : 110)) {
            return;
        }
        paint.setTextSize(baseTextSize);
        float width = paint.measureText(item.text);
        if (width <= 0) {
            return;
        }
        Active a = new Active();
        a.item = item;
        a.width = width;
        if (item.mode == 4) {
            a.type = MODE_BOTTOM;
            int lane = pickFixed(bottomReady, pos);
            if (lane < 0) {
                return;
            }
            a.lane = lane;
            a.endMs = pos + 4200L;
            bottomReady[lane] = a.endMs + 150L;
        } else if (item.mode == 5) {
            a.type = MODE_TOP;
            int lane = pickFixed(topReady, pos);
            if (lane < 0) {
                return;
            }
            a.lane = lane;
            a.endMs = pos + 4200L;
            topReady[lane] = a.endMs + 150L;
        } else {
            a.type = MODE_SCROLL;
            a.speed = (getWidth() + width) / durationMs;
            int lane = pickScroll(pos);
            if (lane < 0) {
                return;
            }
            a.lane = lane;
            a.spawnMs = pos;
            scrollReady[lane] = pos + (long) ((width + 24f) / a.speed);
        }
        active.add(a);
    }

    private int pickScroll(long pos) {
        int best = -1;
        long bestReady = Long.MAX_VALUE;
        for (int i = 0; i < scrollReady.length; i++) {
            if (scrollReady[i] <= pos) {
                return i;
            }
            if (scrollReady[i] < bestReady) {
                bestReady = scrollReady[i];
                best = i;
            }
        }
        if (bestReady - pos > 1200L) {
            return -1;
        }
        return best;
    }

    private int pickFixed(long[] ready, long pos) {
        for (int i = 0; i < ready.length; i++) {
            if (ready[i] <= pos) {
                return i;
            }
        }
        return -1;
    }

    private void updateActive(long pos) {
        tmpRemove.clear();
        for (int i = 0; i < active.size(); i++) {
            Active a = active.get(i);
            if (a.type == MODE_SCROLL) {
                float x = getWidth() - a.speed * (pos - a.spawnMs);
                if (x + a.width < -10f) {
                    tmpRemove.add(a);
                }
            } else if (pos > a.endMs) {
                tmpRemove.add(a);
            }
        }
        if (!tmpRemove.isEmpty()) {
            active.removeAll(tmpRemove);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!enabled || active.isEmpty()) {
            return;
        }
        long pos = provider == null ? lastPos : provider.getPositionMs();
        for (int i = 0; i < active.size(); i++) {
            Active a = active.get(i);
            DanmakuItem item = a.item;
            paint.setTextSize(baseTextSize);
            paint.setColor(0xFF000000 | (item.color & 0xFFFFFF));
            paint.setAlpha(alphaValue);
            if (a.type == MODE_SCROLL) {
                float x = getWidth() - a.speed * (pos - a.spawnMs);
                float y = topPad + a.lane * laneHeight + baseTextSize;
                canvas.drawText(item.text, x, y, paint);
            } else if (a.type == MODE_TOP) {
                float x = (getWidth() - a.width) / 2f;
                float y = topPad + a.lane * laneHeight + baseTextSize;
                canvas.drawText(item.text, x, y, paint);
            } else {
                float x = (getWidth() - a.width) / 2f;
                float y = getHeight() - topPad - (a.lane * laneHeight) - baseTextSize * 0.25f;
                canvas.drawText(item.text, x, y, paint);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private int lowerBound(long time) {
        int lo = 0;
        int hi = comments.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (comments.get(mid).timeMs < time) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private int upperBound(long time) {
        int lo = 0;
        int hi = comments.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (comments.get(mid).timeMs <= time) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static final class Active {
        DanmakuItem item;
        int type;
        int lane;
        float width;
        float speed;
        long spawnMs;
        long endMs;
    }
}
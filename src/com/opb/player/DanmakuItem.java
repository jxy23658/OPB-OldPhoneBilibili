package com.opb.player;

/** One danmaku comment. */
public class DanmakuItem implements Comparable<DanmakuItem> {
    public long timeMs;
    public int mode;
    public int color;
    public String text;
    public int fontSize;

    @Override
    public int compareTo(DanmakuItem another) {
        if (timeMs < another.timeMs) {
            return -1;
        }
        if (timeMs > another.timeMs) {
            return 1;
        }
        return 0;
    }
}
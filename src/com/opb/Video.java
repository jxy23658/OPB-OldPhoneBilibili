package com.opb;

import java.util.ArrayList;
import java.util.List;

/** A video item shown in the feed. */
public class Video {
    public String bvid = "";
    public long aid;
    public String title = "";
    public String pic = "";
    public String author = "";
    public String desc = "";
    public int duration;
    public long playCount;
    public long danmakuCount;
    public long cid;
    public long progressMs;
    public long viewAt;
    public List<Page> pages = new ArrayList<Page>();

    public static class Page {
        public long cid;
        public int page;
        public String part = "";
        public int duration;
    }
}
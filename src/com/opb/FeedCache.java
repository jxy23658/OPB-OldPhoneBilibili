package com.opb;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Tiny last-feed cache so the home list paints immediately on launch. */
public final class FeedCache {
    private FeedCache() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("feed_cache", Context.MODE_PRIVATE);
    }

    public static void save(Context c, String key, List<Video> videos) {
        try {
            JSONArray arr = new JSONArray();
            int n = Math.min(videos.size(), 30);
            for (int i = 0; i < n; i++) {
                Video v = videos.get(i);
                JSONObject o = new JSONObject();
                o.put("bvid", v.bvid);
                o.put("aid", v.aid);
                o.put("cid", v.cid);
                o.put("title", v.title);
                o.put("pic", v.pic);
                o.put("author", v.author);
                o.put("duration", v.duration);
                o.put("play", v.playCount);
                o.put("danmaku", v.danmakuCount);
                arr.put(o);
            }
            sp(c).edit().putString(key, arr.toString()).commit();
        } catch (Exception ignored) {
        }
    }

    public static List<Video> load(Context c, String key) {
        ArrayList<Video> out = new ArrayList<Video>();
        try {
            String raw = sp(c).getString(key, "");
            if (raw.length() == 0) {
                return out;
            }
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Video v = new Video();
                v.bvid = o.optString("bvid", "");
                v.aid = o.optLong("aid", 0);
                v.cid = o.optLong("cid", 0);
                v.title = o.optString("title", "");
                v.pic = o.optString("pic", "");
                v.author = o.optString("author", "");
                v.duration = o.optInt("duration", 0);
                v.playCount = o.optLong("play", 0);
                v.danmakuCount = o.optLong("danmaku", 0);
                if (v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}

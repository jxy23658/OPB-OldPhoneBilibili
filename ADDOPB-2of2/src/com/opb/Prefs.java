package com.opb;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Small, dependency-free preference store. */
public final class Prefs {
    private static SharedPreferences sp;

    public static final int QN_360 = 16;
    public static final int QN_720 = 64;
    public static final String DEFAULT_COOKIE = "";

    private Prefs() {
    }

    public static void init(Context context) {
        if (sp == null) {
            sp = context.getApplicationContext().getSharedPreferences("opb", Context.MODE_PRIVATE);
        }
    }

    private static SharedPreferences p() {
        return sp;
    }

    public static int getQuality() {
        return p().getInt("quality", QN_360);
    }

    public static void setQuality(int qn) {
        p().edit().putInt("quality", qn).commit();
    }

    public static boolean isDanmakuOn() {
        return p().getBoolean("danmaku", true);
    }

    public static void setDanmakuOn(boolean on) {
        p().edit().putBoolean("danmaku", on).commit();
    }

    public static int getDanmakuSize() {
        return p().getInt("dm_size", 16);
    }

    public static void setDanmakuSize(int size) {
        p().edit().putInt("dm_size", size).commit();
    }

    public static int getDanmakuAlpha() {
        return p().getInt("dm_alpha", 210);
    }

    public static void setDanmakuAlpha(int alpha) {
        p().edit().putInt("dm_alpha", alpha).commit();
    }

    /** 0 = slow, 1 = normal, 2 = fast. */
    public static int getDanmakuSpeed() {
        return p().getInt("dm_speed", 1);
    }

    public static void setDanmakuSpeed(int speed) {
        p().edit().putInt("dm_speed", speed).commit();
    }

    public static float getPlaybackSpeed() {
        return p().getFloat("play_speed", 1.0f);
    }

    public static void setPlaybackSpeed(float speed) {
        p().edit().putFloat("play_speed", speed).commit();
    }

    public static boolean showLoginNotice() {
        return p().getBoolean("login_notice", true);
    }

    public static void setShowLoginNotice(boolean on) {
        p().edit().putBoolean("login_notice", on).commit();
    }

    public static boolean commentsEnabled() {
        return p().getBoolean("comments", true);
    }

    public static void setCommentsEnabled(boolean on) {
        p().edit().putBoolean("comments", on).commit();
    }

    public static boolean regionsEnabled() {
        return p().getBoolean("regions", true);
    }

    public static void setRegionsEnabled(boolean on) {
        p().edit().putBoolean("regions", on).commit();
    }

    public static boolean cloudHistory() {
        return p().getBoolean("cloud_history", true);
    }

    public static void setCloudHistory(boolean on) {
        p().edit().putBoolean("cloud_history", on).commit();
    }

    public static boolean gesturesEnabled() {
        return p().getBoolean("gestures", true);
    }

    public static void setGesturesEnabled(boolean on) {
        p().edit().putBoolean("gestures", on).commit();
    }

    public static boolean longPressSpeed() {
        return p().getBoolean("long_press_speed", true);
    }

    public static void setLongPressSpeed(boolean on) {
        p().edit().putBoolean("long_press_speed", on).commit();
    }

    public static boolean lowPerformance() {
        return p().getBoolean("low_performance", false);
    }

    public static void setLowPerformance(boolean on) {
        p().edit().putBoolean("low_performance", on).commit();
    }

    public static String getBuvid3() {
        return p().getString("buvid3", "");
    }

    public static String getBuvid4() {
        return p().getString("buvid4", "");
    }

    public static long getBNut() {
        return p().getLong("b_nut", 0L);
    }

    public static void setBNut(long value) {
        p().edit().putLong("b_nut", value).commit();
    }

    public static void setBuvid(String b3, String b4) {
        p().edit().putString("buvid3", b3).putString("buvid4", b4).commit();
    }

    public static String getUserCookie() {
        return p().getString("cookie", "");
    }

    public static void setUserCookie(String cookie) {
        p().edit().putString("cookie", cookie == null ? "" : cookie.trim()).commit();
    }

    public static String getCookieHeader() {
        StringBuilder sb = new StringBuilder();
        String b3 = getBuvid3();
        String b4 = getBuvid4();
        if (!TextUtils.isEmpty(b3)) {
            sb.append("buvid3=").append(b3).append(';');
        }
        if (!TextUtils.isEmpty(b4)) {
            sb.append(" buvid4=").append(b4).append(';');
        }
        if (getBNut() > 0) {
            sb.append(" b_nut=").append(getBNut()).append(';');
        }
        String user = getUserCookie();
        if (!TextUtils.isEmpty(user)) {
            sb.append(' ').append(user);
            if (!user.trim().endsWith(";")) {
                sb.append(';');
            }
        }
        return sb.toString().trim();
    }

    public static String getLoginName() {
        return p().getString("login_name", "");
    }

    public static long getLoginMid() {
        return p().getLong("login_mid", 0L);
    }

    public static String getLoginFace() {
        return p().getString("login_face", "");
    }

    public static void setLoginInfo(String name, long mid, String face) {
        setLoginInfo(name, mid, face, 0, 0, 0, "");
    }

    public static void setLoginInfo(String name, long mid, String face, int level,
                                    long coins, long money, String vip) {
        p().edit().putString("login_name", name == null ? "" : name)
                .putLong("login_mid", mid)
                .putString("login_face", face == null ? "" : face)
                .putInt("login_level", level)
                .putLong("login_coins", coins)
                .putLong("login_money", money)
                .putString("login_vip", vip == null ? "" : vip)
                .commit();
    }

    public static int getLoginLevel() {
        return p().getInt("login_level", 0);
    }

    public static long getLoginCoins() {
        return p().getLong("login_coins", 0);
    }

    public static long getLoginMoney() {
        return p().getLong("login_money", 0);
    }

    public static String getLoginVip() {
        return p().getString("login_vip", "");
    }

    public static long getFollowing() {
        return p().getLong("login_following", 0);
    }

    public static long getFans() {
        return p().getLong("login_fans", 0);
    }

    public static long getVideoCount() {
        return p().getLong("login_videos", 0);
    }

    public static String getLoginSign() {
        return p().getString("login_sign", "");
    }

    public static void setLoginSign(String sign) {
        p().edit().putString("login_sign", sign == null ? "" : sign).commit();
    }

    public static void setUserStats(long following, long fans, long videos) {
        p().edit().putLong("login_following", following)
                .putLong("login_fans", fans)
                .putLong("login_videos", videos).commit();
    }

    public static void clearLogin() {
        p().edit().remove("cookie").remove("login_name").remove("login_mid")
                .remove("login_face").remove("login_level").remove("login_coins")
                .remove("login_money").remove("login_vip").remove("login_following")
                .remove("login_fans").remove("login_videos").remove("login_sign").commit();
    }

    public static String getSkinId() {
        return p().getString("skin_id", "");
    }

    public static void setSkinId(String skinId) {
        p().edit().putString("skin_id", skinId == null ? "" : skinId).commit();
    }

    public static String getLastRunVersion() {
        return p().getString("last_run_version", "");
    }

    public static void setLastRunVersion(String version) {
        p().edit().putString("last_run_version", version == null ? "" : version).commit();
    }

    public static String getDaySkin() {
        return p().getString("day_skin", "skeuo_light");
    }

    public static void setDaySkin(String skinId) {
        p().edit().putString("day_skin", skinId == null ? "skeuo_light" : skinId).commit();
    }

    public static boolean getDayCustom() {
        return p().getBoolean("day_custom", false);
    }

    public static void setDayCustom(boolean custom) {
        p().edit().putBoolean("day_custom", custom).commit();
    }

    public static boolean tapPause() {
        return p().getBoolean("tap_pause", true);
    }

    public static void setTapPause(boolean enabled) {
        p().edit().putBoolean("tap_pause", enabled).commit();
    }

    public static boolean isFlatSkin() {
        String id = getSkinId();
        return id.startsWith("flat_") || id.equals("bili_pink");
    }

    public static boolean autoUpdate() {
        return p().getBoolean("auto_update", true);
    }

    public static void setAutoUpdate(boolean enabled) {
        p().edit().putBoolean("auto_update", enabled).commit();
    }

    public static int getOrientation() {
        return p().getInt("orientation", 0);
    }

    public static void setOrientation(int orientation) {
        p().edit().putInt("orientation", orientation).commit();
    }

    public static boolean isCustomTheme() {
        return p().getBoolean("custom_theme", false);
    }

    public static void setCustomTheme(boolean custom) {
        p().edit().putBoolean("custom_theme", custom).commit();
    }

    public static boolean isPullRefresh() {
        return p().getBoolean("pull_refresh", false);
    }

    public static void setPullRefresh(boolean pull) {
        p().edit().putBoolean("pull_refresh", pull).commit();
    }

    public static boolean isGridMode() {
        return p().getBoolean("grid_mode", true);
    }

    public static void setGridMode(boolean grid) {
        p().edit().putBoolean("grid_mode", grid).commit();
    }

    public static boolean isDarkTheme() {
        return p().getBoolean("dark_theme", false);
    }

    public static void setDarkTheme(boolean dark) {
        p().edit().putBoolean("dark_theme", dark).commit();
    }

    public static boolean isLoggedIn() {
        return !TextUtils.isEmpty(getLoginName()) && !TextUtils.isEmpty(getUserCookie());
    }

    public static String getWbiImgKey() {
        return p().getString("wbi_img", "");
    }

    public static String getWbiSubKey() {
        return p().getString("wbi_sub", "");
    }

    public static long getWbiTime() {
        return p().getLong("wbi_time", 0L);
    }

    public static void setWbi(String img, String sub) {
        p().edit().putString("wbi_img", img).putString("wbi_sub", sub)
                .putLong("wbi_time", System.currentTimeMillis()).commit();
    }

    public static List<Video> getHistory() {
        ArrayList<Video> out = new ArrayList<Video>();
        String raw = p().getString("history", "");
        if (TextUtils.isEmpty(raw)) {
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Video v = new Video();
                v.bvid = o.optString("bvid");
                v.title = o.optString("title");
                v.pic = o.optString("pic");
                v.author = o.optString("author");
                v.duration = o.optInt("duration");
                out.add(v);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void addHistory(Video v) {
        if (v == null || TextUtils.isEmpty(v.bvid)) {
            return;
        }
        List<Video> list = getHistory();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (v.bvid.equals(list.get(i).bvid)) {
                list.remove(i);
            }
        }
        list.add(0, v);
        while (list.size() > 50) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        try {
            for (Video x : list) {
                JSONObject o = new JSONObject();
                o.put("bvid", x.bvid);
                o.put("title", x.title);
                o.put("pic", x.pic);
                o.put("author", x.author);
                o.put("duration", x.duration);
                arr.put(o);
            }
        } catch (Exception ignored) {
        }
        p().edit().putString("history", arr.toString()).commit();
    }

    public static void clearHistory() {
        p().edit().remove("history").commit();
    }
}
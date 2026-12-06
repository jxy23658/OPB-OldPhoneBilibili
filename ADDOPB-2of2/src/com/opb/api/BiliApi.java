package com.opb.api;

import android.net.Uri;
import android.text.Html;
import android.text.TextUtils;
import android.util.Log;

import com.opb.Comment;
import com.opb.Prefs;
import com.opb.User;
import com.opb.Video;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Thin wrapper around the public Bilibili endpoints used by the app. */
public final class BiliApi {
    private static final String TAG = "BiliApi";
    public static final String API = "https://api.bilibili.com";
    public static final String PASSPORT = "https://passport.bilibili.com";
    private static final String REFERER = "https://www.bilibili.com/";

    private BiliApi() {
    }

    public static final class PlayInfo {
        public String url = "";
        public String[] backups = new String[0];
        public int quality;
        public long size;
        public long lengthMs;
        public int[] qualities = new int[0];
        public String[] qualityDesc = new String[0];
    }

    public static final class NavInfo {
        public boolean login;
        public String name = "";
        public long mid;
        public String face = "";
        public int level;
        public long coins;
        public long money;
        public String vip = "";
    }

    public static final class UserCard {
        public long mid;
        public String name = "";
        public String face = "";
        public String sign = "";
        public String verify = "";
        public int level;
        public long fans;
        public long following;
        public long videos;
        public long likes;
    }

    public static final class FavFolder {
        public long id;
        public String title = "";
        public int count;
    }

    public static final class QrInfo {
        public String url = "";
        public String key = "";
    }

    public static final class QrPoll {
        public int code = -1;
        public String message = "";
        public String cookie = "";
    }

    /** Fetches buvid/b_nut cookies once; many Bilibili endpoints reject requests without them. */
    public static void ensureBuvid() {
        if (Prefs.getBuvid3().length() > 10) {
            if (Prefs.getBNut() <= 0) {
                Prefs.setBNut(Http.nowSeconds());
            }
            return;
        }
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                String url = API + "/x/frontend/finger/spi";
                if (attempt > 0) {
                    url = url + "?t=" + Http.nowSeconds();
                }
                Http.Result r = Http.get(url, REFERER);
                JSONObject data = new JSONObject(r.text()).optJSONObject("data");
                if (data != null) {
                    String b3 = data.optString("b_3", "");
                    String b4 = data.optString("b_4", "");
                    if (b3.length() > 0) {
                        Prefs.setBuvid(b3, b4);
                        Prefs.setBNut(Http.nowSeconds());
                        return;
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "ensureBuvid failed", e);
            }
        }
        // Last resort: the homepage also issues buvid cookies via Set-Cookie.
        try {
            Http.Result home = Http.get("https://www.bilibili.com/", REFERER);
            String b3 = headerCookie(home.headers, "buvid3");
            String b4 = headerCookie(home.headers, "buvid4");
            if (b3.length() > 0) {
                Prefs.setBuvid(b3, b4);
                Prefs.setBNut(Http.nowSeconds());
            }
        } catch (Exception e) {
            Log.w(TAG, "homepage buvid failed", e);
        }
    }

    private static String headerCookie(Map<String, List<String>> headers, String name) {
        if (headers == null) {
            return "";
        }
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            String key = e.getKey();
            if (key == null || !"Set-Cookie".equalsIgnoreCase(key) || e.getValue() == null) {
                continue;
            }
            for (String raw : e.getValue()) {
                if (raw == null) {
                    continue;
                }
                String[] pieces = raw.split(";");
                for (String piece : pieces) {
                    int eq = piece.indexOf('=');
                    if (eq > 0 && name.equals(piece.substring(0, eq).trim())) {
                        return piece.substring(eq + 1).trim();
                    }
                }
            }
        }
        return "";
    }

    private static final String DM_IMG_STR =
            "V2ViR0wgMS4wIChPcGVuR0wgRVMgMi4wIENocm9taXVtKQ";
    private static final String DM_COVER_IMG_STR =
            "QU5HTEUgKEludGVsLCBJbnRlbChSKSBBcmMoVE0pIEEzMTAgR3JhcGhpY3MgKDB4MDAwMDU2QTYpIERpcmVjdDNEMTEg"
            + "dnNfNV8wIHBzXzVfMCwgRDNEMTEpR29vZ2xlIEluYy4gKEludGVsKQ";
    private static final String DM_IMG_INTER = "{\"ds\":[],\"wh\":[2906,3307,98],\"of\":[456,912,456]}";

    /** Personalized home feed. */
    public static List<Video> recommend() throws Exception {
        ensureBuvid();
        String url = API + "/x/web-interface/index/top/feed/rcmd?ps=20&fresh_type=4";
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONArray list = data == null ? null : data.optJSONArray("item");
        ArrayList<Video> out = new ArrayList<Video>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Video v = new Video();
                v.aid = o.optLong("id", 0);
                v.bvid = o.optString("bvid", "");
                v.cid = o.optLong("cid", 0);
                v.title = o.optString("title", "");
                v.pic = fixPic(o.optString("pic", ""));
                v.duration = o.optInt("duration", 0);
                JSONObject owner = o.optJSONObject("owner");
                if (owner != null) {
                    v.author = owner.optString("name", "");
                }
                JSONObject stat = o.optJSONObject("stat");
                if (stat != null) {
                    v.playCount = stat.optLong("view", 0);
                    v.danmakuCount = stat.optLong("danmaku", 0);
                }
                if (v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    /** A user's uploads, using the browser fingerprint parameters required by the space API. */
    public static List<Video> userVideos(long mid, int page) throws Exception {
        ensureBuvid();
        Map<String, String> params = new LinkedHashMap<String, String>();
        params.put("mid", String.valueOf(mid));
        params.put("ps", "20");
        params.put("pn", String.valueOf(page));
        params.put("order", "pubdate");
        params.put("platform", "web");
        params.put("web_location", "333.1387");
        params.put("dm_img_list", "[]");
        params.put("dm_img_str", DM_IMG_STR);
        params.put("dm_cover_img_str", DM_COVER_IMG_STR);
        params.put("dm_img_inter", DM_IMG_INTER);
        String query = Wbi.sign(params);
        String referer = "https://space.bilibili.com/" + mid + "/video";
        Map<String, String> headers = new LinkedHashMap<String, String>();
        headers.put("Origin", "https://space.bilibili.com");
        headers.put("Referer", referer);
        Http.Result r = Http.get(API + "/x/space/wbi/arc/search?" + query, referer, headers);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONObject listObj = data == null ? null : data.optJSONObject("list");
        JSONArray list = listObj == null ? null : listObj.optJSONArray("vlist");
        ArrayList<Video> out = new ArrayList<Video>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Video v = new Video();
                v.aid = o.optLong("aid", 0);
                v.bvid = o.optString("bvid", "");
                v.title = o.optString("title", "");
                v.pic = fixPic(o.optString("pic", ""));
                v.author = o.optString("author", "");
                v.playCount = o.optLong("play", 0);
                v.danmakuCount = o.optLong("video_review", 0);
                v.duration = parseDuration(o.optString("length", "0"));
                if (v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    /** True when a bili_jct cookie is available for state-changing actions. */
    public static boolean hasCsrf() {
        return cookieValue(Prefs.getUserCookie(), "bili_jct").length() > 0;
    }

    public static boolean like(long aid) {
        return action("/x/web-interface/archive/like", "aid", aid, "like", "1");
    }

    public static boolean coin(long aid) {
        return action("/x/web-interface/coin/add", "aid", aid, "multiply", "1");
    }

    public static boolean favorite(long aid, long mediaId) {
        try {
            Map<String, String> params = new LinkedHashMap<String, String>();
            params.put("rid", String.valueOf(aid));
            params.put("type", "2");
            params.put("add_media_ids", String.valueOf(mediaId));
            params.put("del_media_ids", "");
            String csrf = cookieValue(Prefs.getUserCookie(), "bili_jct");
            if (csrf.length() == 0) {
                return false;
            }
            params.put("csrf", csrf);
            Http.Result r = Http.postForm(API + "/x/v3/fav/resource/deal", params, REFERER);
            JSONObject root = new JSONObject(r.text());
            return root.optInt("code", -1) == 0;
        } catch (Exception e) {
            Log.w(TAG, "favorite failed", e);
            return false;
        }
    }

    private static boolean action(String path, String key, long aid,
                                  String extraKey, String extraValue) {
        try {
            String csrf = cookieValue(Prefs.getUserCookie(), "bili_jct");
            if (csrf.length() == 0) {
                return false;
            }
            Map<String, String> params = new LinkedHashMap<String, String>();
            params.put(key, String.valueOf(aid));
            params.put(extraKey, extraValue);
            params.put("csrf", csrf);
            Http.Result r = Http.postForm(API + path, params, REFERER);
            JSONObject root = new JSONObject(r.text());
            return root.optInt("code", -1) == 0;
        } catch (Exception e) {
            Log.w(TAG, "action failed " + path, e);
            return false;
        }
    }

    public static List<Video> popular(int page) throws Exception {
        ensureBuvid();
        String url = API + "/x/web-interface/popular?ps=20&pn=" + page;
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONArray list = data == null ? null : data.optJSONArray("list");
        ArrayList<Video> out = new ArrayList<Video>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                Video v = parseVideo(list.optJSONObject(i), false);
                if (v != null && v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static List<Video> search(String keyword, int page) throws Exception {
        ensureBuvid();
        Map<String, String> params = new LinkedHashMap<String, String>();
        params.put("search_type", "video");
        params.put("keyword", keyword);
        params.put("page", String.valueOf(page));
        params.put("page_size", "20");
        String query = Wbi.sign(params);
        Http.Result r = Http.get(API + "/x/web-interface/wbi/search/type?" + query, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONArray list = data == null ? null : data.optJSONArray("result");
        ArrayList<Video> out = new ArrayList<Video>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                Video v = parseVideo(list.optJSONObject(i), true);
                if (v != null && v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static Video view(String id) throws Exception {
        boolean byAid = id != null && id.toLowerCase().startsWith("av");
        String param = byAid ? "aid=" + id.substring(2) : "bvid=" + Uri.encode(id);
        String url = API + "/x/web-interface/view?" + param;
        String ref = byAid ? REFERER : "https://www.bilibili.com/video/" + id;
        Http.Result r = Http.get(url, ref);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new IOException("empty video data");
        }
        Video v = parseVideo(data, false);
        if (v == null) {
            throw new IOException("bad video data");
        }
        v.bvid = data.optString("bvid", id);
        v.aid = data.optLong("aid", v.aid);
        v.desc = data.optString("desc", "");
        v.cid = data.optLong("cid", v.cid);
        JSONArray pages = data.optJSONArray("pages");
        v.pages.clear();
        if (pages != null) {
            for (int i = 0; i < pages.length(); i++) {
                JSONObject p = pages.optJSONObject(i);
                if (p == null) {
                    continue;
                }
                Video.Page pg = new Video.Page();
                pg.cid = p.optLong("cid");
                pg.page = p.optInt("page", i + 1);
                pg.part = p.optString("part", "");
                pg.duration = p.optInt("duration");
                v.pages.add(pg);
            }
        }
        if (v.pages.isEmpty() && v.cid != 0) {
            Video.Page pg = new Video.Page();
            pg.cid = v.cid;
            pg.page = 1;
            pg.part = v.title;
            pg.duration = v.duration;
            v.pages.add(pg);
        }
        return v;
    }

    public static PlayInfo playUrl(String bvid, long aid, long cid, int qn) throws Exception {
        ensureBuvid();
        final String referer = "https://www.bilibili.com/video/" + bvid;
        LinkedHashMap<String, String> params = new LinkedHashMap<String, String>();
        params.put("avid", String.valueOf(aid));
        params.put("bvid", bvid);
        params.put("cid", String.valueOf(cid));
        params.put("qn", String.valueOf(qn));
        params.put("fnval", "1");
        params.put("fnver", "0");
        params.put("fourk", "0");
        params.put("platform", "html5");
        params.put("high_quality", "1");

        JSONObject data = null;
        Exception last = null;
        // 1) WBI-signed HTML5 endpoint (current, less likely to be WAF-blocked).
        try {
            data = fetchPlayData(API + "/x/player/wbi/playurl?" + Wbi.sign(params), referer);
        } catch (Exception e) {
            last = e;
            Log.w(TAG, "wbi playurl failed: " + e.getMessage());
        }
        // 2) Legacy HTML5 endpoint.
        if (data == null) {
            try {
                data = fetchPlayData(API + "/x/player/playurl?" + query(params), referer);
            } catch (Exception e) {
                last = e;
                Log.w(TAG, "legacy playurl failed: " + e.getMessage());
            }
        }
        // 3) PC platform WBI endpoint.
        if (data == null) {
            try {
                LinkedHashMap<String, String> pc = new LinkedHashMap<String, String>(params);
                pc.put("platform", "pc");
                data = fetchPlayData(API + "/x/player/wbi/playurl?" + Wbi.sign(pc), referer);
            } catch (Exception e) {
                last = e;
                Log.w(TAG, "pc wbi playurl failed: " + e.getMessage());
            }
        }
        // 4) Legacy PC endpoint.
        if (data == null) {
            try {
                LinkedHashMap<String, String> pc = new LinkedHashMap<String, String>(params);
                pc.put("platform", "pc");
                data = fetchPlayData(API + "/x/player/playurl?" + query(pc), referer);
            } catch (Exception e) {
                last = e;
                Log.w(TAG, "pc legacy playurl failed: " + e.getMessage());
            }
        }
        if (data == null) {
            if (last != null) {
                throw last;
            }
            throw new IOException("playurl failed");
        }
        return parsePlayData(data, qn);
    }

    private static JSONObject fetchPlayData(String url, String referer) throws Exception {
        Http.Result r = Http.get(url, referer);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new IOException("empty play data");
        }
        return data;
    }

    private static String query(Map<String, String> params) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(Uri.encode(e.getKey())).append('=')
                    .append(Uri.encode(e.getValue() == null ? "" : e.getValue()));
        }
        return sb.toString();
    }

    private static PlayInfo parsePlayData(JSONObject data, int qn) throws Exception {
        JSONArray durl = data.optJSONArray("durl");
        if (durl == null || durl.length() == 0) {
            throw new IOException("no mp4 stream: " + data.optString("message", ""));
        }
        PlayInfo info = new PlayInfo();
        JSONObject first = durl.optJSONObject(0);
        info.url = first.optString("url", "");
        info.size = first.optLong("size", 0);
        JSONArray backups = first.optJSONArray("backup_url");
        if (backups != null) {
            info.backups = new String[backups.length()];
            for (int i = 0; i < backups.length(); i++) {
                info.backups[i] = backups.optString(i, "");
            }
        }
        info.quality = data.optInt("quality", qn);
        info.lengthMs = data.optLong("timelength", 0);
        JSONArray qs = data.optJSONArray("accept_quality");
        if (qs != null) {
            info.qualities = new int[qs.length()];
            for (int i = 0; i < qs.length(); i++) {
                info.qualities[i] = qs.optInt(i);
            }
        }
        JSONArray qd = data.optJSONArray("accept_description");
        if (qd != null) {
            info.qualityDesc = new String[qd.length()];
            for (int i = 0; i < qd.length(); i++) {
                info.qualityDesc[i] = qd.optString(i, "");
            }
        }
        if (TextUtils.isEmpty(info.url)) {
            throw new IOException("empty video url");
        }
        return info;
    }

    public static NavInfo nav() throws Exception {
        Http.Result r = Http.get(API + "/x/web-interface/nav", REFERER);
        JSONObject root = new JSONObject(r.text());
        NavInfo n = new NavInfo();
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            return n;
        }
        n.login = data.optInt("isLogin", 0) == 1 || data.optBoolean("isLogin", false);
        n.name = data.optString("uname", "");
        n.mid = data.optLong("mid", 0);
        n.face = fixPic(data.optString("face", ""));
        JSONObject level = data.optJSONObject("level_info");
        if (level != null) {
            n.level = level.optInt("current_level", 0);
        }
        n.coins = data.optLong("coin", 0);
        n.money = data.optLong("money", 0);
        JSONObject vip = data.optJSONObject("vip_label");
        if (vip != null) {
            n.vip = vip.optString("text", "");
        }
        if (n.vip.length() == 0 && data.optInt("vipStatus", 0) == 1) {
            n.vip = "正式会员";
        }
        return n;
    }

    public static QrInfo qrGenerate() throws Exception {
        Http.Result r = Http.get(PASSPORT
                + "/x/passport-login/web/qrcode/generate?source=main-fe-header", REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        QrInfo q = new QrInfo();
        if (data != null) {
            q.url = data.optString("url", "");
            q.key = data.optString("qrcode_key", "");
        }
        if (q.url.length() == 0 || q.key.length() == 0) {
            throw new IOException("qr generate failed");
        }
        return q;
    }

    public static QrPoll qrPoll(String key) throws Exception {
        String url = PASSPORT + "/x/passport-login/web/qrcode/poll?qrcode_key="
                + Uri.encode(key) + "&source=main-fe-header";
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        QrPoll out = new QrPoll();
        JSONObject data = root.optJSONObject("data");
        if (data != null) {
            out.code = data.optInt("code", -1);
            out.message = data.optString("message", "");
            String redirect = data.optString("url", "");
            out.cookie = extractCookie(redirect, r.headers);
        }
        return out;
    }

    /** Returns a raw danmaku segment (protobuf), or null when the segment is empty. */
    public static byte[] danmakuSegment(long aid, long cid, int index) throws Exception {
        String url = API + "/x/v2/dm/web/seg.so?type=1&oid=" + cid + "&pid=" + aid
                + "&segment_index=" + index;
        byte[] data = Http.getBytes(url, REFERER);
        if (data == null || data.length == 0) {
            return null;
        }
        if (data[0] == '{' || data[0] == '<') {
            return null;
        }
        return data;
    }

    public static UserCard userCard(long mid) throws Exception {
        Http.Result r = Http.get(API + "/x/web-interface/card?mid=" + mid, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new IOException("empty card");
        }
        UserCard u = new UserCard();
        JSONObject card = data.optJSONObject("card");
        if (card != null) {
            u.mid = card.optLong("mid", mid);
            u.name = card.optString("name", "");
            u.face = fixPic(card.optString("face", ""));
            u.sign = card.optString("sign", "");
            u.fans = card.optLong("fans", data.optLong("follower", 0));
            u.following = data.optLong("following", card.optLong("attention", 0));
            JSONObject level = card.optJSONObject("level_info");
            if (level != null) {
                u.level = level.optInt("current_level", 0);
            }
            JSONObject official = card.optJSONObject("Official");
            if (official != null) {
                u.verify = official.optString("title", "");
                if (u.verify.length() == 0) {
                    u.verify = official.optString("desc", "");
                }
            }
        }
        u.videos = data.optLong("archive_count", 0);
        u.likes = data.optLong("like_num", 0);
        return u;
    }

    public static List<FavFolder> favoriteFolders(long mid) throws Exception {
        Http.Result r = Http.get(API + "/x/v3/fav/folder/created/list-all?up_mid=" + mid,
                REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        ArrayList<FavFolder> out = new ArrayList<FavFolder>();
        JSONArray list = data == null ? null : data.optJSONArray("list");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                FavFolder f = new FavFolder();
                f.id = o.optLong("id", o.optLong("fid", 0));
                f.title = o.optString("title", "");
                f.count = o.optInt("media_count", 0);
                if (f.id != 0) {
                    out.add(f);
                }
            }
        }
        return out;
    }

    public static List<Video> favoriteVideos(long mediaId) throws Exception {
        String url = API + "/x/v3/fav/resource/list?media_id=" + mediaId
                + "&pn=1&ps=20&platform=web";
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        ArrayList<Video> out = new ArrayList<Video>();
        JSONArray medias = data == null ? null : data.optJSONArray("medias");
        if (medias != null) {
            for (int i = 0; i < medias.length(); i++) {
                JSONObject o = medias.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Video v = new Video();
                v.bvid = o.optString("bvid", "");
                v.aid = o.optLong("id", o.optLong("aid", 0));
                v.title = o.optString("title", "");
                v.pic = fixPic(o.optString("cover", ""));
                v.duration = o.optInt("duration", 0);
                JSONObject upper = o.optJSONObject("upper");
                if (upper != null) {
                    v.author = upper.optString("name", "");
                }
                JSONObject cnt = o.optJSONObject("cnt_info");
                if (cnt != null) {
                    v.playCount = cnt.optLong("play", 0);
                    v.danmakuCount = cnt.optLong("danmaku", 0);
                }
                if (v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static List<Video> toView() throws Exception {
        Http.Result r = Http.get(API + "/x/v2/history/toview?ps=20", REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        ArrayList<Video> out = new ArrayList<Video>();
        JSONArray list = data == null ? null : data.optJSONArray("list");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Video v = new Video();
                v.aid = o.optLong("aid", 0);
                v.bvid = o.optString("bvid", "");
                v.title = o.optString("title", "");
                v.pic = fixPic(o.optString("pic", ""));
                v.duration = o.optInt("duration", 0);
                JSONObject owner = o.optJSONObject("owner");
                if (owner != null) {
                    v.author = owner.optString("name", "");
                }
                JSONObject stat = o.optJSONObject("stat");
                if (stat != null) {
                    v.playCount = stat.optLong("view", 0);
                    v.danmakuCount = stat.optLong("danmaku", 0);
                }
                if (v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static List<User> searchUsers(String keyword, int page) throws Exception {
        ensureBuvid();
        Map<String, String> params = new LinkedHashMap<String, String>();
        params.put("search_type", "bili_user");
        params.put("keyword", keyword);
        params.put("page", String.valueOf(page));
        params.put("page_size", "20");
        String query = Wbi.sign(params);
        Http.Result r = Http.get(API + "/x/web-interface/wbi/search/type?" + query, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONArray list = data == null ? null : data.optJSONArray("result");
        ArrayList<User> out = new ArrayList<User>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject o = list.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                User u = new User();
                u.mid = o.optLong("mid");
                u.name = o.optString("uname", "");
                u.sign = o.optString("usign", "");
                u.face = fixPic(o.optString("upic", ""));
                u.fans = o.optLong("fans", 0);
                u.videos = o.optLong("videos", 0);
                u.level = o.optInt("level", 0);
                u.verify = o.optString("verify_info", "");
                JSONObject verify = o.optJSONObject("official_verify");
                if (verify != null && u.verify.length() == 0) {
                    u.verify = verify.optString("desc", "");
                }
                if (u.mid != 0 && u.name.length() > 0) {
                    out.add(u);
                }
            }
        }
        return out;
    }

    /** New videos in one partition; falls back to the partition ranking endpoint. */
    public static List<Video> region(int rid, int page) throws Exception {
        ensureBuvid();
        try {
            String url = API + "/x/web-interface/newlist?rid=" + rid + "&ps=20&pn=" + page;
            Http.Result r = Http.get(url, REFERER);
            JSONObject root = new JSONObject(r.text());
            checkCode(root);
            JSONObject data = root.optJSONObject("data");
            JSONArray list = data == null ? null : data.optJSONArray("archives");
            ArrayList<Video> out = new ArrayList<Video>();
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    Video v = parseVideo(list.optJSONObject(i), false);
                    if (v != null && v.bvid.length() > 0) {
                        out.add(v);
                    }
                }
            }
            if (!out.isEmpty()) {
                return out;
            }
        } catch (Exception e) {
            Log.w(TAG, "region newlist failed", e);
        }
        String url = API + "/x/web-interface/ranking/v2?rid=" + rid + "&type=all";
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        JSONArray list = data == null ? null : data.optJSONArray("list");
        ArrayList<Video> out = new ArrayList<Video>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                Video v = parseVideo(list.optJSONObject(i), false);
                if (v != null && v.bvid.length() > 0) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    public static final class CommentPage {
        public final ArrayList<Comment> comments = new ArrayList<Comment>();
        public String nextOffset = "";
        public boolean end = true;
        public int total;
    }

    /**
     * Top-level comments. mode=2 hot, mode=3 latest; offset is the opaque
     * cursor.pagination_reply.next_offset value from the previous page.
     */
    public static CommentPage comments(long aid, int mode, String offset) throws Exception {
        return comments(aid, mode, offset, REFERER);
    }

    public static CommentPage comments(long aid, int mode, String offset, String referer)
            throws Exception {
        ensureBuvid();
        Map<String, String> params = new LinkedHashMap<String, String>();
        params.put("oid", String.valueOf(aid));
        params.put("type", "1");
        params.put("mode", String.valueOf(mode));
        params.put("pagination_str", offset == null || offset.length() == 0
                ? "{\"offset\":\"\"}" : "{\"offset\":\"" + offset + "\"}");
        params.put("plat", "1");
        params.put("seek_rpid", "");
        params.put("web_location", "1315875");
        CommentPage page = new CommentPage();
        try {
            String query = Wbi.sign(params);
            Http.Result r = Http.get(API + "/x/v2/reply/wbi/main?" + query, referer);
            JSONObject root = new JSONObject(r.text());
            checkCode(root);
            JSONObject data = root.optJSONObject("data");
            if (data == null) {
                return page;
            }
            parseComments(data, page);
            return page;
        } catch (Exception e) {
            Log.w(TAG, "comment main failed, fallback", e);
        }
        // Legacy fallback (only a few hot comments on current Bilibili).
        Http.Result r = Http.get(API + "/x/v2/reply?type=1&oid=" + aid
                + "&pn=1&ps=20&sort=1", referer);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        if (data != null) {
            JSONObject pageInfo = data.optJSONObject("page");
            if (pageInfo != null) {
                page.total = pageInfo.optInt("count", page.total);
            }
            parseComments(data, page);
            page.end = true;
        }
        return page;
    }

    private static void parseComments(JSONObject data, CommentPage page) {
        JSONObject cursor = data.optJSONObject("cursor");
        if (cursor != null) {
            page.total = cursor.optInt("all_count", page.total);
            page.end = cursor.optBoolean("is_end", false);
            JSONObject pagination = cursor.optJSONObject("pagination_reply");
            if (pagination != null) {
                page.nextOffset = pagination.optString("next_offset", "");
            }
        }
        JSONArray replies = data.optJSONArray("replies");
        if (replies == null || replies.length() == 0) {
            replies = data.optJSONArray("top_replies");
        }
        if (replies == null) {
            return;
        }
        for (int i = 0; i < replies.length(); i++) {
            Comment c = parseComment(replies.optJSONObject(i));
            if (c != null) {
                page.comments.add(c);
            }
        }
    }

    /** Replies under one top-level comment. */
    public static List<Comment> replies(long aid, long root, int page) throws Exception {
        String url = API + "/x/v2/reply/reply?oid=" + aid + "&type=1&root=" + root
                + "&ps=10&pn=" + page;
        Http.Result r = Http.get(url, REFERER);
        JSONObject rootJson = new JSONObject(r.text());
        checkCode(rootJson);
        JSONObject data = rootJson.optJSONObject("data");
        ArrayList<Comment> out = new ArrayList<Comment>();
        JSONArray replies = data == null ? null : data.optJSONArray("replies");
        if (replies != null) {
            for (int i = 0; i < replies.length(); i++) {
                Comment c = parseComment(replies.optJSONObject(i));
                if (c != null) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    private static Comment parseComment(JSONObject o) {
        if (o == null) {
            return null;
        }
        Comment c = new Comment();
        c.rpid = o.optLong("rpid");
        c.like = o.optLong("like", 0);
        c.ctime = o.optLong("ctime", 0);
        c.replyCount = o.optInt("rcount", 0);
        JSONObject member = o.optJSONObject("member");
        if (member != null) {
            c.mid = member.optLong("mid");
            c.author = member.optString("uname", "");
            c.avatar = fixPic(member.optString("avatar", ""));
        }
        JSONObject content = o.optJSONObject("content");
        if (content != null) {
            c.message = content.optString("message", "");
        }
        return c.message.length() > 0 ? c : null;
    }

    /** Cloud watch history; requires a valid SESSDATA cookie. */
    public static List<Video> history() throws Exception {
        String url = API + "/x/web-interface/history/cursor?ps=20&type=archive";
        Http.Result r = Http.get(url, REFERER);
        JSONObject root = new JSONObject(r.text());
        checkCode(root);
        JSONObject data = root.optJSONObject("data");
        ArrayList<Video> out = new ArrayList<Video>();
        JSONArray list = data == null ? null : data.optJSONArray("list");
        if (list == null) {
            return out;
        }
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.optJSONObject(i);
            if (o == null) {
                continue;
            }
            Video v = new Video();
            v.bvid = o.optString("bvid", "");
            v.aid = o.optLong("aid", 0);
            v.title = o.optString("title", "");
            v.pic = fixPic(o.optString("cover", ""));
            v.author = o.optString("author_name", "");
            v.duration = o.optInt("duration", 0);
            v.progressMs = o.optLong("progress", 0) * 1000L;
            v.viewAt = o.optLong("view_at", 0);
            JSONObject h = o.optJSONObject("history");
            if (h != null) {
                if (v.bvid.length() == 0) {
                    v.bvid = h.optString("bvid", "");
                }
                if (v.aid == 0) {
                    v.aid = h.optLong("oid", 0);
                }
            }
            if (v.bvid.length() > 0) {
                out.add(v);
            }
        }
        return out;
    }

    /** Reports watch progress to Bilibili's cloud history (requires bili_jct). */
    public static boolean reportHistory(long aid, long cid, int progressSec) {
        try {
            String csrf = cookieValue(Prefs.getUserCookie(), "bili_jct");
            if (csrf.length() == 0 || aid == 0 || cid == 0) {
                return false;
            }
            Map<String, String> params = new LinkedHashMap<String, String>();
            params.put("aid", String.valueOf(aid));
            params.put("cid", String.valueOf(cid));
            params.put("progress", String.valueOf(Math.max(0, progressSec)));
            params.put("csrf", csrf);
            Http.Result r = Http.postForm(API + "/x/v2/history/report", params, REFERER);
            JSONObject root = new JSONObject(r.text());
            return root.optInt("code", -1) == 0;
        } catch (Exception e) {
            Log.w(TAG, "history report failed", e);
            return false;
        }
    }

    private static String cookieValue(String cookie, String name) {
        if (cookie == null) {
            return "";
        }
        for (String piece : cookie.split(";")) {
            int eq = piece.indexOf('=');
            if (eq > 0 && name.equals(piece.substring(0, eq).trim())) {
                return piece.substring(eq + 1).trim();
            }
        }
        return "";
    }

    private static void checkCode(JSONObject root) throws IOException {
        int code = root.optInt("code", 0);
        if (code != 0) {
            throw new IOException("Bili " + code + ": " + root.optString("message", ""));
        }
    }

    private static Video parseVideo(JSONObject o, boolean search) {
        if (o == null) {
            return null;
        }
        Video v = new Video();
        v.bvid = o.optString("bvid", "");
        v.aid = o.optLong("aid", 0);
        String title = o.optString("title", "");
        v.title = Html.fromHtml(title).toString();
        v.pic = fixPic(o.optString("pic", ""));
        v.desc = o.optString("desc", "");
        if (search) {
            v.author = o.optString("author", "");
            v.duration = parseDuration(o.optString("duration", "0"));
            v.playCount = parseCount(o.opt("play"));
            v.danmakuCount = parseCount(o.opt("danmaku"));
            v.cid = o.optLong("cid", 0);
        } else {
            JSONObject owner = o.optJSONObject("owner");
            v.author = owner == null ? "" : owner.optString("name", "");
            v.duration = o.optInt("duration", 0);
            JSONObject stat = o.optJSONObject("stat");
            if (stat != null) {
                v.playCount = stat.optLong("view", 0);
                v.danmakuCount = stat.optLong("danmaku", 0);
            }
            v.cid = o.optLong("cid", 0);
        }
        return v;
    }

    private static long parseCount(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static int parseDuration(String value) {
        if (value == null) {
            return 0;
        }
        value = value.trim();
        try {
            String[] parts = value.split(":");
            if (parts.length == 3) {
                return Integer.parseInt(parts[0]) * 3600 + Integer.parseInt(parts[1]) * 60
                        + Integer.parseInt(parts[2]);
            }
            if (parts.length == 2) {
                return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
            }
            return Integer.parseInt(parts[0]);
        } catch (Exception e) {
            return 0;
        }
    }

    /** Requests a small JPEG rendition from the hdslb image CDN (much lighter on 2.3). */
    public static String thumb(String url, int width, int height) {
        if (url == null || url.length() == 0) {
            return "";
        }
        if (!url.contains("hdslb.com")) {
            return url;
        }
        int at = url.indexOf('@');
        if (at >= 0) {
            url = url.substring(0, at);
        }
        int q = url.indexOf('?');
        if (q >= 0) {
            url = url.substring(0, q);
        }
        return url + "@" + width + "w_" + height + "h.jpg";
    }

    public static String fixPic(String s) {
        if (s == null) {
            return "";
        }
        if (s.startsWith("//")) {
            return "http:" + s;
        }
        if (s.startsWith("https://")) {
            return "http://" + s.substring(8);
        }
        return s;
    }

    private static String extractCookie(String redirect, Map<String, List<String>> headers) {
        Map<String, String> map = new LinkedHashMap<String, String>();
        try {
            Uri u = Uri.parse(redirect);
            putCookie(map, "SESSDATA", u.getQueryParameter("SESSDATA"));
            putCookie(map, "bili_jct", u.getQueryParameter("bili_jct"));
            putCookie(map, "DedeUserID", u.getQueryParameter("DedeUserID"));
            putCookie(map, "DedeUserID__ckMd5", u.getQueryParameter("DedeUserID__ckMd5"));
            putCookie(map, "sid", u.getQueryParameter("sid"));
        } catch (Exception ignored) {
        }
        if (headers != null) {
            for (Map.Entry<String, List<String>> e : headers.entrySet()) {
                String key = e.getKey();
                if (key == null || !"Set-Cookie".equalsIgnoreCase(key)) {
                    continue;
                }
                List<String> values = e.getValue();
                if (values == null) {
                    continue;
                }
                for (String raw : values) {
                    if (raw == null) {
                        continue;
                    }
                    String[] pieces = raw.split(";");
                    for (String piece : pieces) {
                        int eq = piece.indexOf('=');
                        if (eq <= 0) {
                            continue;
                        }
                        String name = piece.substring(0, eq).trim();
                        if ("SESSDATA".equals(name) || "bili_jct".equals(name)
                                || "DedeUserID".equals(name)
                                || "DedeUserID__ckMd5".equals(name)
                                || "sid".equals(name)) {
                            putCookie(map, name, piece.substring(eq + 1).trim());
                        }
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private static void putCookie(Map<String, String> map, String name, String value) {
        if (value != null && value.length() > 0 && !map.containsKey(name)) {
            map.put(name, value);
        }
    }
}
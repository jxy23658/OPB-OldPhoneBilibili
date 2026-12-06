package com.opb.api;

import com.opb.Prefs;

import org.json.JSONObject;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bilibili WBI request signing (md5 of sorted query + mixin key). */
public final class Wbi {
    private static final int[] TAB = new int[]{
            46, 47, 18, 2, 53, 8, 23, 32, 15, 50, 10, 31, 58, 3, 45, 35,
            27, 43, 5, 49, 33, 9, 42, 19, 29, 28, 14, 39, 12, 38, 41, 13,
            37, 48, 7, 16, 24, 55, 40, 61, 26, 17, 0, 1, 60, 51, 30, 4,
            22, 25, 54, 21, 56, 59, 6, 63, 57, 62, 11, 36, 20, 34, 44, 52
    };

    private Wbi() {
    }

    private static String mixinKey(String img, String sub) {
        String raw = img + sub;
        StringBuilder sb = new StringBuilder(32);
        for (int i = 0; i < 32 && i < TAB.length; i++) {
            if (TAB[i] < raw.length()) {
                sb.append(raw.charAt(TAB[i]));
            }
        }
        return sb.toString();
    }

    private static void ensureKeys() throws Exception {
        long age = System.currentTimeMillis() - Prefs.getWbiTime();
        if (Prefs.getWbiImgKey().length() > 10 && Prefs.getWbiSubKey().length() > 10
                && age > 0 && age < 6L * 60L * 60L * 1000L) {
            return;
        }
        Http.Result r = Http.get("https://api.bilibili.com/x/web-interface/nav");
        JSONObject root = new JSONObject(r.text());
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            throw new Exception("nav failed");
        }
        JSONObject img = data.optJSONObject("wbi_img");
        if (img == null) {
            throw new Exception("no wbi_img");
        }
        String iu = img.optString("img_url", "");
        String su = img.optString("sub_url", "");
        String ik = fileName(iu);
        String sk = fileName(su);
        if (ik.length() == 0 || sk.length() == 0) {
            throw new Exception("bad wbi keys");
        }
        Prefs.setWbi(ik, sk);
    }

    private static String fileName(String url) {
        int slash = url.lastIndexOf('/');
        String name = slash >= 0 ? url.substring(slash + 1) : url;
        int dot = name.indexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String md5(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] b = md.digest(s.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder(32);
        for (byte x : b) {
            int v = x & 0xff;
            if (v < 16) {
                sb.append('0');
            }
            sb.append(Integer.toHexString(v));
        }
        return sb.toString();
    }

    /** RFC 3986 percent-encoding; matches JavaScript encodeURIComponent for our values. */
    private static String encode(String s) throws Exception {
        byte[] bytes = s.getBytes("UTF-8");
        StringBuilder sb = new StringBuilder(bytes.length + 16);
        for (byte b : bytes) {
            int c = b & 0xFF;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.'
                    || c == '~') {
                sb.append((char) c);
            } else {
                sb.append('%');
                String hex = Integer.toHexString(c).toUpperCase();
                if (hex.length() < 2) {
                    sb.append('0');
                }
                sb.append(hex);
            }
        }
        return sb.toString();
    }

    public static String sign(Map<String, String> input) throws Exception {
        ensureKeys();
        Map<String, String> params = new LinkedHashMap<String, String>(input);
        params.put("wts", String.valueOf(Http.nowSeconds()));
        List<String> keys = new ArrayList<String>(params.keySet());
        Collections.sort(keys);
        StringBuilder q = new StringBuilder();
        for (String k : keys) {
            String v = params.get(k);
            if (v == null) {
                v = "";
            }
            v = v.replace("!", "").replace("'", "").replace("(", "")
                    .replace(")", "").replace("*", "");
            if (q.length() > 0) {
                q.append('&');
            }
            q.append(encode(k)).append('=').append(encode(v));
        }
        String rid = md5(q.toString() + mixinKey(Prefs.getWbiImgKey(), Prefs.getWbiSubKey()));
        return q + "&w_rid=" + rid;
    }
}
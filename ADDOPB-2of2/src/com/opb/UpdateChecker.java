package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.PackageInfo;

import com.opb.api.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/** Checks GitHub Releases for a newer OPB version. */
public final class UpdateChecker {
    private static long lastAutoCheck;

    private UpdateChecker() {
    }

    public static void check(final Activity activity, final boolean manual) {
        long now = System.currentTimeMillis();
        if (!manual && now - lastAutoCheck < 30L * 60L * 1000L) {
            return;
        }
        lastAutoCheck = now;
        final String repo = activity.getString(R.string.github_repo);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = "https://api.github.com/repos/" + repo + "/releases/latest";
                    Http.Result response = Http.get(url, "https://github.com/");
                    final JSONObject root = new JSONObject(response.text());
                    final String tag = root.optString("tag_name", "");
                    String current = currentVersion(activity);
                    if (tag.length() == 0) {
                        checkContents(activity, repo, manual);
                        return;
                    }
                    if (!newer(tag, current)) {
                        if (manual) {
                            toast(activity, "已经是最新版本（" + current + "）");
                        }
                        return;
                    }
                    final String page = root.optString("html_url", "https://github.com/" + repo);
                    final String body = root.optString("body", "");
                    final String apk = findApk(root.optJSONArray("assets"));
                    activity.runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (activity.isFinishing()) {
                                return;
                            }
                            String message = "当前版本：" + currentVersion(activity)
                                    + "\n最新版本：" + tag;
                            if (body.length() > 0) {
                                message += "\n\n" + (body.length() > 800
                                        ? body.substring(0, 800) + "…" : body);
                            }
                            AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                                    .setTitle("发现新版本 " + tag)
                                    .setMessage(message)
                                    .setNegativeButton("稍后", null);
                            if (apk.length() > 0) {
                                builder.setPositiveButton("直接下载 APK",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                open(activity, apk);
                                            }
                                        });
                                builder.setNeutralButton("打开发布页",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                open(activity, page);
                                            }
                                        });
                            } else {
                                builder.setPositiveButton("打开发布页",
                                        new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                open(activity, page);
                                            }
                                        });
                            }
                            builder.show();
                        }
                    });
                } catch (final Exception e) {
                    if (manual) {
                        toast(activity, "检查更新失败，请检查网络");
                    }
                }
            }
        }).start();
    }

    /** Fallback: an APK uploaded directly to the repository root. */
    private static void checkContents(final Activity activity, final String repo,
                                      final boolean manual) throws Exception {
        String url = "https://api.github.com/repos/" + repo + "/contents/";
        Http.Result response = Http.get(url, "https://github.com/");
        JSONArray root = new JSONArray(response.text());
        final String current = currentVersion(activity);
        String bestName = "";
        String bestUrl = "";
        for (int i = 0; i < root.length(); i++) {
            JSONObject item = root.optJSONObject(i);
            if (item == null || !item.optString("name", "").toLowerCase().endsWith(".apk")) {
                continue;
            }
            String name = item.optString("name", "");
            if (newer(name, current) && (bestName.length() == 0 || newer(name, bestName))) {
                bestName = name;
                bestUrl = item.optString("download_url", "");
            }
        }
        if (bestName.length() == 0 || bestUrl.length() == 0) {
            if (manual) {
                toast(activity, "已经是最新版本（" + current + "）");
            }
            return;
        }
        final String name = bestName;
        final String apk = bestUrl;
        final String page = "https://github.com/" + repo;
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) {
                    return;
                }
                new AlertDialog.Builder(activity)
                        .setTitle("发现新 APK")
                        .setMessage("当前版本：" + currentVersion(activity)
                                + "\n最新 APK：" + name
                                + "\n\n来源：仓库根目录")
                        .setPositiveButton("直接下载 APK",
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        open(activity, apk);
                                    }
                                })
                        .setNeutralButton("打开发布页",
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        open(activity, page);
                                    }
                                })
                        .setNegativeButton("稍后", null)
                        .show();
            }
        });
    }

    private static String findApk(JSONArray assets) {
        if (assets == null) {
            return "";
        }
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.optJSONObject(i);
            if (a == null) {
                continue;
            }
            String name = a.optString("name", "").toLowerCase();
            if (name.endsWith(".apk")) {
                return a.optString("browser_download_url", "");
            }
        }
        return "";
    }

    private static void open(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast(activity, "无法打开浏览器");
        }
    }

    private static void toast(final Activity activity, final String message) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!activity.isFinishing()) {
                    Ui.toast(activity, message);
                }
            }
        });
    }

    private static String currentVersion(Activity activity) {
        try {
            PackageInfo info = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean newer(String tag, String current) {
        int[] a = numbers(tag);
        int[] b = numbers(current);
        int n = Math.max(a.length, b.length);
        for (int i = 0; i < n; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return x > y;
            }
        }
        return false;
    }

    private static int[] numbers(String version) {
        String cleaned = version == null ? "" : version.replaceAll("[^0-9.]", "");
        String[] parts = cleaned.length() == 0 ? new String[]{"0"} : cleaned.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (Exception e) {
                out[i] = 0;
            }
        }
        return out;
    }
}
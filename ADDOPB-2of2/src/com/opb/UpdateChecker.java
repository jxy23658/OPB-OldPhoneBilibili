package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;

import com.opb.api.Http;

import org.json.JSONArray;
import org.json.JSONObject;

/** Checks GitHub Releases (or a repo-root APK) for a newer OPB version. */
public final class UpdateChecker {
    private UpdateChecker() {
    }

    public static void check(final Activity activity, final boolean manual) {
        if (!Prefs.autoUpdate() && !manual) {
            return;
        }
        final String repo = activity.getString(R.string.github_repo);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String url = "https://api.github.com/repos/" + repo + "/releases/latest";
                    Http.Result response = Http.getExternal(url);
                    JSONObject root = new JSONObject(response.text());
                    final String tag = root.optString("tag_name", "");
                    if (tag.length() == 0) {
                        checkContents(activity, repo, manual);
                        return;
                    }
                    int cmp = compare(tag, currentVersion(activity));
                    if (cmp == 0) {
                        if (manual) {
                            info(activity, "检查更新",
                                    "目前版本已经最新（" + currentVersion(activity) + "）");
                        }
                        return;
                    }
                    if (cmp < 0) {
                        if (manual) {
                            info(activity, "检查更新", "鸭穿越了，仓库的版本号更低（"
                                    + tag + "），当前是 " + currentVersion(activity)
                                    + "。可能是第三方仓库，不做任何下载。");
                        }
                        return;
                    }
                    final String page = root.optString("html_url", "https://github.com/" + repo);
                    final String body = root.optString("body", "");
                    final String apk = findApk(root.optJSONArray("assets"));
                    showUpdate(activity, tag, page, body, apk);
                } catch (final Exception e) {
                    if (manual) {
                        toast(activity, "检查更新失败，请检查网络");
                    }
                }
            }
        }).start();
    }

    private static void showUpdate(final Activity activity, final String tag,
                                   final String page, final String body, final String apk) {
        final String current = currentVersion(activity);
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) {
                    return;
                }
                String message = "当前版本：" + current + "\n仓库版本：" + tag;
                if (body.length() > 0) {
                    message += "\n\n" + (body.length() > 800
                            ? body.substring(0, 800) + "…" : body);
                }
                AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                        .setTitle("有更新的版本")
                        .setMessage(message)
                        .setNegativeButton("稍后", null);
                if (apk.length() > 0) {
                    builder.setPositiveButton("自动下载更新",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    UpdateDownloader.start(activity, apk, tag);
                                }
                            });
                    builder.setNeutralButton("去仓库查看",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    open(activity, page);
                                }
                            });
                } else {
                    builder.setPositiveButton("去仓库查看",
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
    }

    /** Fallback: an APK uploaded directly to the repository root. */
    private static void checkContents(final Activity activity, final String repo,
                                      final boolean manual) throws Exception {
        String url = "https://api.github.com/repos/" + repo + "/contents/";
        Http.Result response = Http.getExternal(url);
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
            if (bestName.length() == 0 || compare(name, bestName) > 0) {
                bestName = name;
                bestUrl = item.optString("download_url", "");
            }
        }
        if (bestName.length() == 0 || bestUrl.length() == 0) {
            if (manual) {
                info(activity, "检查更新", "目前版本已经最新（" + current + "）");
            }
            return;
        }
        int cmp = compare(bestName, current);
        if (cmp == 0) {
            if (manual) {
                info(activity, "检查更新", "目前版本已经最新（" + current + "）");
            }
            return;
        }
        if (cmp < 0) {
            if (manual) {
                info(activity, "检查更新", "鸭穿越了，仓库的版本号更低（"
                        + bestName + "），当前是 " + current
                        + "。可能是第三方仓库，不做任何下载。");
            }
            return;
        }
        final String page = "https://github.com/" + repo;
        final String name = bestName;
        final String apk = bestUrl;
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) {
                    return;
                }
                new AlertDialog.Builder(activity)
                        .setTitle("有更新的版本")
                        .setMessage("当前版本：" + current + "\n仓库 APK：" + name)
                        .setPositiveButton("自动下载更新",
                                new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        UpdateDownloader.start(activity, apk, name);
                                    }
                                })
                        .setNeutralButton("去仓库查看",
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
        String best = "";
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.optJSONObject(i);
            if (a == null) {
                continue;
            }
            String name = a.optString("name", "");
            if (!name.toLowerCase().endsWith(".apk")) {
                continue;
            }
            if (best.length() == 0 || compare(name, best) > 0) {
                best = a.optString("browser_download_url", "");
            }
            if (best.length() > 0) {
                return best;
            }
        }
        return best;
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

    private static void info(final Activity activity, final String title, final String message) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!activity.isFinishing()) {
                    new AlertDialog.Builder(activity)
                            .setTitle(title)
                            .setMessage(message)
                            .setPositiveButton("知道了", null)
                            .show();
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

    private static int compare(String left, String right) {
        int[] a = numbers(left);
        int[] b = numbers(right);
        int n = Math.max(a.length, b.length);
        for (int i = 0; i < n; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return x > y ? 1 : -1;
            }
        }
        return 0;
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

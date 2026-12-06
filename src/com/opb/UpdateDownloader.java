package com.opb;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.lang.reflect.Method;

/** Downloads an update APK with DownloadManager, then opens the system installer. */
public final class UpdateDownloader {
    private UpdateDownloader() {
    }

    public static void start(final Activity activity, String url, String tag) {
        try {
            DownloadManager manager = (DownloadManager) activity
                    .getSystemService(Context.DOWNLOAD_SERVICE);
            if (manager == null) {
                Ui.toast(activity, "系统下载器不可用，请去仓库下载");
                return;
            }
            String safe = tag == null ? "new" : tag.replaceAll("[^0-9A-Za-z._-]", "_");
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("OPB 更新");
            request.setDescription("正在下载 " + safe);
            request.setMimeType("application/vnd.android.package-archive");
            final File target = new File(activity.getExternalFilesDir(
                    Environment.DIRECTORY_DOWNLOADS), "OPB-" + safe + ".apk");
            request.setDestinationInExternalFilesDir(activity,
                    Environment.DIRECTORY_DOWNLOADS, "OPB-" + safe + ".apk");
            final long id = manager.enqueue(request);
            Ui.toast(activity, "开始下载更新…");
            poll(activity, manager, id, target);
        } catch (Exception e) {
            Ui.toast(activity, "下载失败，请去仓库下载");
        }
    }

    private static void poll(final Activity activity, final DownloadManager manager,
                             final long id, final File target) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 600; i++) {
                    try {
                        Thread.sleep(1000L);
                    } catch (InterruptedException e) {
                        return;
                    }
                    Cursor cursor = null;
                    try {
                        cursor = manager.query(new DownloadManager.Query().setFilterById(id));
                        if (cursor == null || !cursor.moveToFirst()) {
                            continue;
                        }
                        int status = cursor.getInt(cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_STATUS));
                        if (status == DownloadManager.STATUS_SUCCESSFUL) {
                            Uri downloaded = null;
                            if (Build.VERSION.SDK_INT >= 11) {
                                try {
                                    Method method = manager.getClass().getMethod(
                                            "getUriForDownloadedFile", long.class);
                                    downloaded = (Uri) method.invoke(manager, id);
                                } catch (Exception ignored) {
                                }
                            }
                            final Uri uri = downloaded != null
                                    ? downloaded : Uri.fromFile(target);
                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (uri == null) {
                                        Ui.toast(activity, "下载完成，请到文件管理器安装");
                                        return;
                                    }
                                    try {
                                        Intent install = new Intent(Intent.ACTION_VIEW);
                                        install.setDataAndType(uri,
                                                "application/vnd.android.package-archive");
                                        install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                                                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                        activity.startActivity(install);
                                    } catch (Exception e) {
                                        Ui.toast(activity, "请到文件管理器安装已下载的 APK");
                                    }
                                }
                            });
                            return;
                        }
                        if (status == DownloadManager.STATUS_FAILED) {
                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Ui.toast(activity, "下载失败，请去仓库下载");
                                }
                            });
                            return;
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (cursor != null) {
                            cursor.close();
                        }
                    }
                }
                activity.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Ui.toast(activity, "下载超时，请去仓库下载");
                    }
                });
            }
        }).start();
    }
}
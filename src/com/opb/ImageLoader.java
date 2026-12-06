package com.opb;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.ImageView;

import com.opb.api.Http;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small memory-cached image loader suitable for 2011-era devices. */
public final class ImageLoader {
    private static final String TAG = "ImgLoader";
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int MAX_CACHE = 48;
    private static final LinkedHashMap<String, Bitmap> CACHE =
            new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
                    return size() > MAX_CACHE;
                }
            };

    private ImageLoader() {
    }

    public static void load(final ImageView view, final String url, final int width,
                            final int height) {
        if (view == null) {
            return;
        }
        if (url == null || url.length() == 0) {
            view.setImageDrawable(null);
            return;
        }
        final String key = url + "#" + width + "x" + height;
        Bitmap cached;
        synchronized (CACHE) {
            cached = CACHE.get(key);
        }
        if (cached != null && !cached.isRecycled()) {
            view.setImageBitmap(cached);
            return;
        }
        view.setTag(url);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = null;
                try {
                    byte[] data = Http.getBytes(url, "https://www.bilibili.com/");
                    BitmapFactory.Options bounds = new BitmapFactory.Options();
                    bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
                    int sample = 1;
                    int tw = width > 0 ? width : 320;
                    int th = height > 0 ? height : 180;
                    while (bounds.outWidth / (sample * 2) >= tw
                            && bounds.outHeight / (sample * 2) >= th) {
                        sample *= 2;
                    }
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = sample;
                    opts.inPreferredConfig = Bitmap.Config.RGB_565;
                    bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
                } catch (Throwable e) {
                    Log.w(TAG, "load failed " + url, e);
                }
                if (bmp == null) {
                    return;
                }
                synchronized (CACHE) {
                    CACHE.put(key, bmp);
                }
                final Bitmap result = bmp;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (url.equals(view.getTag())) {
                            view.setImageBitmap(result);
                        }
                    }
                });
            }
        });
    }
}
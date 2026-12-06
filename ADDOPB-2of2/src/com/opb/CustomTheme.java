package com.opb;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Environment;
import android.view.View;
import android.widget.ImageView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Reads .opbs (and legacy .btheme) skin packages produced by BiliThemeStudio. */
public final class CustomTheme {
    public static boolean loaded;
    public static boolean dark;
    public static String name = "";
    public static String author = "";
    public static String sourcePath = "";
    public static String backgroundPath = "";
    public static int accent;
    public static int bgColor;

    private CustomTheme() {
    }

    public static File themeDir(Context c) {
        File dir = c.getExternalFilesDir("themes");
        if (dir == null) {
            dir = new File(c.getFilesDir(), "themes");
        }
        return dir;
    }

    public static File sourceFile(Context c) {
        File dir = themeDir(c);
        File opbs = new File(dir, "current.opbs");
        if (opbs.isFile()) {
            return opbs;
        }
        File legacyApp = new File(dir, "current.btheme");
        if (legacyApp.isFile()) {
            return legacyApp;
        }
        try {
            File legacyDir = new File(Environment.getExternalStorageDirectory(),
                    "OPB/themes/current");
            File legacy = new File(legacyDir, "current.opbs");
            if (legacy.isFile()) {
                return legacy;
            }
            legacy = new File(legacyDir, "current.btheme");
            if (legacy.isFile()) {
                return legacy;
            }
        } catch (Exception ignored) {
        }
        return opbs;
    }

    public static String describe(Context c) {
        File f = sourceFile(c);
        String base = f.getAbsolutePath();
        if (name != null && name.length() > 0) {
            return name + (author.length() > 0 ? " · " + author : "") + "\n" + base;
        }
        return base;
    }

    public static boolean load(Context c) {
        return loadFile(c, sourceFile(c));
    }

    public static boolean loadFile(Context c, File src) {
        loaded = false;
        dark = false;
        name = "";
        author = "";
        backgroundPath = "";
        accent = 0;
        bgColor = 0;
        sourcePath = src == null ? "" : src.getAbsolutePath();
        if (src == null || !src.isFile()) {
            return false;
        }
        ZipFile zip = null;
        try {
            zip = new ZipFile(src);
            ZipEntry themeEntry = zip.getEntry("theme.json");
            if (themeEntry == null) {
                return false;
            }
            String json = read(zip.getInputStream(themeEntry));
            JSONObject root = new JSONObject(json);
            name = root.optString("name", "");
            author = root.optString("author", "");
            JSONObject colors = root.optJSONObject("colors");
            if (colors != null) {
                accent = parseColor(colors.optString("accent", ""));
                bgColor = parseColor(colors.optString("bg", ""));
            }
            dark = root.optBoolean("dark", false);
            if (!root.has("dark") && bgColor != 0) {
                dark = luminance(bgColor) < 0.45f;
            }
            String bgName = root.optString("background", "");
            ZipEntry bg = bgName.length() > 0 ? zip.getEntry(bgName) : null;
            if (bg == null) {
                Enumeration<? extends ZipEntry> en = zip.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    String n = e.getName().toLowerCase();
                    if (!e.isDirectory() && (n.endsWith(".jpg") || n.endsWith(".jpeg")
                            || n.endsWith(".png") || n.endsWith(".webp"))) {
                        bg = e;
                        break;
                    }
                }
            }
            if (bg != null) {
                String lower = bg.getName().toLowerCase();
                String suffix = lower.endsWith(".png") ? ".png"
                        : lower.endsWith(".webp") ? ".webp" : ".jpg";
                File out = new File(c.getCacheDir(), "opb_custom_bg" + suffix);
                write(zip.getInputStream(bg), out);
                backgroundPath = out.getAbsolutePath();
            }
            loaded = true;
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try {
                if (zip != null) {
                    zip.close();
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static float luminance(int color) {
        float r = Color.red(color) / 255f;
        float g = Color.green(color) / 255f;
        float b = Color.blue(color) / 255f;
        return 0.299f * r + 0.587f * g + 0.114f * b;
    }

    public static List<File> listLocal(Context c) {
        ArrayList<File> result = new ArrayList<File>();
        Set<String> seen = new HashSet<String>();
        scan(themeDir(c), result, seen);
        try {
            scan(new File(Environment.getExternalStorageDirectory(),
                    "OPB/themes"), result, seen);
        } catch (Exception ignored) {
        }
        return result;
    }

    private static void scan(File dir, ArrayList<File> result, Set<String> seen) {
        if (dir == null || !dir.isDirectory()) {
            return;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (!f.isFile()) {
                continue;
            }
            String n = f.getName().toLowerCase();
            if (!(n.endsWith(".opbs") || n.endsWith(".btheme"))) {
                continue;
            }
            if (seen.add(f.getAbsolutePath())) {
                result.add(f);
            }
        }
    }

    public static boolean installLocal(Context c, File src) {
        if (src == null || !src.isFile()) {
            return false;
        }
        File target = new File(themeDir(c), "current.opbs");
        try {
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            copy(src, target);
            if (!loadFile(c, target)) {
                return false;
            }
            Prefs.setCustomTheme(true);
            Prefs.setSkinId("custom");
            Prefs.setDarkTheme(dark);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void copy(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        out.close();
    }

    private static int parseColor(String s) {
        try {
            return s == null || s.length() == 0 ? 0 : Color.parseColor(s);
        } catch (Exception e) {
            return 0;
        }
    }

    public static int accentColor() {
        return loaded && Prefs.isCustomTheme() ? accent : 0;
    }

    public static void applyMain(Activity a) {
        View bg = a.findViewById(R.id.custom_bg);
        View content = a.findViewById(R.id.main_content);
        if (content == null) {
            return;
        }
        boolean enabled = Prefs.isCustomTheme() && loaded;
        if (enabled && backgroundPath.length() > 0) {
            Bitmap bmp = decode(backgroundPath, a);
            if (bmp != null && bg instanceof ImageView) {
                ((ImageView) bg).setImageBitmap(bmp);
                bg.setVisibility(View.VISIBLE);
                content.setBackgroundColor(Color.TRANSPARENT);
                return;
            }
        }
        if (bg != null) {
            bg.setVisibility(View.GONE);
        }
        content.setBackgroundColor(enabled && bgColor != 0 ? bgColor : RetroTheme.bgColor(a));
    }

    public static void applyWindow(Activity a) {
        if (!Prefs.isCustomTheme() || !loaded) {
            return;
        }
        if (backgroundPath.length() > 0) {
            Bitmap bmp = decode(backgroundPath, a);
            if (bmp != null) {
                a.getWindow().setBackgroundDrawable(new BitmapDrawable(a.getResources(), bmp));
            }
        } else if (bgColor != 0) {
            a.getWindow().setBackgroundDrawable(new ColorDrawable(bgColor));
        }
    }

    private static Bitmap decode(String path, Activity a) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int screen = a.getResources().getDisplayMetrics().widthPixels;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= screen) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    private static void write(InputStream in, File out) throws Exception {
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            fos.write(buf, 0, n);
        }
        in.close();
        fos.close();
    }
}

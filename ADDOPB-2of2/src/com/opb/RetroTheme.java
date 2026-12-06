package com.opb;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.Intent;
import android.graphics.PorterDuff;
import android.os.Build;
import android.widget.ImageView;

/** Light/dark retro skin. */
public final class RetroTheme {
    private RetroTheme() {
    }

    public static void apply(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            activity.setTheme(R.style.Theme_Retro_FlatLight);
        } else if ("flat_dark".equals(skin)) {
            activity.setTheme(R.style.Theme_Retro_FlatDark);
        } else if ("bili_pink".equals(skin)) {
            activity.setTheme(R.style.Theme_Retro_Pink);
        } else {
            activity.setTheme(Prefs.isDarkTheme()
                    ? R.style.Theme_Retro_Dark : R.style.Theme_Retro_Light);
        }
    }

    public static void toggle(Activity activity) {
        boolean dark = !Prefs.isDarkTheme();
        if (dark) {
            String current = Prefs.getSkinId();
            if (current.length() > 0 && !"skeuo_dark".equals(current)
                    && !"flat_dark".equals(current)) {
                Prefs.setDaySkin(current);
            }
            Prefs.setDayCustom(Prefs.isCustomTheme());
            Prefs.setCustomTheme(false);
            Prefs.setSkinId("skeuo_dark");
        } else {
            String day = Prefs.getDaySkin();
            if (day.length() == 0 || "skeuo_dark".equals(day) || "flat_dark".equals(day)) {
                day = "skeuo_light";
            }
            Prefs.setSkinId(day);
            Prefs.setCustomTheme(Prefs.getDayCustom());
            if (Prefs.getDayCustom()) {
                CustomTheme.load(activity);
            }
        }
        Prefs.setDarkTheme(dark);
        recreate(activity);
    }

    public static void recreate(Activity activity) {
        if (Build.VERSION.SDK_INT >= 11) {
            try {
                Activity.class.getMethod("recreate").invoke(activity);
                return;
            } catch (Exception ignored) {
            }
        }
        Intent intent = activity.getIntent();
        activity.finish();
        if (intent != null) {
            activity.startActivity(intent);
        }
    }

    public static void applyOrientation(Activity activity) {
        int orientation = Prefs.getOrientation();
        if (orientation == 1) {
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } else if (orientation == 2) {
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
    }

    public static int bgColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_light_bg);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_dark_bg);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_bg);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_bg : R.color.lt_bg);
    }

    public static int textColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_light_text);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_dark_text);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_text);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_text : R.color.lt_text);
    }

    public static int textDimColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_light_dim);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_dark_dim);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_dim);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_dim : R.color.lt_dim);
    }

    public static int borderColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_light_border);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_dark_border);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_border);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_border : R.color.lt_border);
    }

    public static int drawable(Activity activity, int attr) {
        android.util.TypedValue value = new android.util.TypedValue();
        activity.getTheme().resolveAttribute(attr, value, true);
        return value.resourceId;
    }

    public static int accentColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_blue);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_blue_light);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_accent);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_text : R.color.lt_text);
    }

    public static int panelColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_light_panel);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.flat_dark_panel);
        } else if ("bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.pink_panel);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_panel : R.color.lt_panel);
    }

    public static int onAccentColor(Activity activity) {
        String skin = Prefs.getSkinId();
        if ("flat_light".equals(skin) || "bili_pink".equals(skin)) {
            return activity.getResources().getColor(R.color.white);
        } else if ("flat_dark".equals(skin)) {
            return activity.getResources().getColor(R.color.black);
        }
        return activity.getResources().getColor(
                Prefs.isDarkTheme() ? R.color.dk_on_accent : R.color.lt_on_accent);
    }

    public static void tintBack(Activity activity) {
        ImageView back = (ImageView) activity.findViewById(R.id.btn_back);
        if (back != null) {
            back.setColorFilter(textColor(activity), PorterDuff.Mode.SRC_IN);
        }
    }
}
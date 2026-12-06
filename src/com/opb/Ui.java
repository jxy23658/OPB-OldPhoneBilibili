package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;

/** UI helpers shared by the activities. */
public final class Ui {
    private Ui() {
    }

    public static int dp(Context c, float value) {
        return (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                c.getResources().getDisplayMetrics()) + 0.5f);
    }

    public static void toast(Context c, String msg) {
        if (c == null || TextUtils.isEmpty(msg)) {
            return;
        }
        try {
            View view = LayoutInflater.from(c).inflate(R.layout.toast_retro, null);
            TextView text = (TextView) view.findViewById(R.id.toast_text);
            boolean dark = Prefs.isDarkTheme();
            text.setText(msg);
            text.setBackgroundResource(dark
                    ? R.drawable.retro_toast_dark : R.drawable.retro_toast_light);
            text.setTextColor(c.getResources().getColor(
                    dark ? R.color.dk_text : R.color.lt_text));
            Toast toast = new Toast(c);
            toast.setView(view);
            toast.setDuration(Toast.LENGTH_SHORT);
            toast.show();
        } catch (Exception e) {
            Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
        }
    }

    public static void toast(Context c, int resId) {
        if (c != null) {
            toast(c, c.getString(resId));
        }
    }

    public static String formatTime(long ms) {
        if (ms < 0) {
            ms = 0;
        }
        long total = ms / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long s = total % 60L;
        if (h > 0) {
            return String.format("%d:%02d:%02d", h, m, s);
        }
        return String.format("%02d:%02d", m, s);
    }

    public static String formatCount(long value) {
        if (value >= 100000000L) {
            return new DecimalFormat("0.0").format(value / 100000000.0) + "亿";
        }
        if (value >= 10000L) {
            return new DecimalFormat("0.0").format(value / 10000.0) + "万";
        }
        return String.valueOf(value);
    }

    public static void setTab(TextView tab, boolean selected) {
        if (tab == null) {
            return;
        }
        boolean dark = Prefs.isDarkTheme();
        int selectedColor = dark ? 0xFFFFFFFF : 0xFF000000;
        if (selected && Prefs.isFlatSkin()) {
            selectedColor = Prefs.isDarkTheme() ? 0xFF000000 : 0xFFFFFFFF;
        }
        if (selected && CustomTheme.accentColor() != 0) {
            selectedColor = CustomTheme.accentColor();
        }
        tab.setTextColor(selected ? selectedColor
                : (dark ? 0xFFB0B0B0 : 0xFF333333));
        tab.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        try {
            TypedValue value = new TypedValue();
            tab.getContext().getTheme().resolveAttribute(
                    selected ? R.attr.retroTabSelectedBg : R.attr.retroTabBg, value, true);
            tab.setBackgroundResource(value.resourceId);
        } catch (Exception ignored) {
        }
    }

    public static void changelog(final Activity activity) {
        new AlertDialog.Builder(activity)
                .setTitle("更新日志 · OPB 1.4.6")
                .setMessage(R.string.changelog_1_4_6)
                .setPositiveButton("知道了", null)
                .show();
    }

    public static void about(final Activity activity) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.about)
                .setMessage(activity.getString(R.string.about_text))
                .setPositiveButton("知道了", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                })
                .show();
    }
}
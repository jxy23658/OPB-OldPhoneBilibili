package com.opb;

import android.os.Build;

/** Runtime feature split: Android 2.3 keeps the lightweight essentials. */
public final class Platform {
    private Platform() {
    }

    public static boolean isAdvanced() {
        return Build.VERSION.SDK_INT >= 14;
    }

    public static boolean isBasic() {
        return !isAdvanced();
    }

    public static String modeName() {
        return isAdvanced() ? "完整模式" : "基础模式";
    }
}

package com.opb;

import java.util.ArrayList;

/** Built-in OPB skins. */
public final class Skin {
    public final String id;
    public final String name;
    public final String desc;
    public final boolean dark;
    public final boolean flat;
    public final int bg;
    public final int panel;
    public final int text;
    public final int accent;
    public final int onAccent;

    public Skin(String id, String name, String desc, boolean dark, boolean flat,
                int bg, int panel, int text, int accent, int onAccent) {
        this.id = id;
        this.name = name;
        this.desc = desc;
        this.dark = dark;
        this.flat = flat;
        this.bg = bg;
        this.panel = panel;
        this.text = text;
        this.accent = accent;
        this.onAccent = onAccent;
    }

    public static ArrayList<Skin> builtins() {
        ArrayList<Skin> list = new ArrayList<Skin>();
        list.add(new Skin("skeuo_light", "拟物·白", "默认拟物化", false, false,
                0xFFD4D0C8, 0xFFFFFFFF, 0xFF000000, 0xFF000000, 0xFFFFFFFF));
        list.add(new Skin("skeuo_dark", "拟物·黑", "高对比夜间", true, false,
                0xFF000000, 0xFF181818, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000));
        list.add(new Skin("flat_light", "扁平·白", "轻量扁平", false, true,
                0xFFF5F5F5, 0xFFFFFFFF, 0xFF111111, 0xFF2196F3, 0xFFFFFFFF));
        list.add(new Skin("flat_dark", "扁平·黑", "暗色扁平", true, true,
                0xFF121212, 0xFF1F1F1F, 0xFFF5F5F5, 0xFF64B5F6, 0xFF000000));
        list.add(new Skin("bili_pink", "B站粉白", "粉色强调 + 白底", false, true,
                0xFFFFF7FA, 0xFFFFFFFF, 0xFF1A1A1A, 0xFFFB7299, 0xFFFFFFFF));
        return list;
    }

    public static Skin find(String id) {
        for (Skin s : builtins()) {
            if (s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }
}

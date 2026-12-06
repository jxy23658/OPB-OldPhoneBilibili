package com.opb;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;

/** Full-screen skin gallery: built-in plus local .opbs packages. */
public class SkinActivity extends Activity {
    private GridView grid;
    private TextView tabOfficial;
    private TextView tabLocal;
    private TextView hint;
    private int tab;
    private final ArrayList<Item> items = new ArrayList<Item>();
    private SkinAdapter adapter;

    private static final class Item {
        Skin skin;
        File file;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        RetroTheme.apply(this);
        super.onCreate(savedInstanceState);
        RetroTheme.applyOrientation(this);
        setContentView(R.layout.activity_skins);
        grid = (GridView) findViewById(R.id.skin_grid);
        tabOfficial = (TextView) findViewById(R.id.skin_tab_official);
        tabLocal = (TextView) findViewById(R.id.skin_tab_local);
        hint = (TextView) findViewById(R.id.skin_hint);
        findViewById(R.id.skin_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.skin_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        tabOfficial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tab = 0;
                load();
            }
        });
        tabLocal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tab = 1;
                load();
            }
        });
        adapter = new SkinAdapter();
        grid.setAdapter(adapter);
        load();
    }

    private void load() {
        items.clear();
        if (tab == 0) {
            for (Skin s : Skin.builtins()) {
                Item it = new Item();
                it.skin = s;
                items.add(it);
            }
            hint.setText("官方内置皮肤 · 点击立即应用");
        } else {
            for (File f : CustomTheme.listLocal(this)) {
                Item it = new Item();
                it.file = f;
                it.skin = localSkin(f);
                items.add(it);
            }
            if (items.isEmpty()) {
                hint.setText("本地还没有皮肤。把 .opbs 放到 Android/data/com.opb/files/themes/ 后点刷新");
            } else {
                hint.setText("本地皮肤 · 点击立即应用（.opbs / 兼容 .btheme）");
            }
            // Restore the currently active custom theme globals after peeking at files.
            CustomTheme.load(this);
        }
        styleTabs();
        adapter.notifyDataSetChanged();
    }

    private void styleTabs() {
        boolean official = tab == 0;
        int accent = RetroTheme.accentColor(this);
        int panel = RetroTheme.panelColor(this);
        tabOfficial.setBackgroundColor(official ? accent : panel);
        tabOfficial.setTextColor(official ? RetroTheme.onAccentColor(this)
                : RetroTheme.textColor(this));
        tabLocal.setBackgroundColor(official ? panel : accent);
        tabLocal.setTextColor(official ? RetroTheme.textColor(this)
                : RetroTheme.onAccentColor(this));
    }

    private Skin localSkin(File f) {
        CustomTheme.loadFile(this, f);
        String display = CustomTheme.name.length() > 0 ? CustomTheme.name : f.getName();
        int bg = CustomTheme.bgColor != 0 ? CustomTheme.bgColor : 0xFFF5F5F5;
        int accent = CustomTheme.accent != 0 ? CustomTheme.accent : 0xFF2196F3;
        boolean dark = CustomTheme.dark;
        int panel = dark ? 0xFF1F1F1F : 0xFFFFFFFF;
        int text = dark ? 0xFFF5F5F5 : 0xFF111111;
        return new Skin("local:" + f.getAbsolutePath(), display, "本地 .opbs",
                dark, true, bg, panel, text, accent, dark ? 0xFF000000 : 0xFFFFFFFF);
    }

    private void apply(Item item) {
        if (item.file != null) {
            if (!CustomTheme.installLocal(this, item.file)) {
                Ui.toast(this, "皮肤包解析失败");
                return;
            }
            Prefs.setDaySkin("custom");
            Prefs.setDayCustom(true);
        } else {
            Prefs.setSkinId(item.skin.id);
            Prefs.setDarkTheme(item.skin.dark);
            Prefs.setCustomTheme(false);
            if (!item.skin.dark) {
                Prefs.setDaySkin(item.skin.id);
                Prefs.setDayCustom(false);
            }
        }
        Ui.toast(this, "皮肤已应用");
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private final class SkinAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final Item item = items.get(position);
            final Skin skin = item.skin;
            LinearLayout card = new LinearLayout(SkinActivity.this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(5), dp(5), dp(5), dp(5));
            GradientDrawable cardBg = new GradientDrawable();
            cardBg.setColor(skin.panel);
            cardBg.setCornerRadius(dp(3));
            boolean selected = item.file == null
                    ? (!Prefs.isCustomTheme() && skin.id.equals(Prefs.getSkinId()))
                    : (Prefs.isCustomTheme());
            cardBg.setStroke(dp(selected ? 3 : 1), selected ? skin.accent : 0xFF888888);
            card.setBackgroundDrawable(cardBg);

            FrameLayout preview = new FrameLayout(SkinActivity.this);
            preview.setBackgroundColor(skin.bg);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(105));
            card.addView(preview, plp);

            View top = new View(SkinActivity.this);
            top.setBackgroundColor(skin.panel);
            FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, dp(24));
            preview.addView(top, tlp);

            TextView logo = new TextView(SkinActivity.this);
            logo.setText("OPB");
            logo.setTextColor(skin.text);
            logo.setTextSize(12);
            logo.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            llp.leftMargin = dp(8);
            llp.topMargin = dp(3);
            preview.addView(logo, llp);

            View accent = new View(SkinActivity.this);
            accent.setBackgroundColor(skin.accent);
            FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(
                    dp(54), dp(8));
            alp.leftMargin = dp(8);
            alp.topMargin = dp(48);
            preview.addView(accent, alp);

            View block = new View(SkinActivity.this);
            block.setBackgroundColor(skin.panel);
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    dp(76), dp(32));
            blp.leftMargin = dp(8);
            blp.topMargin = dp(64);
            preview.addView(block, blp);

            TextView name = new TextView(SkinActivity.this);
            name.setText(skin.name);
            name.setTextColor(skin.text);
            name.setTextSize(12);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(0, dp(5), 0, 0);
            card.addView(name);

            TextView desc = new TextView(SkinActivity.this);
            desc.setText(selected ? "当前使用" : skin.desc);
            desc.setTextColor(selected ? skin.accent : 0xFF888888);
            desc.setTextSize(9);
            desc.setSingleLine(true);
            card.addView(desc);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    apply(item);
                }
            });
            return card;
        }
    }

    private int dp(int value) {
        return Ui.dp(this, value);
    }
}
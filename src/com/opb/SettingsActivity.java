package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

/** Player and danmaku preferences. Values are persisted immediately. */
public class SettingsActivity extends Activity {
    private Spinner quality;
    private Spinner playSpeed;
    private Spinner size;
    private Spinner speed;
    private CheckBox danmaku;
    private SeekBar alpha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        RetroTheme.apply(this);
        super.onCreate(savedInstanceState);
        RetroTheme.applyOrientation(this);
        setContentView(R.layout.activity_settings);
        RetroTheme.tintBack(this);

        android.widget.CheckBox darkBox = (android.widget.CheckBox) findViewById(R.id.cb_dark_theme);
        darkBox.setChecked(Prefs.isDarkTheme());
        darkBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                RetroTheme.toggle(SettingsActivity.this);
            }
        });
        android.widget.CheckBox gridBox = (android.widget.CheckBox) findViewById(R.id.cb_grid_mode);
        gridBox.setChecked(Prefs.isGridMode());
        gridBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                Prefs.setGridMode(isChecked);
            }
        });
        android.widget.CheckBox pullBox = (android.widget.CheckBox) findViewById(R.id.cb_pull_refresh);
        pullBox.setChecked(Prefs.isPullRefresh());
        pullBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                Prefs.setPullRefresh(isChecked);
            }
        });
        android.widget.CheckBox themeBox = (android.widget.CheckBox) findViewById(R.id.cb_custom_theme);
        final android.widget.TextView themePath = (android.widget.TextView) findViewById(R.id.theme_path);
        CustomTheme.load(this);
        themeBox.setChecked(Prefs.isCustomTheme());
        themePath.setText(CustomTheme.describe(this));
        themeBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    if (!CustomTheme.load(SettingsActivity.this)) {
                        Ui.toast(SettingsActivity.this, R.string.custom_theme_missing);
                        buttonView.setChecked(false);
                        return;
                    }
                    Prefs.setCustomTheme(true);
                    Ui.toast(SettingsActivity.this, R.string.custom_theme_loaded);
                } else {
                    Prefs.setCustomTheme(false);
                }
                themePath.setText(CustomTheme.describe(SettingsActivity.this));
            }
        });
        findViewById(R.id.btn_theme_reload).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean ok = CustomTheme.load(SettingsActivity.this);
                themePath.setText(CustomTheme.describe(SettingsActivity.this));
                Ui.toast(SettingsActivity.this,
                        ok ? R.string.custom_theme_loaded : R.string.custom_theme_missing);
            }
        });
        android.widget.CheckBox tapPause = (android.widget.CheckBox) findViewById(R.id.cb_tap_pause);
        tapPause.setChecked(Prefs.tapPause());
        tapPause.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                Prefs.setTapPause(isChecked);
            }
        });
        android.widget.CheckBox autoUpdate = (android.widget.CheckBox) findViewById(R.id.cb_auto_update);
        autoUpdate.setChecked(Prefs.autoUpdate());
        autoUpdate.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                Prefs.setAutoUpdate(isChecked);
            }
        });
        findViewById(R.id.btn_skins).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SettingsActivity.this, SkinActivity.class));
            }
        });
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        quality = (Spinner) findViewById(R.id.sp_quality);
        playSpeed = (Spinner) findViewById(R.id.sp_play_speed);
        size = (Spinner) findViewById(R.id.sp_size);
        speed = (Spinner) findViewById(R.id.sp_speed);
        danmaku = (CheckBox) findViewById(R.id.cb_danmaku);
        alpha = (SeekBar) findViewById(R.id.sb_alpha);

        quality.setAdapter(new DarkAdapter(new String[]{"360P 流畅（推荐）", "720P 高清（实验）"}));
        quality.setSelection(Prefs.getQuality() == Prefs.QN_720 ? 1 : 0);
        quality.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setQuality(position == 1 ? Prefs.QN_720 : Prefs.QN_360);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        final float[] speedValues = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
        playSpeed.setAdapter(new DarkAdapter(new String[]{"0.5x", "0.75x", "1.0x 正常",
                "1.25x", "1.5x", "2.0x"}));
        int speedIndex = 2;
        for (int i = 0; i < speedValues.length; i++) {
            if (Math.abs(speedValues[i] - Prefs.getPlaybackSpeed()) < 0.01f) {
                speedIndex = i;
            }
        }
        playSpeed.setSelection(speedIndex);
        playSpeed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setPlaybackSpeed(speedValues[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        size.setAdapter(new DarkAdapter(new String[]{"小（14sp）", "标准（16sp）", "大（18sp）", "特大（20sp）"}));
        int[] sizes = {14, 16, 18, 20};
        int sizeIndex = 1;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == Prefs.getDanmakuSize()) {
                sizeIndex = i;
            }
        }
        size.setSelection(sizeIndex);
        size.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int[] values = {14, 16, 18, 20};
                Prefs.setDanmakuSize(values[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        speed.setAdapter(new DarkAdapter(new String[]{"慢", "标准", "快"}));
        speed.setSelection(Prefs.getDanmakuSpeed());
        speed.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Prefs.setDanmakuSpeed(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        danmaku.setChecked(Prefs.isDanmakuOn());
        danmaku.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                Prefs.setDanmakuOn(isChecked);
            }
        });

        alpha.setMax(100);
        alpha.setProgress(Prefs.getDanmakuAlpha() * 100 / 255);
        alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                Prefs.setDanmakuAlpha(progress * 255 / 100);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        bindCheck(R.id.cb_login_notice, Prefs.showLoginNotice(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setShowLoginNotice(value);
            }
        });
        bindCheck(R.id.cb_comments, Prefs.commentsEnabled(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setCommentsEnabled(value);
            }
        });
        bindCheck(R.id.cb_regions, Prefs.regionsEnabled(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setRegionsEnabled(value);
            }
        });
        bindCheck(R.id.cb_cloud_history, Prefs.cloudHistory(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setCloudHistory(value);
            }
        });
        bindCheck(R.id.cb_gestures, Prefs.gesturesEnabled(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setGesturesEnabled(value);
            }
        });
        bindCheck(R.id.cb_long_press, Prefs.longPressSpeed(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setLongPressSpeed(value);
            }
        });
        bindCheck(R.id.cb_low_performance, Prefs.lowPerformance(), new BoolSetter() {
            @Override
            public void set(boolean value) {
                Prefs.setLowPerformance(value);
            }
        });

        applyPlatformMode();

        findViewById(R.id.btn_clear_history).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("清空历史")
                        .setMessage("确定要清空本机的观看历史吗？")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("清空", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                Prefs.clearHistory();
                                Ui.toast(SettingsActivity.this, R.string.history_cleared);
                            }
                        }).show();
            }
        });
        findViewById(R.id.btn_changelog).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.changelog(SettingsActivity.this);
            }
        });
        findViewById(R.id.btn_about).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.about(SettingsActivity.this);
            }
        });
    }

    private void applyPlatformMode() {
        boolean advanced = Platform.isAdvanced();
        TextView note = (TextView) findViewById(R.id.settings_mode_note);
        note.setText(advanced
                ? "当前：Android 4+ 完整模式。评论、分区、用户主页、三连、云端历史、收藏夹均可用。"
                : "当前：Android 2.3 基础模式。只保留播放、弹幕、登录、点赞、投币；评论、分区、用户主页、三连、收藏夹、云端历史等高级功能在 Android 4+ 开放。");
        int advancedVisibility = advanced ? View.VISIBLE : View.GONE;
        findViewById(R.id.cb_grid_mode).setVisibility(advancedVisibility);
        findViewById(R.id.play_speed_label).setVisibility(advancedVisibility);
        findViewById(R.id.sp_play_speed).setVisibility(advancedVisibility);
        findViewById(R.id.features_header).setVisibility(advancedVisibility);
        findViewById(R.id.features_group).setVisibility(advancedVisibility);
    }

    private interface BoolSetter {
        void set(boolean value);
    }

    private void bindCheck(int id, boolean checked, final BoolSetter setter) {
        CheckBox box = (CheckBox) findViewById(id);
        box.setChecked(checked);
        box.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                setter.set(isChecked);
            }
        });
    }

    private final class DarkAdapter extends ArrayAdapter<String> {
        DarkAdapter(String[] values) {
            super(SettingsActivity.this, android.R.layout.simple_spinner_item, values);
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        }

        @Override
        public View getView(int position, View convertView, android.view.ViewGroup parent) {
            TextView tv = (TextView) super.getView(position, convertView, parent);
            tv.setTextColor(RetroTheme.textColor(SettingsActivity.this));
            tv.setTextSize(14);
            return tv;
        }

        @Override
        public View getDropDownView(int position, View convertView, android.view.ViewGroup parent) {
            TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
            tv.setBackgroundColor(0xFFFFFFFF);
            tv.setTextColor(0xFF111111);
            tv.setTextSize(14);
            return tv;
        }
    }
}
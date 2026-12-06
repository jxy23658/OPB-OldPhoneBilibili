package com.opb.player;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import com.opb.Platform;

import com.opb.Prefs;
import com.opb.R;
import com.opb.Ui;
import com.opb.api.BiliApi;
import com.opb.api.Http;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fullscreen player with a localhost relay, danmaku overlay and simple controls. */
public class PlayerActivity extends Activity implements SurfaceHolder.Callback {
    private static final String TAG = "Player";

    private AspectRatioSurfaceView surfaceView;
    private SurfaceHolder holder;
    private boolean holderReady;
    private DanmakuView danmaku;
    private ProgressBar loading;
    private TextView statusText;
    private TextView titleView;
    private TextView timeView;
    private TextView btnQuality;
    private TextView btnDanmaku;
    private TextView btnSpeed;
    private TextView btnPages;
    private TextView btnRetry;
    private TextView gestureHint;
    private View centerStatus;
    private View topControls;
    private View bottomControls;
    private ImageButton btnPlay;
    private SeekBar seek;

    private MediaPlayer player;
    private LocalProxy proxy;
    private DanmakuLoader dmLoader;
    private final Handler handler = new Handler();

    private String bvid;
    private long aid;
    private long cid;
    private int durationSec;
    private String baseTitle = "";
    private String partTitle = "";
    private long[] pageCids;
    private String[] pageParts;
    private int[] pageNumbers;
    private int[] pageDurations;
    private int currentPage;
    private int quality;
    private boolean prepared;
    private boolean playing;
    private boolean dragging;
    private boolean completed;
    private int lastPosition;
    private int retryStartMs;
    private int pendingSeekMs;
    private long startMs;
    private String externalUrl;
    private float currentSpeed = 1.0f;
    private float speedBeforeLongPress = 1.0f;
    private AudioManager audioManager;
    private int maxVolume;
    private int startVolume;
    private float startBrightness;
    private float downX;
    private float downY;
    private int gestureMode;
    private int gestureStartPos;
    private int gestureTargetPos;
    private boolean gestureLongPress;
    private final Handler gestureHandler = new Handler();
    private int lastReportSec;
    private long lastReportAt;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (player != null && prepared) {
                try {
                    int pos = player.getCurrentPosition();
                    lastPosition = pos;
                    if (!dragging) {
                        seek.setProgress(pos);
                        timeView.setText(Ui.formatTime(pos) + " / "
                                + Ui.formatTime(player.getDuration()));
                    }
                    maybeReportProgress(pos / 1000, false);
                } catch (Exception ignored) {
                }
            }
            handler.postDelayed(this, 500L);
        }
    };

    private final Runnable hideControls = new Runnable() {
        @Override
        public void run() {
            if (playing) {
                topControls.setVisibility(View.GONE);
                bottomControls.setVisibility(View.GONE);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.opb.RetroTheme.applyOrientation(this);
        Http.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideNavigationBar();
        setContentView(R.layout.activity_player);

        bvid = getIntent().getStringExtra("bvid");
        aid = getIntent().getLongExtra("aid", 0);
        cid = getIntent().getLongExtra("cid", 0);
        durationSec = getIntent().getIntExtra("duration", 0);
        startMs = getIntent().getLongExtra("startMs", 0L);
        String title = getIntent().getStringExtra("title");
        String part = getIntent().getStringExtra("part");
        baseTitle = title == null ? "" : title;
        partTitle = part == null ? "" : part;
        pageCids = getIntent().getLongArrayExtra("pageCids");
        pageParts = getIntent().getStringArrayExtra("pageParts");
        pageNumbers = getIntent().getIntArrayExtra("pageNumbers");
        pageDurations = getIntent().getIntArrayExtra("pageDurations");
        currentPage = getIntent().getIntExtra("pageIndex", 0);
        if (pageCids != null && pageCids.length > 0
                && currentPage >= 0 && currentPage < pageCids.length) {
            cid = pageCids[currentPage];
            if (pageParts != null && currentPage < pageParts.length
                    && !TextUtils.isEmpty(pageParts[currentPage])) {
                partTitle = pageParts[currentPage];
            }
            if (pageDurations != null && currentPage < pageDurations.length) {
                durationSec = pageDurations[currentPage];
            }
        }
        if (TextUtils.isEmpty(bvid) || cid == 0) {
            finish();
            return;
        }
        quality = Prefs.getQuality();

        surfaceView = (AspectRatioSurfaceView) findViewById(R.id.surface);
        holder = surfaceView.getHolder();
        holder.addCallback(this);
        holder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);
        danmaku = (DanmakuView) findViewById(R.id.danmaku);
        loading = (ProgressBar) findViewById(R.id.loading);
        statusText = (TextView) findViewById(R.id.status_text);
        titleView = (TextView) findViewById(R.id.player_title);
        timeView = (TextView) findViewById(R.id.player_time);
        btnQuality = (TextView) findViewById(R.id.btn_quality);
        btnDanmaku = (TextView) findViewById(R.id.btn_danmaku);
        btnSpeed = (TextView) findViewById(R.id.btn_speed);
        btnPages = (TextView) findViewById(R.id.btn_pages);
        btnRetry = (TextView) findViewById(R.id.btn_retry);
        gestureHint = (TextView) findViewById(R.id.gesture_hint);
        centerStatus = findViewById(R.id.center_status);
        topControls = findViewById(R.id.top_controls);
        bottomControls = findViewById(R.id.bottom_controls);
        btnPlay = (ImageButton) findViewById(R.id.btn_play);
        seek = (SeekBar) findViewById(R.id.seek);

        updateTitle();
        if (pageCids != null && pageCids.length > 1) {
            btnPages.setVisibility(View.VISIBLE);
        }
        btnQuality.setText(quality == Prefs.QN_720 ? "720P" : "360P");
        btnDanmaku.setText(Prefs.isDanmakuOn() ? R.string.danmaku_on : R.string.danmaku_off);
        currentSpeed = Prefs.getPlaybackSpeed();
        if (currentSpeed <= 0f) {
            currentSpeed = 1.0f;
        }
        if (Platform.isBasic()) {
            currentSpeed = 1.0f;
            btnSpeed.setVisibility(View.GONE);
            gestureHint.setVisibility(View.GONE);
        }
        btnSpeed.setText(formatSpeed(currentSpeed));
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        maxVolume = audioManager == null ? 15 : audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePlay();
            }
        });
        btnQuality.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseQuality();
            }
        });
        btnSpeed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseSpeed();
            }
        });
        btnPages.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPagesDialog();
            }
        });
        btnDanmaku.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleDanmaku();
            }
        });
        btnRetry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startPlay(retryStartMs, quality);
            }
        });
        View.OnClickListener toggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleScreenTap();
            }
        };
        findViewById(R.id.player_root).setOnClickListener(toggle);
        surfaceView.setOnClickListener(toggle);
        danmaku.setOnTouchListener(new GestureListener());

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    timeView.setText(Ui.formatTime(progress) + " / "
                            + (player == null ? "00:00" : Ui.formatTime(player.getDuration())));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                dragging = true;
                handler.removeCallbacks(hideControls);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                dragging = false;
                int pos = seekBar.getProgress();
                if (player != null && prepared) {
                    try {
                        player.seekTo(pos);
                    } catch (Exception ignored) {
                    }
                    danmaku.resetTo(pos);
                    if (currentSpeed != 1.0f) {
                        applySpeed(currentSpeed, true);
                    }
                }
                showControls();
            }
        });

        danmaku.setPositionProvider(new DanmakuView.PositionProvider() {
            @Override
            public long getPositionMs() {
                if (player != null && prepared) {
                    try {
                        return player.getCurrentPosition();
                    } catch (Exception ignored) {
                    }
                }
                return 0;
            }
        });
        danmaku.setLowPerformance(Platform.isBasic() || Prefs.lowPerformance());
        danmaku.setConfig(Prefs.getDanmakuSize(), Prefs.getDanmakuAlpha(),
                Prefs.getDanmakuSpeed());
        danmaku.setDanmakuOn(Prefs.isDanmakuOn());

        showCenter("正在解析视频…", false);
        startPlay(startMs, quality);
        startDanmaku();
        handler.post(progressTicker);
    }

    private void updateTitle() {
        String shown = baseTitle;
        if (!TextUtils.isEmpty(partTitle) && !partTitle.equals(baseTitle)) {
            shown = shown + " · " + partTitle;
        }
        if (titleView != null) {
            titleView.setText(shown);
        }
    }

    private void showPagesDialog() {
        if (pageCids == null || pageCids.length <= 1) {
            return;
        }
        final String[] items = new String[pageCids.length];
        for (int i = 0; i < items.length; i++) {
            int number = pageNumbers != null && i < pageNumbers.length
                    ? pageNumbers[i] : i + 1;
            String part = pageParts != null && i < pageParts.length ? pageParts[i] : "";
            items[i] = "P" + number + "   " + part;
        }
        new AlertDialog.Builder(this)
                .setTitle("选集")
                .setSingleChoiceItems(items, currentPage, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        switchPage(which);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void switchPage(int index) {
        if (pageCids == null || index < 0 || index >= pageCids.length || index == currentPage) {
            return;
        }
        if (prepared) {
            maybeReportProgress(lastPosition / 1000, true);
        }
        currentPage = index;
        cid = pageCids[index];
        if (pageParts != null && index < pageParts.length && !TextUtils.isEmpty(pageParts[index])) {
            partTitle = pageParts[index];
        } else {
            partTitle = "";
        }
        if (pageDurations != null && index < pageDurations.length) {
            durationSec = pageDurations[index];
        } else {
            durationSec = 0;
        }
        startMs = 0L;
        updateTitle();
        if (dmLoader != null) {
            dmLoader.stop();
            dmLoader = null;
        }
        danmaku.setComments(new ArrayList<DanmakuItem>());
        startPlay(0, quality);
        startDanmaku();
    }

    private void hideNavigationBar() {
        if (Build.VERSION.SDK_INT >= 14) {
            int flags = 0x00000002 | 0x00000004;
            if (Build.VERSION.SDK_INT >= 19) {
                flags |= 0x00001000;
            }
            try {
                java.lang.reflect.Method method = View.class.getMethod(
                        "setSystemUiVisibility", int.class);
                method.invoke(getWindow().getDecorView(), flags);
            } catch (Exception ignored) {
            }
        }
    }

    private void startDanmaku() {
        dmLoader = new DanmakuLoader(aid, cid, durationSec, new DanmakuLoader.Callback() {
            @Override
            public void onBatch(final List<DanmakuItem> items) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            danmaku.addComments(items);
                        }
                    }
                });
            }

            @Override
            public void onDone(final int total) {
                Log.i(TAG, "danmaku done " + total);
            }
        });
        dmLoader.start();
    }

    private void startPlay(final long startMs, final int qn) {
        releasePlayer();
        completed = false;
        retryStartMs = (int) startMs;
        pendingSeekMs = (int) startMs;
        showCenter("正在解析视频…", false);
        final String fBvid = bvid;
        final long fAid = aid;
        final long fCid = cid;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final BiliApi.PlayInfo info = BiliApi.playUrl(fBvid, fAid, fCid, qn);
                    final ArrayList<String> urls = new ArrayList<String>();
                    urls.add(toHttp(info.url));
                    for (String b : info.backups) {
                        if (b != null && b.length() > 0) {
                            urls.add(toHttp(b));
                        }
                    }
                    final LocalProxy p = new LocalProxy(urls);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                p.stop();
                                return;
                            }
                            proxy = p;
                            externalUrl = urls.get(0);
                            if (info.quality != qn) {
                                quality = info.quality;
                                btnQuality.setText(quality == Prefs.QN_720 ? "720P" : "360P");
                                Ui.toast(PlayerActivity.this, "当前账号可用清晰度已自动调整");
                            } else {
                                quality = qn;
                            }
                            initPlayer();
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "playurl failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing()) {
                                if (quality == Prefs.QN_720) {
                                    quality = Prefs.QN_360;
                                    Prefs.setQuality(Prefs.QN_360);
                                    btnQuality.setText("360P");
                                    showError("720P 解析失败，已自动回到 360P。\n" + shortMessage(e));
                                } else {
                                    showError("视频解析失败：" + shortMessage(e));
                                }
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private String shortMessage(Exception e) {
        String m = e.getMessage();
        if (m == null) {
            return "网络错误";
        }
        if (m.contains("412") || m.contains("-412")) {
            String hint;
            if (Prefs.getBuvid3().length() == 0) {
                hint = "设备指纹（buvid）没有获取成功，请换 Wi-Fi/移动网络后重试。";
            } else if (!Prefs.isLoggedIn()) {
                hint = "请先在首页登录 B 站账号，再回来重试；也可以换一个视频/网络。";
            } else {
                hint = "当前网络 IP 可能被 B 站风控，请换网络或稍后重试。";
            }
            return "B站风控拦截（412）\n" + hint;
        }
        if (m.contains("403")) {
            return "B站拒绝访问（403），请先登录或换网络后重试。";
        }
        return m.length() > 100 ? m.substring(0, 100) : m;
    }

    private void initPlayer() {
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            if (holderReady) {
                player.setDisplay(holder);
            }
            player.setDataSource(proxy.getUrl());
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    prepared = true;
                    try {
                        int dur = mp.getDuration();
                        seek.setMax(Math.max(1, dur));
                        timeView.setText("00:00 / " + Ui.formatTime(dur));
                        int pos = pendingSeekMs;
                        if (pos < 0 || pos >= dur) {
                            pos = 0;
                        }
                        if (pos > 0) {
                            mp.seekTo(pos);
                        }
                        danmaku.resetTo(pos);
                        lastPosition = pos;
                        surfaceView.setVideoSize(mp.getVideoWidth(), mp.getVideoHeight());
                        mp.start();
                        playing = true;
                        completed = false;
                        btnPlay.setImageResource(R.drawable.ic_pause);
                        hideCenter();
                        danmaku.start();
                        showControls();
                        if (currentSpeed != 1.0f && !applySpeed(currentSpeed, false)) {
                            currentSpeed = 1.0f;
                            Prefs.setPlaybackSpeed(1.0f);
                            btnSpeed.setText(formatSpeed(1.0f));
                            Ui.toast(PlayerActivity.this, R.string.speed_unsupported);
                        }
                        Log.i(TAG, "started " + mp.getVideoWidth() + "x" + mp.getVideoHeight()
                                + " dur=" + dur);
                    } catch (Exception e) {
                        Log.w(TAG, "start failed", e);
                        showError("播放启动失败");
                    }
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    playing = false;
                    completed = true;
                    btnPlay.setImageResource(R.drawable.ic_play);
                    danmaku.pause();
                    retryStartMs = 0;
                    showCenter("播放结束", true);
                    btnRetry.setText(R.string.replay);
                    showControls();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    Log.w(TAG, "media error " + what + "/" + extra);
                    playing = false;
                    prepared = false;
                    btnPlay.setImageResource(R.drawable.ic_play);
                    danmaku.pause();
                    retryStartMs = lastPosition;
                    String msg = getString(R.string.play_error) + "（" + what + " / " + extra + "）";
                    if (extra == -110 || extra == -1004) {
                        msg = msg + "\n" + getString(R.string.codec_hint);
                    }
                    showCenter(msg, true);
                    btnRetry.setText(R.string.retry);
                    return true;
                }
            });
            player.setOnBufferingUpdateListener(new MediaPlayer.OnBufferingUpdateListener() {
                @Override
                public void onBufferingUpdate(MediaPlayer mp, int percent) {
                    if (seek.getMax() > 0) {
                        seek.setSecondaryProgress(seek.getMax() * percent / 100);
                    }
                }
            });
            player.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer mp, int width, int height) {
                    surfaceView.setVideoSize(width, height);
                }
            });
            player.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer mp, int what, int extra) {
                    if (what == 701) {
                        statusText.setText(R.string.buffer);
                        loading.setVisibility(View.VISIBLE);
                        centerStatus.setVisibility(View.VISIBLE);
                    } else if (what == 702) {
                        hideCenter();
                    }
                    return false;
                }
            });
            player.prepareAsync();
        } catch (Exception e) {
            Log.w(TAG, "initPlayer failed", e);
            showError("无法打开视频流");
        }
    }

    private void releasePlayer() {
        prepared = false;
        playing = false;
        try {
            if (player != null) {
                try {
                    player.stop();
                } catch (Exception ignored) {
                }
                player.reset();
                player.release();
            }
        } catch (Exception ignored) {
        }
        player = null;
        if (proxy != null) {
            proxy.stop();
            proxy = null;
        }
        if (danmaku != null) {
            danmaku.pause();
        }
    }

    private void handleScreenTap() {
        if (Prefs.tapPause()) {
            togglePlay();
            showControls();
        } else {
            toggleControls();
        }
    }

    private void togglePlay() {
        if (player == null || !prepared) {
            return;
        }
        if (playing) {
            player.pause();
            playing = false;
            btnPlay.setImageResource(R.drawable.ic_play);
            danmaku.pause();
            showControls();
        } else {
            if (completed) {
                try {
                    player.seekTo(0);
                } catch (Exception ignored) {
                }
                danmaku.resetTo(0);
                completed = false;
                hideCenter();
            }
            player.start();
            playing = true;
            btnPlay.setImageResource(R.drawable.ic_pause);
            danmaku.start();
            if (currentSpeed != 1.0f && !applySpeed(currentSpeed, true)) {
                currentSpeed = 1.0f;
                Prefs.setPlaybackSpeed(1.0f);
                btnSpeed.setText(formatSpeed(1.0f));
                Ui.toast(this, R.string.speed_unsupported);
            }
            showControls();
        }
    }

    private void chooseSpeed() {
        if (Platform.isBasic()) {
            Ui.toast(this, "Android 2.3 基础模式不提供倍速");
            return;
        }
        final float[] speeds = new float[]{0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
        final String[] items = new String[]{"0.5x 慢速", "0.75x", "1.0x 正常",
                "1.25x", "1.5x", "2.0x 快速"};
        int checked = 2;
        for (int i = 0; i < speeds.length; i++) {
            if (Math.abs(speeds[i] - currentSpeed) < 0.01f) {
                checked = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.speed_menu)
                .setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        setSpeed(speeds[which], true);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void setSpeed(float speed, boolean save) {
        if (speed <= 0f) {
            return;
        }
        if (player == null || !prepared || !playing) {
            currentSpeed = speed;
            if (save) {
                Prefs.setPlaybackSpeed(speed);
            }
            btnSpeed.setText(formatSpeed(speed));
            return;
        }
        if (!applySpeed(speed, false)) {
            currentSpeed = 1.0f;
            Prefs.setPlaybackSpeed(1.0f);
            btnSpeed.setText(formatSpeed(1.0f));
            Ui.toast(this, R.string.speed_unsupported);
            return;
        }
        currentSpeed = speed;
        if (save) {
            Prefs.setPlaybackSpeed(speed);
        }
        btnSpeed.setText(formatSpeed(speed));
    }

    /** Tries the public PlaybackParams API (23+) and the old hidden setSpeed method. */
    private boolean applySpeed(float speed, boolean quiet) {
        if (player == null) {
            return false;
        }
        try {
            Class<?> paramsClass = Class.forName("android.media.PlaybackParams");
            Object params = paramsClass.newInstance();
            paramsClass.getMethod("setSpeed", float.class).invoke(params, speed);
            try {
                paramsClass.getMethod("setPitch", float.class).invoke(params, 1.0f);
            } catch (Exception ignored) {
            }
            MediaPlayer.class.getMethod("setPlaybackParams", paramsClass).invoke(player, params);
            return true;
        } catch (Throwable ignored) {
        }
        try {
            MediaPlayer.class.getMethod("setSpeed", float.class).invoke(player, speed);
            return true;
        } catch (Throwable ignored) {
        }
        if (!quiet) {
            Log.i(TAG, "speed not supported");
        }
        return false;
    }

    private String formatSpeed(float speed) {
        String s = String.format(Locale.US, "%.2f", speed);
        while (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.endsWith(".")) {
            s = s + "0";
        }
        return s + "x";
    }

    private static final int GESTURE_NONE = 0;
    private static final int GESTURE_BRIGHTNESS = 1;
    private static final int GESTURE_VOLUME = 2;
    private static final int GESTURE_SEEK = 3;

    private final Runnable hideGestureRunnable = new Runnable() {
        @Override
        public void run() {
            gestureHint.setVisibility(View.GONE);
        }
    };

    private final class GestureListener implements View.OnTouchListener {
        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (Platform.isBasic()) {
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    toggleControls();
                }
                return true;
            }
            int action = event.getAction();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                gestureMode = GESTURE_NONE;
                gestureLongPress = false;
                startBrightness = getWindow().getAttributes().screenBrightness;
                if (startBrightness < 0f) {
                    startBrightness = 0.5f;
                }
                startVolume = audioManager == null ? 0
                        : audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                gestureStartPos = 0;
                gestureTargetPos = 0;
                if (player != null && prepared) {
                    try {
                        gestureStartPos = player.getCurrentPosition();
                        gestureTargetPos = gestureStartPos;
                    } catch (Exception ignored) {
                    }
                }
                if (Prefs.gesturesEnabled() && Prefs.longPressSpeed()
                        && player != null && prepared && playing && currentSpeed != 2.0f) {
                    gestureHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (gestureMode == GESTURE_NONE && !gestureLongPress
                                    && player != null && playing) {
                                speedBeforeLongPress = currentSpeed;
                                if (applySpeed(2.0f, true)) {
                                    gestureLongPress = true;
                                    currentSpeed = 2.0f;
                                    btnSpeed.setText(formatSpeed(2.0f));
                                    showGesture("2.0x 倍速中");
                                }
                            }
                        }
                    }, 520L);
                }
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                if (!Prefs.gesturesEnabled() || gestureLongPress) {
                    return true;
                }
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                int threshold = Ui.dp(PlayerActivity.this, 16);
                if (gestureMode == GESTURE_NONE) {
                    if (Math.abs(dy) > threshold && Math.abs(dy) > Math.abs(dx)) {
                        gestureMode = downX > v.getWidth() / 2f
                                ? GESTURE_VOLUME : GESTURE_BRIGHTNESS;
                        gestureHandler.removeCallbacksAndMessages(null);
                    } else if (Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy)) {
                        gestureMode = GESTURE_SEEK;
                        gestureHandler.removeCallbacksAndMessages(null);
                    }
                }
                if (gestureMode == GESTURE_SEEK) {
                    dragging = true;
                }
                if (gestureMode == GESTURE_BRIGHTNESS) {
                    float value = startBrightness + (downY - event.getY()) / Math.max(1f, v.getHeight());
                    value = Math.max(0.05f, Math.min(1f, value));
                    WindowManager.LayoutParams lp = getWindow().getAttributes();
                    lp.screenBrightness = value;
                    getWindow().setAttributes(lp);
                    showGesture(getString(R.string.gesture_brightness) + " "
                            + (int) (value * 100f) + "%");
                } else if (gestureMode == GESTURE_VOLUME) {
                    int value = startVolume + Math.round((downY - event.getY())
                            / Math.max(1f, v.getHeight()) * maxVolume);
                    value = Math.max(0, Math.min(maxVolume, value));
                    if (audioManager != null) {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0);
                    }
                    showGesture(getString(R.string.gesture_volume) + " "
                            + (maxVolume <= 0 ? 0 : value * 100 / maxVolume) + "%");
                } else if (gestureMode == GESTURE_SEEK && player != null && prepared) {
                    int dur = 1;
                    try {
                        dur = Math.max(1, player.getDuration());
                    } catch (Exception ignored) {
                    }
                    int delta = (int) ((event.getX() - downX) / Math.max(1f, v.getWidth()) * dur);
                    int target = Math.max(0, Math.min(dur, gestureStartPos + delta));
                    gestureTargetPos = target;
                    seek.setProgress(target);
                    timeView.setText(Ui.formatTime(target) + " / " + Ui.formatTime(dur));
                    showGesture(getString(R.string.gesture_seek) + " " + Ui.formatTime(target));
                }
                return true;
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                gestureHandler.removeCallbacksAndMessages(null);
                if (gestureLongPress) {
                    gestureLongPress = false;
                    dragging = false;
                    currentSpeed = speedBeforeLongPress;
                    applySpeed(currentSpeed, true);
                    btnSpeed.setText(formatSpeed(currentSpeed));
                    hideGesture();
                    return true;
                }
                if (gestureMode == GESTURE_SEEK && player != null && prepared) {
                    try {
                        player.seekTo(gestureTargetPos);
                    } catch (Exception ignored) {
                    }
                    danmaku.resetTo(gestureTargetPos);
                    applySpeed(currentSpeed, true);
                    showControls();
                    dragging = false;
                    gestureHandler.postDelayed(hideGestureRunnable, 700L);
                } else if (gestureMode == GESTURE_BRIGHTNESS || gestureMode == GESTURE_VOLUME) {
                    gestureHandler.postDelayed(hideGestureRunnable, 800L);
                } else {
                    handleScreenTap();
                }
                dragging = false;
                gestureMode = GESTURE_NONE;
                return true;
            }
            return true;
        }
    }

    private void showGesture(String text) {
        gestureHandler.removeCallbacks(hideGestureRunnable);
        gestureHint.setText(text);
        gestureHint.setVisibility(View.VISIBLE);
    }

    private void hideGesture() {
        gestureHandler.removeCallbacks(hideGestureRunnable);
        gestureHint.setVisibility(View.GONE);
    }

    private void maybeReportProgress(int seconds, boolean force) {
        if (Platform.isBasic()) {
            return;
        }
        if (!Prefs.isLoggedIn() || seconds < 3) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!force && (now - lastReportAt < 30000L
                || Math.abs(seconds - lastReportSec) < 5)) {
            return;
        }
        if (force && Math.abs(seconds - lastReportSec) < 3) {
            return;
        }
        lastReportSec = seconds;
        lastReportAt = now;
        final long fAid = aid;
        final long fCid = cid;
        final int fSec = seconds;
        new Thread(new Runnable() {
            @Override
            public void run() {
                BiliApi.reportHistory(fAid, fCid, fSec);
            }
        }).start();
    }

    private void toggleDanmaku() {
        boolean on = !Prefs.isDanmakuOn();
        Prefs.setDanmakuOn(on);
        danmaku.setDanmakuOn(on);
        btnDanmaku.setText(on ? R.string.danmaku_on : R.string.danmaku_off);
    }

    private void chooseQuality() {
        final String[] items = new String[]{getString(R.string.quality_360),
                getString(R.string.quality_720)};
        int checked = quality == Prefs.QN_720 ? 1 : 0;
        new AlertDialog.Builder(this)
                .setTitle("清晰度")
                .setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        int qn = which == 1 ? Prefs.QN_720 : Prefs.QN_360;
                        int pos = 0;
                        if (player != null && prepared) {
                            try {
                                pos = player.getCurrentPosition();
                            } catch (Exception ignored) {
                            }
                        }
                        Prefs.setQuality(qn);
                        quality = qn;
                        btnQuality.setText(qn == Prefs.QN_720 ? "720P" : "360P");
                        Ui.toast(PlayerActivity.this,
                                qn == Prefs.QN_720 ? "正在切换 720P…" : "正在切换 360P…");
                        startPlay(pos, qn);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showCenter(String msg, boolean retry) {
        centerStatus.setVisibility(View.VISIBLE);
        loading.setVisibility(retry ? View.GONE : View.VISIBLE);
        statusText.setText(msg);
        btnRetry.setVisibility(retry ? View.VISIBLE : View.GONE);
        btnRetry.setText(R.string.retry);
    }

    private void hideCenter() {
        centerStatus.setVisibility(View.GONE);
    }

    private void showError(String msg) {
        retryStartMs = lastPosition;
        showCenter(msg, true);
        btnPlay.setImageResource(R.drawable.ic_play);
    }

    private void showControls() {
        topControls.setVisibility(View.VISIBLE);
        bottomControls.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideControls);
        if (playing) {
            handler.postDelayed(hideControls, 4200L);
        }
    }

    private void toggleControls() {
        if (bottomControls.getVisibility() == View.VISIBLE) {
            topControls.setVisibility(View.GONE);
            bottomControls.setVisibility(View.GONE);
            handler.removeCallbacks(hideControls);
        } else {
            showControls();
        }
    }

    private String toHttp(String url) {
        if (url == null) {
            return "";
        }
        if (url.startsWith("https://")) {
            return "http://" + url.substring(8);
        }
        return url;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideNavigationBar();
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        holderReady = true;
        if (player != null) {
            try {
                player.setDisplay(holder);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        holderReady = false;
        if (player != null) {
            try {
                player.setDisplay(null);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "用外部播放器打开");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            openExternal();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openExternal() {
        if (externalUrl == null || externalUrl.length() == 0) {
            Ui.toast(this, "视频地址还没有准备好");
            return;
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse(externalUrl), "video/mp4");
            startActivity(Intent.createChooser(i, "选择播放器"));
        } catch (ActivityNotFoundException e) {
            Ui.toast(this, "没有找到可用的外部播放器");
        } catch (Exception e) {
            Ui.toast(this, "无法打开外部播放器");
        }
    }

    @Override
    protected void onPause() {
        gestureHandler.removeCallbacksAndMessages(null);
        if (gestureLongPress) {
            gestureLongPress = false;
            currentSpeed = speedBeforeLongPress;
            applySpeed(currentSpeed, true);
            btnSpeed.setText(formatSpeed(currentSpeed));
        }
        hideGesture();
        if (player != null && playing) {
            try {
                player.pause();
            } catch (Exception ignored) {
            }
            maybeReportProgress(lastPosition / 1000, true);
            playing = false;
            btnPlay.setImageResource(R.drawable.ic_play);
            danmaku.pause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        gestureHandler.removeCallbacksAndMessages(null);
        if (dmLoader != null) {
            dmLoader.stop();
        }
        if (danmaku != null) {
            danmaku.stop();
        }
        releasePlayer();
        super.onDestroy();
    }
}
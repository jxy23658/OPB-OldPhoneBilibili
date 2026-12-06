package com.opb;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import com.opb.api.BiliApi;
import com.opb.api.Http;
import com.opb.qr.QrCodeBitmap;

/** Cookie import plus QR-code login (scan with another device). */
public class LoginActivity extends Activity {
    private static final String TAG = "Login";

    private ImageView qrImage;
    private ImageView avatar;
    private TextView qrStatus;
    private TextView loginName;
    private TextView loginState;
    private TextView btnLogout;
    private TextView btnQrRefresh;
    private TextView btnCookieLogin;
    private EditText cookieInput;

    private volatile boolean polling;
    private volatile int pollToken;
    private volatile boolean verifying;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        RetroTheme.apply(this);
        super.onCreate(savedInstanceState);
        RetroTheme.applyOrientation(this);
        Http.init(this);
        setContentView(R.layout.activity_login);
        RetroTheme.tintBack(this);

        qrImage = (ImageView) findViewById(R.id.qr_image);
        avatar = (ImageView) findViewById(R.id.login_avatar);
        qrStatus = (TextView) findViewById(R.id.qr_status);
        loginName = (TextView) findViewById(R.id.login_name);
        loginState = (TextView) findViewById(R.id.login_state);
        btnLogout = (TextView) findViewById(R.id.btn_logout);
        btnQrRefresh = (TextView) findViewById(R.id.btn_qr_refresh);
        btnCookieLogin = (TextView) findViewById(R.id.btn_cookie_login);
        cookieInput = (EditText) findViewById(R.id.cookie_input);

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                polling = false;
                Prefs.clearLogin();
                refreshStatus();
                Ui.toast(LoginActivity.this, R.string.logout_done);
            }
        });
        btnQrRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startQr();
            }
        });
        btnCookieLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loginWithCookie();
            }
        });

        refreshStatus();
        if (!Prefs.isLoggedIn() && !TextUtils.isEmpty(Prefs.getUserCookie())) {
            verifyLogin(false);
        }
        startQr();
    }

    @Override
    protected void onDestroy() {
        polling = false;
        super.onDestroy();
    }

    private void refreshStatus() {
        if (Prefs.isLoggedIn()) {
            loginName.setText(Prefs.getLoginName());
            long mid = Prefs.getLoginMid();
            loginState.setText("已登录 · UID " + mid + " · Cookie 保存在本机");
            btnLogout.setVisibility(View.VISIBLE);
            ImageLoader.load(avatar, BiliApi.thumb(Prefs.getLoginFace(), 112, 112),
                    Ui.dp(this, 56), Ui.dp(this, 56));
        } else {
            loginName.setText(R.string.not_logged_in);
            loginState.setText("不登录也能观看 360P 视频");
            btnLogout.setVisibility(View.GONE);
            avatar.setImageResource(R.drawable.ic_avatar_default);
        }
    }

    private void startQr() {
        polling = false;
        final int token = ++pollToken;
        qrStatus.setText("正在生成二维码…");
        qrImage.setImageDrawable(null);
        btnQrRefresh.setClickable(false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final BiliApi.QrInfo info = BiliApi.qrGenerate();
                    final android.graphics.Bitmap bmp = QrCodeBitmap.encode(info.url,
                            Math.min(Ui.dp(LoginActivity.this, 240), 600));
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != pollToken || isFinishing()) {
                                return;
                            }
                            btnQrRefresh.setClickable(true);
                            if (bmp == null) {
                                qrStatus.setText("二维码生成失败，请刷新重试");
                                return;
                            }
                            qrImage.setImageBitmap(bmp);
                            qrStatus.setText(R.string.qr_wait);
                            polling = true;
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    pollLoop(info.key, token);
                                }
                            }).start();
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "qr generate", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (token != pollToken || isFinishing()) {
                                return;
                            }
                            btnQrRefresh.setClickable(true);
                            qrStatus.setText("二维码获取失败，请检查网络后刷新");
                        }
                    });
                }
            }
        }).start();
    }

    private void pollLoop(String key, int token) {
        while (polling && token == pollToken && !isFinishing()) {
            try {
                BiliApi.QrPoll poll = BiliApi.qrPoll(key);
                if (token != pollToken) {
                    return;
                }
                if (poll.code == 0 && !TextUtils.isEmpty(poll.cookie)) {
                    polling = false;
                    final String cookie = poll.cookie;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            qrStatus.setText(R.string.qr_success);
                            Prefs.setUserCookie(cookie);
                            verifyLogin(true);
                        }
                    });
                    return;
                }
                if (poll.code == 86038) {
                    polling = false;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            qrStatus.setText(R.string.qr_expired);
                        }
                    });
                    return;
                }
                if (poll.code == 86090) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            qrStatus.setText(R.string.qr_scanned);
                        }
                    });
                }
                Thread.sleep(2000L);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                Log.w(TAG, "qr poll", e);
                try {
                    Thread.sleep(2500L);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    private void loginWithCookie() {
        String c = cookieInput.getText().toString().trim();
        if (TextUtils.isEmpty(c)) {
            Ui.toast(this, R.string.cookie_empty);
            return;
        }
        c = c.replace('\r', ' ').replace('\n', ' ');
        if (c.startsWith("Cookie:")) {
            c = c.substring(7).trim();
        }
        if (!c.contains("SESSDATA=")) {
            c = "SESSDATA=" + c;
        }
        Prefs.setUserCookie(c);
        polling = false;
        verifyLogin(false);
    }

    private void verifyLogin(final boolean closeAfter) {
        if (verifying) {
            return;
        }
        verifying = true;
        btnCookieLogin.setClickable(false);
        loginState.setText("正在验证登录状态…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final BiliApi.NavInfo nav = BiliApi.nav();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            verifying = false;
                            btnCookieLogin.setClickable(true);
                            if (isFinishing()) {
                                return;
                            }
                            if (nav.login) {
                                Prefs.setLoginInfo(nav.name, nav.mid, nav.face, nav.level,
                                        nav.coins, nav.money, nav.vip);
                                refreshStatus();
                                Ui.toast(LoginActivity.this, R.string.login_ok);
                                if (closeAfter) {
                                    loginState.postDelayed(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (!isFinishing()) {
                                                finish();
                                            }
                                        }
                                    }, 700L);
                                }
                            } else {
                                refreshStatus();
                                loginState.setText(R.string.login_fail);
                            }
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "nav", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            verifying = false;
                            btnCookieLogin.setClickable(true);
                            if (!isFinishing()) {
                                refreshStatus();
                                loginState.setText(R.string.login_fail);
                            }
                        }
                    });
                }
            }
        }).start();
    }
}
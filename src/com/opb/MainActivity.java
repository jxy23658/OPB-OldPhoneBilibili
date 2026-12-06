package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.text.ClipboardManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.opb.api.BiliApi;
import com.opb.api.Http;

import java.util.ArrayList;
import java.util.List;

/** Feed, search (video/user), partitions, local/cloud history. */
public class MainActivity extends Activity {
    private static final String TAG = "Main";

    private static final int MODE_HOT = 0;
    private static final int MODE_HISTORY = 1;
    private static final int MODE_SEARCH = 2;
    private static final int MODE_REGION = 3;
    private static final int MODE_USERS = 4;
    private static final int MODE_ME = 5;
    private static final int MODE_FAV = 6;
    private static final int MODE_TOVIEW = 7;
    private static final int MODE_REC = 8;

    private static final String[] REGION_NAMES = new String[]{
            "动画", "番剧", "国创", "音乐", "舞蹈", "游戏", "知识", "科技",
            "运动", "汽车", "生活", "美食", "动物", "鬼畜", "时尚", "资讯",
            "影视", "电影", "电视剧", "纪录片", "综艺"
    };
    private static final int[] REGION_IDS = new int[]{
            1, 13, 167, 3, 129, 4, 36, 188,
            234, 223, 160, 211, 217, 119, 155, 202,
            181, 23, 11, 177, 71
    };

    private final ArrayList<Video> items = new ArrayList<Video>();
    private final ArrayList<User> userItems = new ArrayList<User>();
    private VideoAdapter adapter;
    private UserAdapter userAdapter;
    private GridView list;
    private ProgressBar loading;
    private View emptyView;
    private TextView emptyText;
    private TextView statusBar;
    private TextView tabRec;
    private TextView tabHot;
    private TextView tabHistory;
    private TextView tabRegion;
    private TextView tabMe;
    private TextView btnView;
    private TextView btnRefresh;
    private TextView topUserName;
    private ImageView topAvatar;
    private View userEntry;
    private TextView loginNotice;
    private EditText searchInput;
    private View drawerPanel;
    private View drawerScrim;
    private View drawerEdge;
    private boolean drawerOpen;
    private float drawerDownX;
    private boolean appliedDark;
    private String appliedSkin = "";
    private View topBar;
    private View searchRow;
    private View bottomBar;
    private TextView myHeaderUser;
    private int modeBeforeMe = MODE_REC;
    private boolean lastGrid;
    private int lastListMode = -1;
    private View myPage;
    private ImageView myAvatar;
    private TextView myName;
    private TextView myLevel;
    private TextView myVip;
    private TextView myUid;
    private TextView myStats;
    private TextView myCoins;
    private TextView mySign;
    private TextView myLogin;
    private TextView myLogout;
    private long favMediaId;
    private String favTitle = "";

    private int mode = MODE_HOT;
    private String keyword = "";
    private int currentRid = 4;
    private String currentRegion = "游戏";
    private int requestSeq = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        RetroTheme.apply(this);
        appliedDark = Prefs.isDarkTheme();
        super.onCreate(savedInstanceState);
        Http.init(this);
        applyOrientation();
        appliedSkin = Prefs.getSkinId();
        setContentView(R.layout.activity_main);
        RetroTheme.tintBack(this);
        CustomTheme.load(this);
        CustomTheme.applyMain(this);

        list = (GridView) findViewById(R.id.video_list);
        loading = (ProgressBar) findViewById(R.id.loading);
        emptyView = findViewById(R.id.empty_view);
        emptyText = (TextView) findViewById(R.id.empty_text);
        statusBar = (TextView) findViewById(R.id.status_bar);
        tabRec = (TextView) findViewById(R.id.tab_rec);
        tabHot = (TextView) findViewById(R.id.tab_hot);
        tabHistory = (TextView) findViewById(R.id.tab_history);
        tabRegion = (TextView) findViewById(R.id.tab_region);
        tabMe = (TextView) findViewById(R.id.tab_me);
        btnView = (TextView) findViewById(R.id.btn_view);
        btnRefresh = (TextView) findViewById(R.id.btn_refresh);
        topBar = findViewById(R.id.top_bar);
        searchRow = findViewById(R.id.search_row);
        bottomBar = findViewById(R.id.bottom_bar);
        myHeaderUser = (TextView) findViewById(R.id.my_header_user);
        topUserName = (TextView) findViewById(R.id.top_user_name);
        topAvatar = (ImageView) findViewById(R.id.top_avatar);
        userEntry = findViewById(R.id.user_entry);
        loginNotice = (TextView) findViewById(R.id.login_notice);
        drawerPanel = findViewById(R.id.drawer_panel);
        drawerScrim = findViewById(R.id.drawer_scrim);
        drawerEdge = findViewById(R.id.drawer_edge);
        searchInput = (EditText) findViewById(R.id.search_input);
        myPage = findViewById(R.id.my_page);
        myAvatar = (ImageView) findViewById(R.id.my_avatar);
        myName = (TextView) findViewById(R.id.my_name);
        myLevel = (TextView) findViewById(R.id.my_level);
        myVip = (TextView) findViewById(R.id.my_vip);
        myUid = (TextView) findViewById(R.id.my_uid);
        myStats = (TextView) findViewById(R.id.my_stats);
        myCoins = (TextView) findViewById(R.id.my_coins);
        mySign = (TextView) findViewById(R.id.my_sign);
        myLogin = (TextView) findViewById(R.id.my_login);
        myLogout = (TextView) findViewById(R.id.my_logout);

        adapter = new VideoAdapter();
        userAdapter = new UserAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (mode == MODE_USERS) {
                    if (position >= 0 && position < userItems.size()) {
                        showUser(userItems.get(position));
                    }
                } else if (position >= 0 && position < items.size()) {
                    Video v = items.get(position);
                    openDetail(v, mode == MODE_HISTORY ? v.progressMs : 0);
                }
            }
        });

        findViewById(R.id.app_logo).setOnClickListener(new View.OnClickListener() {
            private int clicks;
            private long lastClick;

            @Override
            public void onClick(View v) {
                long now = System.currentTimeMillis();
                if (now - lastClick > 1500L) {
                    clicks = 0;
                }
                clicks++;
                lastClick = now;
                if (clicks >= 3) {
                    clicks = 0;
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("彩蛋")
                            .setMessage("本发现啦呢~~")
                            .setPositiveButton("知道了", null)
                            .show();
                }
            }
        });
        findViewById(R.id.btn_search).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSearchChoice();
            }
        });
        findViewById(R.id.btn_retry).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshCurrent();
            }
        });
        tabRec.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadRecommend();
            }
        });
        tabHot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadHot();
            }
        });
        tabHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistory();
            }
        });
        tabRegion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPartitionDialog();
            }
        });
        tabMe.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMe();
            }
        });
        findViewById(R.id.btn_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshCurrent();
            }
        });
        btnView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.setGridMode(!Prefs.isGridMode());
                applyViewMode();
            }
        });
        list.setOnTouchListener(new View.OnTouchListener() {
            private float startY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!Prefs.isPullRefresh() || mode == MODE_ME) {
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startY = event.getY();
                } else if (event.getAction() == MotionEvent.ACTION_UP) {
                    if (event.getY() - startY > Ui.dp(MainActivity.this, 70)
                            && list.getFirstVisiblePosition() == 0) {
                        View first = list.getChildAt(0);
                        if (first == null || first.getTop() >= -Ui.dp(MainActivity.this, 4)) {
                            refreshCurrent();
                        }
                    }
                }
                return false;
            }
        });
        myLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LoginActivity.class));
            }
        });
        myLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.clearLogin();
                updateLoginLabel();
                updateLoginNotice();
                updateMyPage();
                Ui.toast(MainActivity.this, R.string.logout_done);
            }
        });
        findViewById(R.id.my_history).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showHistory();
            }
        });
        findViewById(R.id.my_favorites).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadFavoriteFolders();
            }
        });
        findViewById(R.id.my_toview).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadToView();
            }
        });
        findViewById(R.id.my_offline).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Ui.toast(MainActivity.this, R.string.my_offline_toast);
            }
        });
        findViewById(R.id.my_space_page).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Prefs.isLoggedIn()) {
                    openUserSpace(Prefs.getLoginMid());
                } else {
                    Ui.toast(MainActivity.this, R.string.login_first);
                }
            }
        });
        findViewById(R.id.my_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadMyProfile();
            }
        });
        userEntry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMe();
            }
        });
        loginNotice.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LoginActivity.class));
            }
        });
        findViewById(R.id.btn_bottom_menu).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDrawer();
            }
        });
        findViewById(R.id.my_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitMyPage();
            }
        });
        drawerScrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
            }
        });
        findViewById(R.id.drawer_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
            }
        });
        findViewById(R.id.drawer_settings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.drawer_update).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                UpdateChecker.check(MainActivity.this, true);
            }
        });
        findViewById(R.id.drawer_skins).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                startActivity(new Intent(MainActivity.this, SkinActivity.class));
            }
        });
        findViewById(R.id.drawer_theme).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                RetroTheme.toggle(MainActivity.this);
            }
        });
        findViewById(R.id.drawer_orientation).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int next = getResources().getConfiguration().orientation
                        == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 2 : 1;
                Prefs.setOrientation(next);
                TextView row = (TextView) v;
                row.setText(next == 2 ? "切换到横屏" : "切换到竖屏");
                applyOrientation();
            }
        });
        findViewById(R.id.drawer_account).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                if (Prefs.isLoggedIn()) {
                    Prefs.clearLogin();
                    updateLoginLabel();
                    updateLoginNotice();
                    updateMyPage();
                    Ui.toast(MainActivity.this, R.string.logout_done);
                } else {
                    startActivity(new Intent(MainActivity.this, LoginActivity.class));
                }
            }
        });
        findViewById(R.id.drawer_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                refreshCurrent();
            }
        });
        findViewById(R.id.drawer_about).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeDrawer();
                Ui.about(MainActivity.this);
            }
        });
        drawerEdge.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    drawerDownX = event.getX();
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_UP) {
                    if (event.getX() - drawerDownX > Ui.dp(MainActivity.this, 20)) {
                        openDrawer();
                    }
                    return true;
                }
                return true;
            }
        });
        searchInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    showSearchChoice();
                    return true;
                }
                return false;
            }
        });

        applyPlatformMode();
        applyRefreshMode();
        updateThemeButton();
        updateOrientationButton();
        updateLoginLabel();
        updateLoginNotice();
        updateRegionTab();
        if (Platform.isAdvanced()) {
            loadRecommend();
        } else {
            loadHot();
        }
        if (Prefs.autoUpdate()) {
            UpdateChecker.check(this, false);
        }
    }

    private void showChangelogIfNeeded() {
        try {
            String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            if (version == null || version.length() == 0) {
                return;
            }
            if (!version.equals(Prefs.getLastRunVersion())) {
                Prefs.setLastRunVersion(version);
                Ui.changelog(this);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedDark != Prefs.isDarkTheme()) {
            appliedDark = Prefs.isDarkTheme();
            RetroTheme.recreate(this);
            return;
        }
        if (!appliedSkin.equals(Prefs.getSkinId())) {
            appliedSkin = Prefs.getSkinId();
            RetroTheme.recreate(this);
            return;
        }
        updateLoginLabel();
        updateLoginNotice();
        updateRegionTab();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        if (userAdapter != null) {
            userAdapter.notifyDataSetChanged();
        }
        applyPlatformMode();
        applyRefreshMode();
        updateThemeButton();
        updateOrientationButton();
        CustomTheme.applyMain(this);
        if (mode == MODE_ME) {
            updateMyPage();
            if (Prefs.isLoggedIn() && Prefs.getFans() == 0) {
                loadMyProfile();
            }
        } else {
            applyViewMode();
        }
        showChangelogIfNeeded();
    }

    private void applyOrientation() {
        int orientation = Prefs.getOrientation();
        if (orientation == 1) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        } else if (orientation == 2) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
    }

    private void updateOrientationButton() {
        TextView view = (TextView) findViewById(R.id.drawer_orientation);
        if (view != null) {
            boolean landscape = getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            view.setText(landscape ? "切换到竖屏" : "切换到横屏");
        }
    }

    private void updateThemeButton() {
        TextView theme = (TextView) findViewById(R.id.drawer_theme);
        if (theme != null) {
            theme.setText(Prefs.isDarkTheme() ? "日间模式" : "夜间模式");
        }
    }

    private void openDrawer() {
        if (drawerOpen || drawerPanel == null) {
            return;
        }
        drawerOpen = true;
        drawerPanel.setVisibility(View.VISIBLE);
        drawerScrim.setVisibility(View.VISIBLE);
        TranslateAnimation anim = new TranslateAnimation(
                -Ui.dp(this, 260), 0, 0, 0);
        anim.setDuration(180);
        drawerPanel.startAnimation(anim);
    }

    private void closeDrawer() {
        if (!drawerOpen || drawerPanel == null) {
            return;
        }
        drawerOpen = false;
        TranslateAnimation anim = new TranslateAnimation(
                0, -Ui.dp(this, 260), 0, 0);
        anim.setDuration(160);
        anim.setAnimationListener(new Animation.AnimationListener() {
            @Override
            public void onAnimationStart(Animation animation) {
            }

            @Override
            public void onAnimationEnd(Animation animation) {
                drawerPanel.setVisibility(View.GONE);
                drawerScrim.setVisibility(View.GONE);
            }

            @Override
            public void onAnimationRepeat(Animation animation) {
            }
        });
        drawerPanel.startAnimation(anim);
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            closeDrawer();
            return;
        }
        if (mode == MODE_ME) {
            exitMyPage();
            return;
        }
        super.onBackPressed();
    }

    private void showSearchChoice() {
        String q = searchInput.getText().toString().trim();
        if (q.length() == 0) {
            Ui.toast(this, "请输入搜索内容");
            return;
        }
        final String[] items = Platform.isAdvanced()
                ? new String[]{"搜索视频", "搜索用户"}
                : new String[]{"搜索视频"};
        new AlertDialog.Builder(this)
                .setTitle("搜索")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            doSearch();
                        } else {
                            doUserSearch();
                        }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showMainMenu() {
        final String[] items = Platform.isAdvanced()
                ? new String[]{"视频", "我的", "系统", "关闭"}
                : new String[]{"视频", "系统", "关闭"};
        new AlertDialog.Builder(this)
                .setTitle("主菜单")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String item = items[which];
                        if (item.equals("视频")) {
                            showVideoMenu();
                        } else if (item.equals("我的")) {
                            showMineMenu();
                        } else if (item.equals("系统")) {
                            showSystemMenu();
                        }
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void showVideoMenu() {
        final String[] items = Platform.isAdvanced()
                ? new String[]{"推荐", "热门", "搜索视频", "搜索用户", "分区", "返回"}
                : new String[]{"热门", "搜索视频", "返回"};
        new AlertDialog.Builder(this)
                .setTitle("视频")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String item = items[which];
                        if (item.equals("推荐")) {
                            loadRecommend();
                        } else if (item.equals("热门")) {
                            loadHot();
                        } else if (item.equals("搜索视频")) {
                            searchInput.requestFocus();
                            if (searchInput.getText().length() > 0) {
                                doSearch();
                            } else {
                                Ui.toast(MainActivity.this, "请输入搜索内容");
                            }
                        } else if (item.equals("搜索用户")) {
                            searchInput.requestFocus();
                            if (searchInput.getText().length() > 0) {
                                doUserSearch();
                            } else {
                                Ui.toast(MainActivity.this, "请输入搜索内容");
                            }
                        } else if (item.equals("分区")) {
                            showPartitionDialog();
                        }
                    }
                })
                .setNegativeButton("返回", null)
                .show();
    }

    private void showMineMenu() {
        if (Platform.isBasic()) {
            Ui.toast(this, "Android 2.3 基础模式不支持此功能");
            return;
        }
        final String[] items = {"我的资料", "历史记录", "我的收藏", "稍后再看", "我的主页", "返回"};
        new AlertDialog.Builder(this)
                .setTitle("我的")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String item = items[which];
                        if (item.equals("我的资料")) {
                            showMe();
                        } else if (item.equals("历史记录")) {
                            showHistory();
                        } else if (item.equals("我的收藏")) {
                            loadFavoriteFolders();
                        } else if (item.equals("稍后再看")) {
                            loadToView();
                        } else if (item.equals("我的主页")) {
                            if (Prefs.isLoggedIn()) {
                                openUserSpace(Prefs.getLoginMid());
                            } else {
                                Ui.toast(MainActivity.this, R.string.login_first);
                            }
                        }
                    }
                })
                .setNegativeButton("返回", null)
                .show();
    }

    private void showSystemMenu() {
        final boolean logged = Prefs.isLoggedIn();
        final String[] items = logged
                ? new String[]{"设置", "白天/夜间", "退出登录", "关于", "关闭"}
                : new String[]{"设置", "白天/夜间", "登录", "关于", "关闭"};
        new AlertDialog.Builder(this)
                .setTitle("系统")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String item = items[which];
                        if (item.equals("设置")) {
                            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        } else if (item.equals("白天/夜间")) {
                            RetroTheme.toggle(MainActivity.this);
                        } else if (item.equals("登录")) {
                            startActivity(new Intent(MainActivity.this, LoginActivity.class));
                        } else if (item.equals("退出登录")) {
                            Prefs.clearLogin();
                            updateLoginLabel();
                            updateLoginNotice();
                            updateMyPage();
                            Ui.toast(MainActivity.this, R.string.logout_done);
                        } else if (item.equals("关于")) {
                            Ui.about(MainActivity.this);
                        }
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void applyPlatformMode() {
        boolean advanced = Platform.isAdvanced();
        tabRec.setVisibility(advanced ? View.VISIBLE : View.GONE);
        tabHot.setVisibility(View.VISIBLE);
        tabHistory.setVisibility(View.GONE);
        tabRegion.setVisibility(advanced ? View.VISIBLE : View.GONE);
        tabMe.setVisibility(advanced ? View.VISIBLE : View.GONE);
        if (!advanced) {
            myPage.setVisibility(View.GONE);
        }
    }

    private boolean blockAdvanced() {
        if (Platform.isBasic()) {
            Ui.toast(this, "Android 2.3 基础模式不支持此功能");
            return true;
        }
        return false;
    }

    private void updateLoginLabel() {
        TextView account = (TextView) findViewById(R.id.drawer_account);
        if (Prefs.isLoggedIn()) {
            String name = Prefs.getLoginName();
            if (name.length() > 6) {
                name = name.substring(0, 6) + "…";
            }
            int level = Prefs.getLoginLevel();
            topUserName.setText((level > 0 ? "Lv" + level + " " : "") + name);
            if (!Platform.isBasic() && !Prefs.lowPerformance()) {
                ImageLoader.load(topAvatar, BiliApi.thumb(Prefs.getLoginFace(), 64, 64),
                        Ui.dp(this, 24), Ui.dp(this, 24));
            } else {
                topAvatar.setImageResource(R.drawable.ic_avatar_default);
            }
            if (account != null) {
                account.setText("退出登录");
            }
        } else {
            topUserName.setText(R.string.not_logged_in);
            topAvatar.setImageResource(R.drawable.ic_avatar_default);
            if (account != null) {
                account.setText("登录");
            }
        }
    }

    private void updateLoginNotice() {
        boolean show = !Prefs.isLoggedIn() && Prefs.showLoginNotice();
        loginNotice.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void updateRegionTab() {
        if (Platform.isBasic()) {
            tabRegion.setVisibility(View.GONE);
            return;
        }
        tabRegion.setVisibility(Prefs.regionsEnabled() ? View.VISIBLE : View.GONE);
        if (!Prefs.regionsEnabled() && mode == MODE_REGION) {
            loadHot();
        }
    }

    private void showMe() {
        if (blockAdvanced()) {
            return;
        }
        requestSeq++;
        if (mode != MODE_ME) {
            modeBeforeMe = mode;
        }
        mode = MODE_ME;
        setTabs(MODE_ME);
        applyViewMode();
        loading.setVisibility(View.GONE);
        emptyView.setVisibility(View.GONE);
        listViewVisibility(false);
        topBar.setVisibility(View.GONE);
        searchRow.setVisibility(View.GONE);
        findViewById(R.id.tabs_bar).setVisibility(View.GONE);
        bottomBar.setVisibility(View.GONE);
        loginNotice.setVisibility(View.GONE);
        myPage.setVisibility(View.VISIBLE);
        updateMyPage();
        loadMyProfile();
    }

    private void hideMyPage() {
        if (myPage != null) {
            myPage.setVisibility(View.GONE);
        }
        if (topBar != null) {
            topBar.setVisibility(View.VISIBLE);
            searchRow.setVisibility(View.VISIBLE);
            findViewById(R.id.tabs_bar).setVisibility(View.VISIBLE);
            bottomBar.setVisibility(View.VISIBLE);
            updateLoginNotice();
        }
    }

    private void exitMyPage() {
        if (mode != MODE_ME) {
            return;
        }
        hideMyPage();
        if (modeBeforeMe == MODE_REGION) {
            loadRegion(currentRid, currentRegion);
        } else if (modeBeforeMe == MODE_HOT) {
            loadHot();
        } else {
            loadRecommend();
        }
    }

    private void updateMyPage() {
        boolean logged = Prefs.isLoggedIn();
        if (!logged) {
            myName.setText(R.string.not_logged_in);
            myLevel.setVisibility(View.GONE);
            myVip.setText("");
            myUid.setText("");
            myStats.setText(R.string.my_stats_empty);
            myCoins.setText("");
            mySign.setText(R.string.my_login_hint);
            myLogin.setVisibility(View.VISIBLE);
            myLogout.setVisibility(View.GONE);
            if (myHeaderUser != null) {
                myHeaderUser.setText(R.string.not_logged_in);
            }
            myAvatar.setImageResource(R.drawable.ic_avatar_default);
            return;
        }
        myName.setText(Prefs.getLoginName());
        int level = Prefs.getLoginLevel();
        if (level > 0) {
            myLevel.setVisibility(View.VISIBLE);
            myLevel.setText(getString(R.string.my_level, level));
        } else {
            myLevel.setVisibility(View.GONE);
        }
        myVip.setText(Prefs.getLoginVip());
        myUid.setText(getString(R.string.my_uid, Prefs.getLoginMid()));
        long following = Prefs.getFollowing();
        long fans = Prefs.getFans();
        long videos = Prefs.getVideoCount();
        if (following == 0 && fans == 0 && videos == 0) {
            myStats.setText(R.string.my_stats_empty);
        } else {
            myStats.setText(getString(R.string.my_stats, Ui.formatCount(following),
                    Ui.formatCount(fans), Ui.formatCount(videos)));
        }
        myCoins.setText(getString(R.string.my_coins,
                Ui.formatCount(Prefs.getLoginCoins()), Ui.formatCount(Prefs.getLoginMoney())));
        String sign = Prefs.getLoginSign();
        mySign.setText(TextUtils.isEmpty(sign) ? getString(R.string.my_sign_empty) : sign);
        myLogin.setVisibility(View.GONE);
        myLogout.setVisibility(View.VISIBLE);
        if (myHeaderUser != null) {
            myHeaderUser.setText(Prefs.getLoginName());
        }
        if (!(Platform.isBasic() || Prefs.lowPerformance())) {
            ImageLoader.load(myAvatar, BiliApi.thumb(Prefs.getLoginFace(), 128, 128),
                    Ui.dp(this, 64), Ui.dp(this, 64));
        } else {
            myAvatar.setImageResource(R.drawable.ic_avatar_default);
        }
    }

    private void loadMyProfile() {
        if (!Prefs.isLoggedIn()) {
            updateMyPage();
            return;
        }
        final long mid = Prefs.getLoginMid();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    BiliApi.NavInfo nav = BiliApi.nav();
                    if (nav.login) {
                        Prefs.setLoginInfo(nav.name, nav.mid, nav.face, nav.level,
                                nav.coins, nav.money, nav.vip);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "profile nav failed", e);
                }
                try {
                    BiliApi.UserCard card = BiliApi.userCard(mid);
                    Prefs.setUserStats(card.following, card.fans, card.videos);
                    Prefs.setLoginSign(card.sign);
                    if (card.level > 0 && Prefs.getLoginLevel() == 0) {
                        Prefs.setLoginInfo(card.name, card.mid, card.face, card.level,
                                Prefs.getLoginCoins(), Prefs.getLoginMoney(), Prefs.getLoginVip());
                    }
                } catch (Exception e) {
                    Log.w(TAG, "profile card failed", e);
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            updateMyPage();
                        }
                    }
                });
            }
        }).start();
    }

    private void loadFavoriteFolders() {
        if (!Prefs.isLoggedIn()) {
            Ui.toast(this, R.string.login_for_cloud);
            return;
        }
        Ui.toast(this, R.string.my_fav_loading);
        final long mid = Prefs.getLoginMid();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<BiliApi.FavFolder> folders = BiliApi.favoriteFolders(mid);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            if (folders.isEmpty()) {
                                Ui.toast(MainActivity.this, R.string.my_fav_empty);
                                return;
                            }
                            final String[] items = new String[folders.size()];
                            for (int i = 0; i < folders.size(); i++) {
                                BiliApi.FavFolder f = folders.get(i);
                                items[i] = f.title + "  [" + f.count + " / 1000]"
                                        + (f.count >= 1000 ? " 已满" : "");
                            }
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("我的收藏夹（已用 / 默认上限）")
                                    .setItems(items, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            BiliApi.FavFolder f = folders.get(which);
                                            loadFavoriteVideos(f.id, f.title);
                                        }
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "favorite folders failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Ui.toast(MainActivity.this, R.string.my_fav_empty);
                        }
                    });
                }
            }
        }).start();
    }

    private void loadFavoriteVideos(final long mediaId, final String title) {
        hideMyPage();
        mode = MODE_FAV;
        favMediaId = mediaId;
        favTitle = title;
        setTabs(MODE_ME);
        applyViewMode();
        list.setAdapter(adapter);
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.favoriteVideos(mediaId);
                    postVideoResult(seq, list, "收藏夹 · " + title + " · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "favorite videos failed", e);
                    postVideoResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void loadToView() {
        if (!Prefs.isLoggedIn()) {
            Ui.toast(this, R.string.login_for_cloud);
            return;
        }
        hideMyPage();
        mode = MODE_TOVIEW;
        setTabs(MODE_ME);
        applyViewMode();
        list.setAdapter(adapter);
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.toView();
                    postVideoResult(seq, list, "稍后再看 · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "toview failed", e);
                    postVideoResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void applyRefreshMode() {
        if (btnRefresh != null) {
            btnRefresh.setVisibility(Prefs.isPullRefresh() ? View.GONE : View.VISIBLE);
        }
    }

    private void applyViewMode() {
        boolean users = mode == MODE_USERS;
        boolean grid = !users && !Platform.isBasic() && Prefs.isGridMode();
        list.setNumColumns(grid ? 2 : 1);
        if (users) {
            if (lastListMode != MODE_USERS) {
                list.setAdapter(userAdapter);
            }
        } else if (lastListMode != mode || lastGrid != grid) {
            adapter = new VideoAdapter();
            list.setAdapter(adapter);
        }
        lastListMode = mode;
        lastGrid = grid;
        if (btnView != null) {
            btnView.setVisibility(users || Platform.isBasic() ? View.GONE : View.VISIBLE);
            btnView.setText(grid ? R.string.view_list : R.string.view_grid);
        }
    }

    private void setTabs(int selectedMode) {
        Ui.setTab(tabRec, selectedMode == MODE_REC);
        Ui.setTab(tabHot, selectedMode == MODE_HOT);
        Ui.setTab(tabHistory, selectedMode == MODE_HISTORY);
        Ui.setTab(tabRegion, selectedMode == MODE_REGION);
        Ui.setTab(tabMe, selectedMode == MODE_ME);
    }

    private void loadRecommend() {
        if (Platform.isBasic()) {
            loadHot();
            return;
        }
        hideMyPage();
        mode = MODE_REC;
        keyword = "";
        setTabs(MODE_REC);
        applyViewMode();
        list.setAdapter(adapter);
        List<Video> cached = FeedCache.load(this, "rec");
        if (cached.isEmpty()) {
            cached = FeedCache.load(this, "hot");
        }
        if (!cached.isEmpty()) {
            items.clear();
            items.addAll(cached);
            adapter.notifyDataSetChanged();
            emptyView.setVisibility(View.GONE);
            listViewVisibility(true);
            statusBar.setText("推荐 · 缓存，正在刷新…");
        }
        if (!hasNetwork()) {
            loading.setVisibility(View.GONE);
            if (items.isEmpty()) {
                emptyText.setText(R.string.network_unavailable);
                emptyView.setVisibility(View.VISIBLE);
                listViewVisibility(false);
            }
            statusBar.setText(R.string.network_unavailable);
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.recommend();
                    postVideoResult(seq, list, "推荐 · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "recommend failed, fallback popular", e);
                    try {
                        List<Video> list = BiliApi.popular(1);
                        postVideoResult(seq, list, "推荐 · 热门回退 · " + list.size() + " 个视频", null);
                    } catch (final Exception e2) {
                        postVideoResult(seq, null, null, e2);
                    }
                }
            }
        }).start();
    }

    private void loadHot() {
        hideMyPage();
        mode = MODE_HOT;
        keyword = "";
        setTabs(MODE_HOT);
        applyViewMode();
        list.setAdapter(adapter);
        List<Video> cached = FeedCache.load(this, "hot");
        if (!cached.isEmpty()) {
            items.clear();
            items.addAll(cached);
            adapter.notifyDataSetChanged();
            emptyView.setVisibility(View.GONE);
            listViewVisibility(true);
            statusBar.setText("热门 · 缓存，正在刷新…");
        }
        if (!hasNetwork()) {
            loading.setVisibility(View.GONE);
            if (items.isEmpty()) {
                emptyText.setText(R.string.network_unavailable);
                emptyView.setVisibility(View.VISIBLE);
                listViewVisibility(false);
            }
            statusBar.setText(R.string.network_unavailable);
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.popular(1);
                    postVideoResult(seq, list, "热门推荐 · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "popular failed", e);
                    postVideoResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void showPartitionDialog() {
        if (!Prefs.regionsEnabled()) {
            Ui.toast(this, "分区入口已在设置中关闭");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("选择分区")
                .setItems(REGION_NAMES, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        loadRegion(REGION_IDS[which], REGION_NAMES[which]);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void loadRegion(final int rid, final String name) {
        hideMyPage();
        mode = MODE_REGION;
        keyword = "";
        currentRid = rid;
        currentRegion = name;
        setTabs(MODE_REGION);
        applyViewMode();
        list.setAdapter(adapter);
        if (!hasNetwork()) {
            Ui.toast(this, R.string.network_unavailable);
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.region(rid, 1);
                    postVideoResult(seq, list, "分区 · " + name + " · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "region failed", e);
                    postVideoResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void showHistory() {
        if (blockAdvanced()) {
            return;
        }
        hideMyPage();
        mode = MODE_HISTORY;
        keyword = "";
        setTabs(MODE_ME);
        applyViewMode();
        list.setAdapter(adapter);
        if (Prefs.isLoggedIn() && Prefs.cloudHistory()) {
            loadCloudHistory();
        } else {
            showLocalHistory(Prefs.isLoggedIn() ? null : getString(R.string.login_for_cloud));
        }
    }

    private void loadCloudHistory() {
        if (!hasNetwork()) {
            showLocalHistory(getString(R.string.network_unavailable));
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.history();
                    postCloudHistory(seq, list, null);
                } catch (final Exception e) {
                    Log.w(TAG, "cloud history failed", e);
                    postCloudHistory(seq, null, e);
                }
            }
        }).start();
    }

    private void postCloudHistory(final int seq, final List<Video> list, final Exception error) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (seq != requestSeq || isFinishing()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                if (error != null || list == null) {
                    showLocalHistory(getString(R.string.cloud_history_failed));
                    Ui.toast(MainActivity.this, R.string.cloud_history_failed);
                    return;
                }
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                if (items.isEmpty()) {
                    emptyText.setText(R.string.no_history);
                    emptyView.setVisibility(View.VISIBLE);
                    listViewVisibility(false);
                } else {
                    emptyView.setVisibility(View.GONE);
                    listViewVisibility(true);
                }
                statusBar.setText(getString(R.string.history_cloud_status, items.size()));
            }
        });
    }

    private void showLocalHistory(String statusOverride) {
        loading.setVisibility(View.GONE);
        list.setAdapter(adapter);
        List<Video> history = Prefs.getHistory();
        items.clear();
        items.addAll(history);
        adapter.notifyDataSetChanged();
        if (history.isEmpty()) {
            emptyText.setText(R.string.no_history);
            emptyView.setVisibility(View.VISIBLE);
            listViewVisibility(false);
        } else {
            emptyView.setVisibility(View.GONE);
            listViewVisibility(true);
        }
        if (statusOverride != null) {
            statusBar.setText(statusOverride);
        } else {
            statusBar.setText(getString(R.string.history_local_status, history.size()));
        }
    }

    private void doSearch() {
        final String q = searchInput.getText().toString().trim();
        if (TextUtils.isEmpty(q)) {
            Ui.toast(this, getString(R.string.invalid_bv));
            return;
        }
        if (isVideoId(q)) {
            Intent i = new Intent(this, VideoDetailActivity.class);
            i.putExtra("bvid", q);
            startActivity(i);
            return;
        }
        hideKeyboard();
        hideMyPage();
        mode = MODE_SEARCH;
        keyword = q;
        setTabs(-1);
        applyViewMode();
        list.setAdapter(adapter);
        if (!hasNetwork()) {
            Ui.toast(this, R.string.network_unavailable);
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<Video> list = BiliApi.search(q, 1);
                    postVideoResult(seq, list, "搜索「" + q + "」 · " + list.size() + " 个视频", null);
                } catch (final Exception e) {
                    Log.w(TAG, "search failed", e);
                    postVideoResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void doUserSearch() {
        final String q = searchInput.getText().toString().trim();
        if (TextUtils.isEmpty(q)) {
            Ui.toast(this, getString(R.string.invalid_bv));
            return;
        }
        hideKeyboard();
        hideMyPage();
        mode = MODE_USERS;
        keyword = q;
        setTabs(-1);
        applyViewMode();
        list.setAdapter(userAdapter);
        if (!hasNetwork()) {
            Ui.toast(this, R.string.network_unavailable);
            return;
        }
        showLoading(true);
        final int seq = ++requestSeq;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    List<User> list = BiliApi.searchUsers(q, 1);
                    postUserResult(seq, list, "用户搜索「" + q + "」 · " + list.size() + " 个结果", null);
                } catch (final Exception e) {
                    Log.w(TAG, "user search failed", e);
                    postUserResult(seq, null, null, e);
                }
            }
        }).start();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    private boolean isVideoId(String q) {
        return q.matches("(?i)^BV[0-9A-Za-z]{10}$") || q.matches("(?i)^av[0-9]{1,12}$");
    }

    private void refreshCurrent() {
        if (mode == MODE_ME) {
            loadMyProfile();
        } else if (mode == MODE_REC) {
            loadRecommend();
        } else if (mode == MODE_FAV) {
            if (favMediaId != 0) {
                loadFavoriteVideos(favMediaId, favTitle);
            } else {
                loadFavoriteFolders();
            }
        } else if (mode == MODE_TOVIEW) {
            loadToView();
        } else if (mode == MODE_HISTORY) {
            showHistory();
        } else if (mode == MODE_SEARCH || mode == MODE_USERS) {
            if (mode == MODE_SEARCH) {
                doSearch();
            } else {
                doUserSearch();
            }
        } else if (mode == MODE_REGION) {
            loadRegion(currentRid, currentRegion);
        } else if (mode == MODE_REC) {
            loadRecommend();
        } else {
            loadHot();
        }
    }

    private void postVideoResult(final int seq, final List<Video> list, final String status,
                                 final Exception error) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (seq != requestSeq || isFinishing()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                if (error != null || list == null) {
                    if (items.isEmpty()) {
                        emptyText.setText(R.string.net_error);
                        emptyView.setVisibility(View.VISIBLE);
                        listViewVisibility(false);
                    }
                    statusBar.setText("加载失败 · 点重试再试一次");
                    return;
                }
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                if (mode == MODE_REC) {
                    FeedCache.save(MainActivity.this, "rec", list);
                } else if (mode == MODE_HOT) {
                    FeedCache.save(MainActivity.this, "hot", list);
                }
                if (list.isEmpty()) {
                    int empty = R.string.empty_default;
                    if (mode == MODE_SEARCH) {
                        empty = R.string.search_empty;
                    } else if (mode == MODE_FAV) {
                        empty = R.string.my_fav_empty;
                    } else if (mode == MODE_TOVIEW) {
                        empty = R.string.my_toview_empty;
                    }
                    emptyText.setText(empty);
                    emptyView.setVisibility(View.VISIBLE);
                    listViewVisibility(false);
                } else {
                    emptyView.setVisibility(View.GONE);
                    listViewVisibility(true);
                }
                statusBar.setText((Platform.isBasic() ? "基础模式 · " : "")
                        + (status == null ? "" : status));
            }
        });
    }

    private void postUserResult(final int seq, final List<User> list, final String status,
                                final Exception error) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (seq != requestSeq || isFinishing()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                if (error != null || list == null) {
                    if (userItems.isEmpty()) {
                        emptyText.setText(R.string.net_error);
                        emptyView.setVisibility(View.VISIBLE);
                        listViewVisibility(false);
                    }
                    statusBar.setText("加载失败 · 点重试再试一次");
                    return;
                }
                userItems.clear();
                userItems.addAll(list);
                userAdapter.notifyDataSetChanged();
                if (list.isEmpty()) {
                    emptyText.setText(R.string.user_search_empty);
                    emptyView.setVisibility(View.VISIBLE);
                    listViewVisibility(false);
                } else {
                    emptyView.setVisibility(View.GONE);
                    listViewVisibility(true);
                }
                statusBar.setText(status == null ? "" : status);
            }
        });
    }

    private void listViewVisibility(boolean visible) {
        list.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void showLoading(boolean show) {
        loading.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            emptyView.setVisibility(View.GONE);
            if (currentCount() == 0) {
                listViewVisibility(false);
            }
        }
    }

    private int currentCount() {
        return mode == MODE_USERS ? userItems.size() : items.size();
    }

    private void openDetail(Video v, long startMs) {
        Intent i = new Intent(this, VideoDetailActivity.class);
        i.putExtra("bvid", v.bvid);
        i.putExtra("title", v.title);
        i.putExtra("startMs", startMs);
        startActivity(i);
    }

    private void openUserSpace(long mid) {
        if (blockAdvanced()) {
            return;
        }
        Intent i = new Intent(this, UserSpaceActivity.class);
        i.putExtra("mid", mid);
        startActivity(i);
    }

    private void showUser(final User u) {
        StringBuilder msg = new StringBuilder();
        msg.append(getString(R.string.user_uid, u.mid)).append('\n');
        msg.append(getString(R.string.user_fans, Ui.formatCount(u.fans),
                Ui.formatCount(u.videos), u.level)).append('\n');
        if (!TextUtils.isEmpty(u.verify)) {
            msg.append(getString(R.string.user_verified, u.verify)).append('\n');
        }
        if (!TextUtils.isEmpty(u.sign)) {
            msg.append('\n').append(u.sign);
        }
        new AlertDialog.Builder(this)
                .setTitle(u.name)
                .setMessage(msg.toString())
                .setPositiveButton(R.string.copy_uid, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ClipboardManager cm = (ClipboardManager) getSystemService(
                                Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setText(String.valueOf(u.mid));
                            Ui.toast(MainActivity.this, R.string.uid_copied);
                        }
                    }
                })
                .setNeutralButton(R.string.user_space, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openUserSpace(u.mid);
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private boolean hasNetwork() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm == null ? null : cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, "刷新");
        menu.add(0, 2, 1, "分区");
        menu.add(0, 3, 2, "设置");
        menu.add(0, 4, 3, "关于");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == 1) {
            refreshCurrent();
            return true;
        }
        if (item.getItemId() == 2) {
            showPartitionDialog();
            return true;
        }
        if (item.getItemId() == 3) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        }
        if (item.getItemId() == 4) {
            Ui.about(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showVideoInfo(final Video v) {
        String message = v.title + "\n\nUP主：" + v.author
                + "\n播放：" + Ui.formatCount(v.playCount)
                + " · 弹幕：" + Ui.formatCount(v.danmakuCount)
                + "\n时长：" + Ui.formatTime(v.duration * 1000L);
        new AlertDialog.Builder(this)
                .setTitle("视频信息")
                .setMessage(message)
                .setPositiveButton("关闭", null)
                .show();
    }

    private final class VideoAdapter extends BaseAdapter {
        private final LayoutInflater inflater = LayoutInflater.from(MainActivity.this);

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
            Video v = items.get(position);
            boolean grid = !Platform.isBasic() && Prefs.isGridMode();
            if (grid) {
                GridHolder h;
                if (convertView == null || !(convertView.getTag() instanceof GridHolder)) {
                    convertView = inflater.inflate(R.layout.item_video_grid, parent, false);
                    h = new GridHolder();
                    h.cover = (ImageView) convertView.findViewById(R.id.grid_cover);
                    h.title = (TextView) convertView.findViewById(R.id.grid_title);
                    h.up = (TextView) convertView.findViewById(R.id.grid_up);
                    h.meta = (TextView) convertView.findViewById(R.id.grid_meta);
                    h.duration = (TextView) convertView.findViewById(R.id.grid_duration);
                    h.more = (TextView) convertView.findViewById(R.id.grid_more);
                    convertView.setTag(h);
                } else {
                    h = (GridHolder) convertView.getTag();
                }
                h.title.setText(v.title);
                h.up.setText("UP主 · " + v.author);
                if (mode == MODE_HISTORY && v.progressMs > 0) {
                    h.meta.setText("看到 " + Ui.formatTime(v.progressMs));
                } else {
                    h.meta.setText(Ui.formatCount(v.playCount) + " 播放  ·  "
                            + Ui.formatCount(v.danmakuCount) + " 弹幕");
                }
                h.duration.setText(Ui.formatTime(v.duration * 1000L));
                final Video gridVideo = v;
                h.more.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showVideoInfo(gridVideo);
                    }
                });
                convertView.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openDetail(gridVideo, mode == MODE_HISTORY ? gridVideo.progressMs : 0);
                    }
                });
                int screen = getResources().getDisplayMetrics().widthPixels;
                int cell = (screen - Ui.dp(MainActivity.this, 16)) / 2;
                int coverH = Math.min(cell * 9 / 16, Ui.dp(MainActivity.this, 190));
                ViewGroup.LayoutParams lp = h.cover.getLayoutParams();
                if (lp != null) {
                    lp.width = cell;
                    lp.height = coverH;
                    h.cover.setLayoutParams(lp);
                }
                View box = convertView.findViewById(R.id.grid_cover_box);
                if (box != null) {
                    ViewGroup.LayoutParams boxLp = box.getLayoutParams();
                    if (boxLp != null) {
                        boxLp.height = coverH;
                        box.setLayoutParams(boxLp);
                    }
                }
                if (Platform.isBasic() || Prefs.lowPerformance()) {
                    h.cover.setImageDrawable(null);
                } else {
                    ImageLoader.load(h.cover, BiliApi.thumb(v.pic, 480, 270), cell, coverH);
                }
                return convertView;
            }

            ViewHolder h;
            if (convertView == null || !(convertView.getTag() instanceof ViewHolder)) {
                convertView = inflater.inflate(R.layout.item_video, parent, false);
                h = new ViewHolder();
                h.cover = (ImageView) convertView.findViewById(R.id.item_cover);
                h.title = (TextView) convertView.findViewById(R.id.item_title);
                h.up = (TextView) convertView.findViewById(R.id.item_up);
                h.meta = (TextView) convertView.findViewById(R.id.item_meta);
                h.duration = (TextView) convertView.findViewById(R.id.item_duration);
                convertView.setTag(h);
            } else {
                h = (ViewHolder) convertView.getTag();
            }
            h.title.setText(v.title);
            h.up.setText("UP主 · " + v.author);
            if (mode == MODE_HISTORY) {
                if (v.progressMs > 0) {
                    h.meta.setText("看到 " + Ui.formatTime(v.progressMs) + " · 云端记录");
                } else {
                    h.meta.setText("观看记录 · " + Ui.formatTime(v.duration * 1000L));
                }
            } else {
                String plays = v.playCount > 0
                        ? Ui.formatCount(v.playCount) + " 播放" : "新投稿";
                h.meta.setText(plays + "  ·  " + Ui.formatCount(v.danmakuCount) + " 弹幕");
            }
            h.duration.setText(Ui.formatTime(v.duration * 1000L));
            if (Platform.isBasic() || Prefs.lowPerformance()) {
                h.cover.setImageDrawable(null);
            } else {
                ImageLoader.load(h.cover, BiliApi.thumb(v.pic, 240, 135),
                        Ui.dp(MainActivity.this, 112), Ui.dp(MainActivity.this, 63));
            }
            final Video listVideo = v;
            convertView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    openDetail(listVideo, mode == MODE_HISTORY ? listVideo.progressMs : 0);
                }
            });
            return convertView;
        }
    }

    private final class UserAdapter extends BaseAdapter {
        private final LayoutInflater inflater = LayoutInflater.from(MainActivity.this);

        @Override
        public int getCount() {
            return userItems.size();
        }

        @Override
        public Object getItem(int position) {
            return userItems.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            UserHolder h;
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.item_user, parent, false);
                h = new UserHolder();
                h.avatar = (ImageView) convertView.findViewById(R.id.user_avatar);
                h.name = (TextView) convertView.findViewById(R.id.user_name);
                h.meta = (TextView) convertView.findViewById(R.id.user_meta);
                h.sign = (TextView) convertView.findViewById(R.id.user_sign);
                convertView.setTag(h);
            } else {
                h = (UserHolder) convertView.getTag();
            }
            User u = userItems.get(position);
            h.name.setText(u.name);
            h.meta.setText(getString(R.string.user_fans, Ui.formatCount(u.fans),
                    Ui.formatCount(u.videos), u.level));
            h.sign.setText(TextUtils.isEmpty(u.sign) ? "这个人很神秘…" : u.sign);
            if (Platform.isBasic() || Prefs.lowPerformance()) {
                h.avatar.setImageResource(R.drawable.ic_avatar_default);
            } else {
                ImageLoader.load(h.avatar, BiliApi.thumb(u.face, 96, 96),
                        Ui.dp(MainActivity.this, 48), Ui.dp(MainActivity.this, 48));
            }
            return convertView;
        }
    }

    private static final class GridHolder {
        ImageView cover;
        TextView title;
        TextView up;
        TextView meta;
        TextView duration;
        TextView more;
    }

    private static final class ViewHolder {
        ImageView cover;
        TextView title;
        TextView up;
        TextView meta;
        TextView duration;
    }

    private static final class UserHolder {
        ImageView avatar;
        TextView name;
        TextView meta;
        TextView sign;
    }
}
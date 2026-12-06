package com.opb;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.opb.api.BiliApi;
import com.opb.api.Http;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Video metadata, pages, comments and playback entry point. */
public class VideoDetailActivity extends Activity {
    private static final String TAG = "Detail";

    private String videoId;
    private Video video;
    private int selectedPage = 0;
    private long startMs;
    private long playStartMs;

    private LinearLayout content;
    private LinearLayout errorView;
    private ProgressBar loading;
    private TextView errorText;
    private TextView titleView;
    private TextView topTitle;
    private TextView upView;
    private TextView statsView;
    private TextView descView;
    private TextView sectionPages;
    private LinearLayout pagesContainer;
    private TextView playButton;
    private ImageView cover;
    private TextView btnLike;
    private TextView btnCoin;
    private TextView btnFav;
    private TextView btnTriple;
    private boolean liked;
    private boolean coined;
    private boolean faved;
    private final Handler loadHandler = new Handler();
    private Runnable loadTimeout;

    private LinearLayout commentsSection;
    private LinearLayout commentsContainer;
    private TextView commentSort;
    private TextView commentCount;
    private TextView commentsStatus;
    private TextView commentsMore;
    private TextView commentsToggle;

    private int commentMode = 2;
    private String commentNext = "";
    private boolean commentsEnd;
    private boolean commentsLoading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Prefs.init(this);
        RetroTheme.apply(this);
        super.onCreate(savedInstanceState);
        RetroTheme.applyOrientation(this);
        Http.init(this);
        setContentView(R.layout.activity_detail);
        RetroTheme.tintBack(this);

        videoId = getIntent().getStringExtra("bvid");
        startMs = getIntent().getLongExtra("startMs", 0L);
        if (TextUtils.isEmpty(videoId)) {
            finish();
            return;
        }
        content = (LinearLayout) findViewById(R.id.detail_content);
        errorView = (LinearLayout) findViewById(R.id.detail_error);
        loading = (ProgressBar) findViewById(R.id.detail_loading);
        errorText = (TextView) findViewById(R.id.detail_error_text);
        titleView = (TextView) findViewById(R.id.detail_title);
        topTitle = (TextView) findViewById(R.id.detail_top_title);
        upView = (TextView) findViewById(R.id.detail_up);
        statsView = (TextView) findViewById(R.id.detail_stats);
        descView = (TextView) findViewById(R.id.detail_desc);
        sectionPages = (TextView) findViewById(R.id.detail_section_pages);
        pagesContainer = (LinearLayout) findViewById(R.id.pages_container);
        playButton = (TextView) findViewById(R.id.btn_play);
        cover = (ImageView) findViewById(R.id.detail_cover);
        btnLike = (TextView) findViewById(R.id.btn_like);
        btnCoin = (TextView) findViewById(R.id.btn_coin);
        btnFav = (TextView) findViewById(R.id.btn_fav);
        btnTriple = (TextView) findViewById(R.id.btn_triple);

        commentsSection = (LinearLayout) findViewById(R.id.comments_section);
        commentsContainer = (LinearLayout) findViewById(R.id.comments_container);
        commentSort = (TextView) findViewById(R.id.comment_sort);
        commentCount = (TextView) findViewById(R.id.comment_count);
        commentsStatus = (TextView) findViewById(R.id.comments_status);
        commentsMore = (TextView) findViewById(R.id.btn_comments_more);
        commentsToggle = (TextView) findViewById(R.id.comments_toggle);

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.detail_retry).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        playButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                play();
            }
        });
        btnLike.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doLike();
            }
        });
        btnCoin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doCoin();
            }
        });
        btnFav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseFavoriteFolder();
            }
        });
        btnTriple.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doTriple();
            }
        });
        commentSort.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                commentMode = commentMode == 2 ? 3 : 2;
                commentSort.setText(commentMode == 2 ? R.string.comments_hot : R.string.comments_latest);
                loadComments(true);
            }
        });
        commentsStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!commentsLoading) {
                    loadComments(commentsContainer.getChildCount() == 0);
                }
            }
        });
        commentsMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!commentsLoading) {
                    loadComments(false);
                }
            }
        });
        commentsToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean collapsed = commentsContainer.getVisibility() == View.VISIBLE;
                commentsContainer.setVisibility(collapsed ? View.GONE : View.VISIBLE);
                commentsStatus.setVisibility(View.GONE);
                commentsMore.setVisibility(collapsed ? View.GONE : View.VISIBLE);
                commentsToggle.setText(collapsed ? "展开" : "收起");
                if (!collapsed && commentsContainer.getChildCount() == 0) {
                    loadComments(true);
                }
            }
        });

        if (Platform.isBasic()) {
            btnFav.setVisibility(View.GONE);
            btnTriple.setVisibility(View.GONE);
            commentsSection.setVisibility(View.GONE);
        } else {
            commentsSection.setVisibility(Prefs.commentsEnabled() ? View.VISIBLE : View.GONE);
        }
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Platform.isBasic()) {
            commentsSection.setVisibility(View.GONE);
            return;
        }
        boolean enabled = Prefs.commentsEnabled();
        commentsSection.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (enabled && video != null && commentsContainer.getChildCount() == 0
                && !commentsLoading) {
            loadComments(true);
        }
    }

    @Override
    protected void onDestroy() {
        if (loadTimeout != null) {
            loadHandler.removeCallbacks(loadTimeout);
        }
        super.onDestroy();
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        content.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        if (loadTimeout != null) {
            loadHandler.removeCallbacks(loadTimeout);
        }
        loadTimeout = new Runnable() {
            @Override
            public void run() {
                if (!isFinishing() && loading.getVisibility() == View.VISIBLE) {
                    loading.setVisibility(View.GONE);
                    errorView.setVisibility(View.VISIBLE);
                    errorText.setText("加载超时，请重试或更换网络");
                }
            }
        };
        loadHandler.postDelayed(loadTimeout, 15000L);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Video v = BiliApi.view(videoId);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            if (loadTimeout != null) {
                                loadHandler.removeCallbacks(loadTimeout);
                            }
                            video = v;
                            bind(v);
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "view failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing()) {
                                return;
                            }
                            if (loadTimeout != null) {
                                loadHandler.removeCallbacks(loadTimeout);
                            }
                            loading.setVisibility(View.GONE);
                            errorView.setVisibility(View.VISIBLE);
                            errorText.setText(R.string.net_error);
                        }
                    });
                }
            }
        }).start();
    }

    private void bind(final Video v) {
        loading.setVisibility(View.GONE);
        errorView.setVisibility(View.GONE);
        content.setVisibility(View.VISIBLE);
        titleView.setText(v.title);
        if (topTitle != null) {
            topTitle.setText(v.title);
        }
        upView.setText(getString(R.string.up, v.author));
        statsView.setText(Ui.formatCount(v.playCount) + " 播放 · "
                + Ui.formatCount(v.danmakuCount) + " 弹幕 · "
                + Ui.formatTime(v.duration * 1000L));
        descView.setText(TextUtils.isEmpty(v.desc) ? "暂无简介" : v.desc.trim());
        if (!(Platform.isBasic() || Prefs.lowPerformance())) {
            ImageLoader.load(cover, BiliApi.thumb(v.pic, 640, 360),
                    getResources().getDisplayMetrics().widthPixels, Ui.dp(this, 180));
        } else {
            cover.setImageDrawable(null);
        }
        playStartMs = startMs;
        buildPages(v);
        if (Prefs.commentsEnabled()) {
            loadComments(true);
        }
    }

    private void buildPages(final Video v) {
        pagesContainer.removeAllViews();
        final List<Video.Page> pages = v.pages;
        if (pages == null || pages.size() <= 1) {
            sectionPages.setVisibility(View.GONE);
            pagesContainer.setVisibility(View.GONE);
            if (pages != null && pages.size() == 1) {
                selectedPage = 0;
            }
            playButton.setText(R.string.play_now);
            return;
        }
        sectionPages.setVisibility(View.VISIBLE);
        pagesContainer.setVisibility(View.VISIBLE);
        selectedPage = 0;
        for (int i = 0; i < pages.size(); i++) {
            final int index = i;
            Video.Page p = pages.get(i);
            TextView row = new TextView(this);
            String part = TextUtils.isEmpty(p.part) ? ("P" + p.page) : p.part;
            row.setText("P" + p.page + "   " + part);
            row.setTextSize(13);
            row.setSingleLine(true);
            row.setEllipsize(TextUtils.TruncateAt.END);
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 6);
            row.setLayoutParams(lp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    selectedPage = index;
                    playStartMs = 0;
                    updatePageStyles();
                    playButton.setText("播放 P" + pages.get(index).page);
                }
            });
            pagesContainer.addView(row);
        }
        updatePageStyles();
        playButton.setText("播放 P" + pages.get(0).page);
    }

    private void updatePageStyles() {
        for (int i = 0; i < pagesContainer.getChildCount(); i++) {
            TextView row = (TextView) pagesContainer.getChildAt(i);
            boolean sel = i == selectedPage;
            row.setBackgroundResource(RetroTheme.drawable(this,
                    sel ? R.attr.retroPageSelectedBg : R.attr.retroPageBg));
            row.setTextColor(sel ? RetroTheme.onAccentColor(this) : RetroTheme.textColor(VideoDetailActivity.this));
        }
    }

    private boolean checkActionLogin() {
        if (!Prefs.isLoggedIn()) {
            Ui.toast(this, R.string.login_first);
            return false;
        }
        if (!BiliApi.hasCsrf()) {
            Ui.toast(this, "需要完整登录（含 bili_jct），请重新扫码登录");
            return false;
        }
        return true;
    }

    private void doLike() {
        if (video == null || liked || !checkActionLogin()) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = BiliApi.like(video.aid);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok) {
                            liked = true;
                            btnLike.setText(R.string.liked);
                            btnLike.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        } else {
                            Ui.toast(VideoDetailActivity.this, R.string.action_fail);
                        }
                    }
                });
            }
        }).start();
    }

    private void doCoin() {
        if (video == null || coined || !checkActionLogin()) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = BiliApi.coin(video.aid);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok) {
                            coined = true;
                            btnCoin.setText(R.string.coined);
                            btnCoin.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        } else {
                            Ui.toast(VideoDetailActivity.this, R.string.action_fail);
                        }
                    }
                });
            }
        }).start();
    }

    private void chooseFavoriteFolder() {
        if (Platform.isBasic() || video == null || faved || !checkActionLogin()) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<BiliApi.FavFolder> folders =
                            BiliApi.favoriteFolders(Prefs.getLoginMid());
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (folders.isEmpty()) {
                                Ui.toast(VideoDetailActivity.this, R.string.no_fav_folder);
                                return;
                            }
                            final String[] items = new String[folders.size()];
                            for (int i = 0; i < folders.size(); i++) {
                                items[i] = folders.get(i).title + "  [" + folders.get(i).count
                                        + " / 1000]" + (folders.get(i).count >= 1000 ? " 已满" : "");
                            }
                            new AlertDialog.Builder(VideoDetailActivity.this)
                                    .setTitle("收藏到（已用 / 默认上限）")
                                    .setItems(items, new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            favoriteTo(folders.get(which).id);
                                        }
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                        }
                    });
                } catch (Exception e) {
                    Log.w(TAG, "folders failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Ui.toast(VideoDetailActivity.this, R.string.action_fail);
                        }
                    });
                }
            }
        }).start();
    }

    private void favoriteTo(final long mediaId) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean ok = BiliApi.favorite(video.aid, mediaId);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (ok) {
                            faved = true;
                            btnFav.setText(R.string.faved);
                            btnFav.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        } else {
                            Ui.toast(VideoDetailActivity.this, R.string.action_fail);
                        }
                    }
                });
            }
        }).start();
    }

    private void doTriple() {
        if (Platform.isBasic() || video == null || !checkActionLogin()) {
            return;
        }
        Ui.toast(this, "正在三连…");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean l = BiliApi.like(video.aid);
                final boolean c = BiliApi.coin(video.aid);
                boolean f = false;
                try {
                    List<BiliApi.FavFolder> folders =
                            BiliApi.favoriteFolders(Prefs.getLoginMid());
                    if (!folders.isEmpty()) {
                        f = BiliApi.favorite(video.aid, folders.get(0).id);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "triple fav failed", e);
                }
                final boolean ff = f;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (l) {
                            liked = true;
                            btnLike.setText(R.string.liked);
                            btnLike.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        }
                        if (c) {
                            coined = true;
                            btnCoin.setText(R.string.coined);
                            btnCoin.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        }
                        if (ff) {
                            faved = true;
                            btnFav.setText(R.string.faved);
                            btnFav.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                        }
                        if (l && c && ff) {
                            Ui.toast(VideoDetailActivity.this, "三连成功");
                        } else if (l || c) {
                            Ui.toast(VideoDetailActivity.this, "点赞/投币成功，收藏未完成");
                        } else {
                            Ui.toast(VideoDetailActivity.this, R.string.action_fail);
                        }
                    }
                });
            }
        }).start();
    }

    private void play() {
        if (video == null) {
            return;
        }
        long cid = video.cid;
        String part = video.title;
        if (video.pages != null && !video.pages.isEmpty()) {
            int index = selectedPage;
            if (index < 0 || index >= video.pages.size()) {
                index = 0;
            }
            Video.Page p = video.pages.get(index);
            cid = p.cid;
            if (!TextUtils.isEmpty(p.part)) {
                part = p.part;
            }
        }
        if (cid == 0) {
            Ui.toast(this, "无法获取视频 CID");
            return;
        }
        Prefs.addHistory(video);
        Intent i = new Intent(this, com.opb.player.PlayerActivity.class);
        i.putExtra("bvid", video.bvid);
        i.putExtra("aid", video.aid);
        i.putExtra("cid", cid);
        i.putExtra("title", video.title);
        i.putExtra("part", part);
        i.putExtra("duration", video.duration);
        i.putExtra("startMs", playStartMs);
        if (video.pages != null && video.pages.size() > 0) {
            int count = video.pages.size();
            long[] cids = new long[count];
            String[] parts = new String[count];
            int[] numbers = new int[count];
            int[] durations = new int[count];
            for (int p = 0; p < count; p++) {
                Video.Page pg = video.pages.get(p);
                cids[p] = pg.cid;
                parts[p] = pg.part;
                numbers[p] = pg.page;
                durations[p] = pg.duration;
            }
            i.putExtra("pageCids", cids);
            i.putExtra("pageParts", parts);
            i.putExtra("pageNumbers", numbers);
            i.putExtra("pageDurations", durations);
            i.putExtra("pageIndex", selectedPage);
        }
        startActivity(i);
    }

    private void loadComments(final boolean reset) {
        if (video == null || video.aid == 0 || !Prefs.commentsEnabled()) {
            return;
        }
        if (commentsLoading) {
            return;
        }
        commentsLoading = true;
        if (reset) {
            commentNext = "";
            commentsEnd = false;
            commentsContainer.removeAllViews();
            commentCount.setText("");
            commentsStatus.setVisibility(View.VISIBLE);
            commentsStatus.setText(R.string.comments_loading);
            commentsMore.setVisibility(View.GONE);
        }
        commentsMore.setVisibility(View.GONE);
        final int mode = commentMode;
        final String offset = reset ? "" : commentNext;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final BiliApi.CommentPage page = BiliApi.comments(video.aid, mode, offset,
                            "https://www.bilibili.com/video/" + video.bvid);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            commentsLoading = false;
                            if (isFinishing()) {
                                return;
                            }
                            commentNext = page.nextOffset;
                            commentsEnd = page.end;
                            if (page.total > 0) {
                                commentCount.setText(getString(R.string.comments_total,
                                        Ui.formatCount(page.total)));
                            }
                            int before = commentsContainer.getChildCount();
                            for (Comment c : page.comments) {
                                addCommentRow(c);
                            }
                            if (commentsContainer.getChildCount() == 0) {
                                commentsStatus.setVisibility(View.VISIBLE);
                                commentsStatus.setText(R.string.comments_empty);
                            } else if (before == 0) {
                                commentsStatus.setVisibility(View.GONE);
                            }
                            boolean more = !commentsEnd && !TextUtils.isEmpty(commentNext)
                                    && page.comments.size() > 0;
                            commentsMore.setVisibility(more ? View.VISIBLE : View.GONE);
                        }
                    });
                } catch (final Exception e) {
                    Log.w(TAG, "comments failed", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            commentsLoading = false;
                            if (isFinishing()) {
                                return;
                            }
                            commentsStatus.setVisibility(View.VISIBLE);
                            commentsStatus.setText("评论加载失败，点此重试");
                            commentsMore.setVisibility(View.GONE);
                        }
                    });
                }
            }
        }).start();
    }

    private void addCommentRow(Comment c) {
        if (commentsContainer.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(RetroTheme.borderColor(this));
            commentsContainer.addView(divider, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
        }
        View row = LayoutInflater.from(this).inflate(R.layout.item_comment, commentsContainer, false);
        ImageView avatar = (ImageView) row.findViewById(R.id.comment_avatar);
        TextView name = (TextView) row.findViewById(R.id.comment_name);
        TextView time = (TextView) row.findViewById(R.id.comment_time);
        TextView text = (TextView) row.findViewById(R.id.comment_text);
        TextView like = (TextView) row.findViewById(R.id.comment_like);
        final TextView replies = (TextView) row.findViewById(R.id.comment_replies);
        final LinearLayout replyBox = (LinearLayout) row.findViewById(R.id.comment_reply_box);
        name.setText(c.author);
        if (c.mid > 0) {
            name.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent i = new Intent(VideoDetailActivity.this, UserSpaceActivity.class);
                    i.putExtra("mid", c.mid);
                    startActivity(i);
                }
            });
        }
        time.setText(formatCommentTime(c.ctime));
        text.setText(c.message);
        like.setText(c.like > 0 ? "赞 " + Ui.formatCount(c.like) : "");
        if (c.replyCount > 0) {
            replies.setVisibility(View.VISIBLE);
            replies.setText(getString(R.string.comment_replies, c.replyCount));
        }
        if (!(Platform.isBasic() || Prefs.lowPerformance())) {
            ImageLoader.load(avatar, BiliApi.thumb(c.avatar, 68, 68),
                    Ui.dp(this, 34), Ui.dp(this, 34));
        }
        if (c.replyCount > 0) {
            final Comment comment = c;
            View.OnClickListener openReplies = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggleReplies(comment, replies, replyBox);
                }
            };
            row.setOnClickListener(openReplies);
            replies.setOnClickListener(openReplies);
        }
        commentsContainer.addView(row);
    }

    /** Replies expand/collapse inline; no popup. */
    private void toggleReplies(final Comment c, final TextView label, final LinearLayout box) {
        if (video == null) {
            return;
        }
        if (box.getChildCount() > 0) {
            boolean show = box.getVisibility() != View.VISIBLE;
            box.setVisibility(show ? View.VISIBLE : View.GONE);
            label.setText(show ? "收起回复" : getString(R.string.comment_replies, c.replyCount));
            return;
        }
        if ("loading".equals(box.getTag())) {
            return;
        }
        box.setTag("loading");
        box.setVisibility(View.VISIBLE);
        final TextView loading = new TextView(this);
        loading.setText("加载回复…");
        loading.setTextColor(RetroTheme.textColor(this));
        loading.setTextSize(12);
        loading.setPadding(0, 4, 0, 4);
        box.addView(loading);
        final long aid = video.aid;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Comment> list;
                Exception error = null;
                try {
                    list = BiliApi.replies(aid, c.rpid, 1);
                } catch (Exception e) {
                    error = e;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            box.setTag(null);
                            box.removeAllViews();
                            box.setVisibility(View.GONE);
                            label.setText(getString(R.string.comment_replies, c.replyCount));
                            Ui.toast(VideoDetailActivity.this, "回复加载失败");
                        }
                    });
                    return;
                }
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        box.setTag(null);
                        box.removeAllViews();
                        if (list.isEmpty()) {
                            box.setVisibility(View.GONE);
                            label.setText("没有更多回复");
                            return;
                        }
                        int count = Math.min(10, list.size());
                        for (int i = 0; i < count; i++) {
                            Comment r = list.get(i);
                            TextView tv = new TextView(VideoDetailActivity.this);
                            tv.setText(r.author + "：" + r.message);
                            tv.setTextColor(RetroTheme.textColor(VideoDetailActivity.this));
                            tv.setTextSize(12);
                            tv.setPadding(0, 4, 0, 4);
                            box.addView(tv);
                        }
                        if (list.size() >= 10) {
                            TextView more = new TextView(VideoDetailActivity.this);
                            more.setText("仅显示前 10 条回复");
                            more.setTextColor(RetroTheme.textDimColor(VideoDetailActivity.this));
                            more.setTextSize(10);
                            more.setPadding(0, 4, 0, 0);
                            box.addView(more);
                        }
                        box.setVisibility(View.VISIBLE);
                        label.setText("收起回复");
                    }
                });
            }
        }).start();
    }

    private String formatCommentTime(long seconds) {
        if (seconds <= 0) {
            return "";
        }
        try {
            SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
            return f.format(new Date(seconds * 1000L));
        } catch (Exception e) {
            return "";
        }
    }
}
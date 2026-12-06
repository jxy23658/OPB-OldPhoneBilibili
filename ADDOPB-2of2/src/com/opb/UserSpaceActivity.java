package com.opb;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.opb.api.BiliApi;
import com.opb.api.Http;

import java.util.ArrayList;
import java.util.List;

/** Another user's (or your own) profile plus their public uploads. */
public class UserSpaceActivity extends Activity {
    private static final String TAG = "UserSpace";

    private long mid;
    private boolean self;
    private ImageView avatar;
    private TextView name;
    private TextView level;
    private TextView vip;
    private TextView stats;
    private TextView sign;
    private TextView count;
    private ListView list;
    private ProgressBar loading;
    private TextView empty;
    private final ArrayList<Video> videos = new ArrayList<Video>();
    private VideoAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Platform.isBasic()) {
            Ui.toast(this, "Android 2.3 基础模式不支持用户主页");
            finish();
            return;
        }
        Http.init(this);
        RetroTheme.apply(this);
        RetroTheme.applyOrientation(this);
        setContentView(R.layout.activity_user);
        RetroTheme.tintBack(this);

        mid = getIntent().getLongExtra("mid", 0);
        if (mid == 0) {
            finish();
            return;
        }
        self = mid == Prefs.getLoginMid();
        avatar = (ImageView) findViewById(R.id.space_avatar);
        name = (TextView) findViewById(R.id.space_name);
        level = (TextView) findViewById(R.id.space_level);
        vip = (TextView) findViewById(R.id.space_vip);
        stats = (TextView) findViewById(R.id.space_stats);
        sign = (TextView) findViewById(R.id.space_sign);
        count = (TextView) findViewById(R.id.space_count);
        list = (ListView) findViewById(R.id.space_list);
        loading = (ProgressBar) findViewById(R.id.space_loading);
        empty = (TextView) findViewById(R.id.space_empty);
        ((TextView) findViewById(R.id.space_top_title)).setText(
                self ? R.string.my_space : R.string.user_space);

        adapter = new VideoAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < videos.size()) {
                    Video v = videos.get(position);
                    Intent i = new Intent(UserSpaceActivity.this, VideoDetailActivity.class);
                    i.putExtra("bvid", v.bvid);
                    i.putExtra("title", v.title);
                    startActivity(i);
                }
            }
        });
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.space_refresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });
        load();
    }

    private void load() {
        loading.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                BiliApi.UserCard card = null;
                List<Video> listData = null;
                Exception videoError = null;
                try {
                    card = BiliApi.userCard(mid);
                } catch (Exception e) {
                    Log.w(TAG, "card failed", e);
                }
                try {
                    listData = BiliApi.userVideos(mid, 1);
                } catch (Exception e) {
                    videoError = e;
                    Log.w(TAG, "videos failed", e);
                }
                final BiliApi.UserCard fCard = card;
                final List<Video> fVideos = listData;
                final Exception fError = videoError;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        loading.setVisibility(View.GONE);
                        updateProfile(fCard);
                        videos.clear();
                        if (fVideos != null) {
                            videos.addAll(fVideos);
                        }
                        adapter.notifyDataSetChanged();
                        count.setText(videos.size() + " 个视频");
                        if (videos.isEmpty()) {
                            empty.setVisibility(View.VISIBLE);
                            empty.setText(fError == null ? R.string.space_empty
                                    : R.string.space_load_fail);
                            list.setVisibility(View.GONE);
                        } else {
                            empty.setVisibility(View.GONE);
                            list.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        }).start();
    }

    private void updateProfile(BiliApi.UserCard card) {
        if (card == null) {
            return;
        }
        name.setText(card.name);
        level.setText(getString(R.string.my_level, card.level));
        if (card.level <= 0) {
            level.setVisibility(View.GONE);
        }
        vip.setText(card.verify);
        stats.setText(getString(R.string.my_stats, Ui.formatCount(card.following),
                Ui.formatCount(card.fans), Ui.formatCount(card.videos)));
        sign.setText(TextUtils.isEmpty(card.sign) ? getString(R.string.my_sign_empty) : card.sign);
        if (!(Platform.isBasic() || Prefs.lowPerformance())) {
            ImageLoader.load(avatar, BiliApi.thumb(card.face, 120, 120),
                    Ui.dp(this, 60), Ui.dp(this, 60));
        } else {
            avatar.setImageResource(R.drawable.ic_avatar_default);
        }
    }

    private final class VideoAdapter extends BaseAdapter {
        private final LayoutInflater inflater = LayoutInflater.from(UserSpaceActivity.this);

        @Override
        public int getCount() {
            return videos.size();
        }

        @Override
        public Object getItem(int position) {
            return videos.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            if (convertView == null) {
                convertView = inflater.inflate(R.layout.item_video, parent, false);
                h = new Holder();
                h.cover = (ImageView) convertView.findViewById(R.id.item_cover);
                h.title = (TextView) convertView.findViewById(R.id.item_title);
                h.up = (TextView) convertView.findViewById(R.id.item_up);
                h.meta = (TextView) convertView.findViewById(R.id.item_meta);
                h.duration = (TextView) convertView.findViewById(R.id.item_duration);
                convertView.setTag(h);
            } else {
                h = (Holder) convertView.getTag();
            }
            Video v = videos.get(position);
            h.title.setText(v.title);
            h.up.setText("UP主 · " + (TextUtils.isEmpty(v.author) ? name.getText() : v.author));
            h.meta.setText(Ui.formatCount(v.playCount) + " 播放  ·  "
                    + Ui.formatCount(v.danmakuCount) + " 弹幕");
            h.duration.setText(Ui.formatTime(v.duration * 1000L));
            if (!(Platform.isBasic() || Prefs.lowPerformance())) {
                ImageLoader.load(h.cover, BiliApi.thumb(v.pic, 240, 135),
                        Ui.dp(UserSpaceActivity.this, 112), Ui.dp(UserSpaceActivity.this, 63));
            } else {
                h.cover.setImageDrawable(null);
            }
            return convertView;
        }
    }

    private static final class Holder {
        ImageView cover;
        TextView title;
        TextView up;
        TextView meta;
        TextView duration;
    }
}
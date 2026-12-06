package com.opb.player;

import android.util.Log;
import android.util.Xml;

import com.opb.api.BiliApi;
import com.opb.api.Http;

import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Loads segmented danmaku (protobuf) with an XML fallback. */
public class DanmakuLoader {
    private static final String TAG = "DanmakuLoader";

    public interface Callback {
        void onBatch(List<DanmakuItem> items);

        void onDone(int total);
    }

    private final long aid;
    private final long cid;
    private final int durationSec;
    private final Callback callback;
    private volatile boolean stopped;

    public DanmakuLoader(long aid, long cid, int durationSec, Callback callback) {
        this.aid = aid;
        this.cid = cid;
        this.durationSec = durationSec;
        this.callback = callback;
    }

    public void stop() {
        stopped = true;
    }

    public void start() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                load();
            }
        }).start();
    }

    private void load() {
        int total = 0;
        boolean any = false;
        int max = durationSec > 0 ? Math.min(20, (durationSec + 359) / 360) : 12;
        for (int i = 1; i <= max && !stopped; i++) {
            try {
                byte[] data = BiliApi.danmakuSegment(aid, cid, i);
                if (data == null) {
                    break;
                }
                List<DanmakuItem> batch = DanmakuParser.parse(data);
                any = true;
                total += batch.size();
                if (!batch.isEmpty() && !stopped) {
                    callback.onBatch(batch);
                }
            } catch (Exception e) {
                Log.w(TAG, "segment " + i + " failed", e);
                break;
            }
        }
        if (!any && !stopped) {
            total += loadXml();
        }
        if (!stopped) {
            callback.onDone(total);
        }
    }

    private int loadXml() {
        InputStream in = null;
        int count = 0;
        try {
            in = Http.openStream("https://comment.bilibili.com/" + cid + ".xml",
                    "https://www.bilibili.com/");
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(in, null);
            ArrayList<DanmakuItem> batch = new ArrayList<DanmakuItem>();
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT && !stopped) {
                if (event == XmlPullParser.START_TAG && "d".equals(parser.getName())) {
                    String p = parser.getAttributeValue(null, "p");
                    String text = parser.nextText();
                    DanmakuItem item = parseXmlItem(p, text);
                    if (item != null) {
                        batch.add(item);
                        count++;
                        if (batch.size() >= 500) {
                            callback.onBatch(new ArrayList<DanmakuItem>(batch));
                            batch.clear();
                        }
                        if (count >= 8000) {
                            break;
                        }
                    }
                }
                event = parser.next();
            }
            if (!batch.isEmpty() && !stopped) {
                callback.onBatch(batch);
            }
        } catch (Exception e) {
            Log.w(TAG, "xml fallback failed", e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
        return count;
    }

    private DanmakuItem parseXmlItem(String p, String text) {
        if (p == null || text == null) {
            return null;
        }
        String[] fields = p.split(",");
        if (fields.length < 4) {
            return null;
        }
        try {
            DanmakuItem item = new DanmakuItem();
            item.timeMs = (long) (Double.parseDouble(fields[0]) * 1000.0);
            item.mode = Integer.parseInt(fields[1]);
            item.fontSize = Integer.parseInt(fields[2]);
            item.color = Integer.parseInt(fields[3]);
            item.text = text;
            if (item.mode < 1 || item.mode > 5 || item.text.length() == 0) {
                return null;
            }
            return item;
        } catch (Exception e) {
            return null;
        }
    }
}
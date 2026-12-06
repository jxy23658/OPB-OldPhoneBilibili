package com.opb.player;

import java.util.ArrayList;
import java.util.List;

/** Pure-Java protobuf reader for Bilibili's DmSegMobileReply. */
public final class DanmakuParser {
    private DanmakuParser() {
    }

    public static List<DanmakuItem> parse(byte[] data) {
        ArrayList<DanmakuItem> out = new ArrayList<DanmakuItem>();
        if (data == null) {
            return out;
        }
        int pos = 0;
        while (pos < data.length) {
            long key = readVarint(data, pos);
            if (key < 0) {
                break;
            }
            int field = (int) (key >>> 3);
            int wire = (int) (key & 7);
            pos += varintSize(data, pos);
            if (wire == 0) {
                readVarint(data, pos);
                pos += varintSize(data, pos);
            } else if (wire == 2) {
                long len = readVarint(data, pos);
                if (len < 0) {
                    break;
                }
                int size = (int) len;
                pos += varintSize(data, pos);
                if (pos + size > data.length) {
                    break;
                }
                if (field == 1) {
                    DanmakuItem item = parseElement(data, pos, pos + size);
                    if (item != null) {
                        out.add(item);
                        if (out.size() >= 4000) {
                            break;
                        }
                    }
                }
                pos += size;
            } else if (wire == 5) {
                pos += 4;
            } else if (wire == 1) {
                pos += 8;
            } else {
                break;
            }
        }
        return out;
    }

    private static DanmakuItem parseElement(byte[] buf, int start, int end) {
        long time = 0;
        int mode = 1;
        int color = 0xFFFFFF;
        int fontSize = 25;
        String text = null;
        int pos = start;
        while (pos < end) {
            long key = readVarint(buf, pos);
            if (key < 0) {
                break;
            }
            int field = (int) (key >>> 3);
            int wire = (int) (key & 7);
            pos += varintSize(buf, pos);
            if (wire == 0) {
                long value = readVarint(buf, pos);
                pos += varintSize(buf, pos);
                if (field == 2) {
                    time = value;
                } else if (field == 3) {
                    mode = (int) value;
                } else if (field == 4) {
                    fontSize = (int) value;
                } else if (field == 5) {
                    color = (int) value;
                }
            } else if (wire == 2) {
                long len = readVarint(buf, pos);
                pos += varintSize(buf, pos);
                int size = (int) len;
                if (size < 0 || pos + size > end) {
                    break;
                }
                if (field == 7) {
                    try {
                        text = new String(buf, pos, size, "UTF-8");
                    } catch (Exception e) {
                        text = null;
                    }
                }
                pos += size;
            } else if (wire == 5) {
                pos += 4;
            } else if (wire == 1) {
                pos += 8;
            } else {
                break;
            }
        }
        if (text == null || text.length() == 0 || mode < 1 || mode > 5) {
            return null;
        }
        if (text.length() > 160) {
            text = text.substring(0, 160);
        }
        DanmakuItem item = new DanmakuItem();
        item.timeMs = time;
        item.mode = mode;
        item.color = color & 0xFFFFFF;
        item.fontSize = fontSize;
        item.text = text;
        return item;
    }

    private static int varintSize(byte[] data, int pos) {
        int n = 1;
        while (pos + n - 1 < data.length && (data[pos + n - 1] & 0x80) != 0) {
            n++;
            if (n > 10) {
                break;
            }
        }
        return n;
    }

    private static long readVarint(byte[] data, int pos) {
        long value = 0;
        int shift = 0;
        while (pos < data.length && shift < 64) {
            int b = data[pos++] & 0xFF;
            value |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
            shift += 7;
        }
        return -1;
    }
}
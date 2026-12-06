package com.opb.qr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

/** Renders a QR code to a bitmap with a quiet zone. */
public final class QrCodeBitmap {
    private QrCodeBitmap() {
    }

    public static Bitmap encode(String text, int sizePx) {
        try {
            QrCode qr = QrCode.encodeText(text, QrCode.Ecc.MEDIUM);
            int border = 4;
            int modules = qr.size + border * 2;
            int scale = Math.max(1, sizePx / modules);
            int size = modules * scale;
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.drawColor(Color.WHITE);
            Paint paint = new Paint();
            paint.setColor(Color.BLACK);
            paint.setStyle(Paint.Style.FILL);
            for (int y = 0; y < qr.size; y++) {
                for (int x = 0; x < qr.size; x++) {
                    if (qr.getModule(x, y)) {
                        int left = (x + border) * scale;
                        int top = (y + border) * scale;
                        canvas.drawRect(left, top, left + scale, top + scale, paint);
                    }
                }
            }
            return bmp;
        } catch (Throwable e) {
            return null;
        }
    }
}
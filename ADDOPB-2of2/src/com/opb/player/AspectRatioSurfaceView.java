package com.opb.player;

import android.content.Context;
import android.util.AttributeSet;
import android.view.SurfaceView;

/** SurfaceView that keeps the video aspect ratio inside a larger black area. */
public class AspectRatioSurfaceView extends SurfaceView {
    private int videoWidth;
    private int videoHeight;

    public AspectRatioSurfaceView(Context context) {
        super(context);
    }

    public AspectRatioSurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setVideoSize(int width, int height) {
        if (width > 0 && height > 0 && (width != videoWidth || height != videoHeight)) {
            videoWidth = width;
            videoHeight = height;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (videoWidth > 0 && videoHeight > 0) {
            float ratio = videoWidth / (float) videoHeight;
            int nw = w;
            int nh = (int) (w / ratio);
            if (nh > h) {
                nh = h;
                nw = (int) (h * ratio);
            }
            setMeasuredDimension(nw, nh);
        } else {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        }
    }
}
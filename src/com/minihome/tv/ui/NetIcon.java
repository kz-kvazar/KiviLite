package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Значок сети: кабель, Wi-Fi или «нет сети».
 */
public final class NetIcon extends IconView {

    private int kind = 0;

    NetIcon(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void set(int k) {
        if (kind != k) {
            kind = k;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        Paint p = paint;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setShadowLayer(dp(2.5f), 0, 0, 0xE6000000);
        cv.scale(0.86f, 0.86f, w * 0.5f, h * 0.5f);

        if (kind == 2) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, h * 0.17f));
            p.setColor(0xFF4FD08A);
            path.reset();
            path.moveTo(w * 0.03f, h * 0.64f);
            path.lineTo(w * 0.24f, h * 0.64f);
            path.cubicTo(w * 0.35f, h * 0.64f, w * 0.35f, h * 0.42f, w * 0.46f, h * 0.42f);
            path.lineTo(w * 0.60f, h * 0.42f);
            cv.drawPath(path, p);

            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFDCE9F7);
            float r = h * 0.09f;
            cv.drawRoundRect(rect(w * 0.58f, h * 0.25f, w * 0.97f, h * 0.59f), r, r, p);
            p.setColor(0xFFFFC24D);
            cv.drawRect(w * 0.91f, h * 0.31f, w * 0.97f, h * 0.53f, p);
            p.setColor(0xFF9BE8B8);
            cv.drawRoundRect(rect(w * 0.66f, h * 0.12f, w * 0.80f, h * 0.27f), r * 0.8f, r * 0.8f, p);
            return;
        }

        if (kind == 1) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(3f, h * 0.14f));
            p.setColor(0xFF4FD08A);
            float cx = w / 2f, cy = h * 0.94f;
            for (int i = 3; i >= 1; i--) {
                float rr = i * h * 0.27f;
                cv.drawArc(rect(cx - rr, cy - rr, cx + rr, cy + rr), 210, 120, false, p);
            }
            p.setStyle(Paint.Style.FILL);
            cv.drawCircle(cx, cy - h * 0.06f, Math.max(3f, h * 0.13f), p);
            return;
        }

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(3f, h * 0.13f));
        p.setColor(0xFF8A94A6);
        float rr = Math.min(w, h) * 0.32f;
        cv.drawCircle(w / 2f, h / 2f, rr, p);
        cv.drawLine(w * 0.30f, h * 0.70f, w * 0.70f, h * 0.30f, p);
    }
}

package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Крупный значок источника (ТВ, HDMI, настройки и т.д.), нарисованный кодом.
 */
public final class TileIcon extends IconView {

    private final int kind;
    private final int accent;
    private float hdmiBaselineOffset;
    private boolean gearReady;

    TileIcon(Context c, int kind, int accent) {
        super(c);
        this.kind = kind;
        this.accent = accent;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        if (kind == 1) {
            paint.setTextSize(h * 0.34f);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            Paint.FontMetrics fm = paint.getFontMetrics();
            hdmiBaselineOffset = -(fm.ascent + fm.descent) / 2f;
            paint.setTypeface(Typeface.DEFAULT);
        } else if (kind == 2) {
            buildGearPath(w, h);
        }
    }

    private void buildGearPath(float w, float h) {
        float cx = w * 0.5f, cy = h * 0.5f;
        float m = Math.min(w, h);
        int teeth = 8;
        float rTip = m * 0.46f, rRoot = m * 0.33f;
        float step = (float) (Math.PI * 2 / teeth), flank = step * 0.19f;
        path.reset();
        for (int i = 0; i < teeth; i++) {
            float a = i * step;
            float v1 = a - step * 0.30f, t1 = a - flank, t2 = a + flank, v2 = a + step * 0.30f;
            float x1 = cx + (float) Math.cos(v1) * rRoot, y1 = cy + (float) Math.sin(v1) * rRoot;
            float x2 = cx + (float) Math.cos(t1) * rTip, y2 = cy + (float) Math.sin(t1) * rTip;
            float x3 = cx + (float) Math.cos(t2) * rTip, y3 = cy + (float) Math.sin(t2) * rTip;
            float x4 = cx + (float) Math.cos(v2) * rRoot, y4 = cy + (float) Math.sin(v2) * rRoot;
            if (i == 0) path.moveTo(x1, y1); else path.lineTo(x1, y1);
            path.lineTo(x2, y2); path.lineTo(x3, y3); path.lineTo(x4, y4);
        }
        path.close();
        gearReady = true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float m = Math.min(w, h);
        int light = 0xFFEAF2FB;
        paint.setStyle(Paint.Style.FILL);

        switch (kind) {
            case 0:
                paint.setColor(accent);
                canvas.drawRoundRect(rect(w * 0.13f, h * 0.22f, w * 0.87f, h * 0.68f), dp(6), dp(6), paint);
                paint.setColor(light);
                canvas.drawRoundRect(rect(w * 0.19f, h * 0.28f, w * 0.81f, h * 0.62f), dp(4), dp(4), paint);
                paint.setColor(accent);
                canvas.drawRoundRect(rect(w * 0.40f, h * 0.70f, w * 0.60f, h * 0.76f), dp(2), dp(2), paint);
                canvas.drawRoundRect(rect(w * 0.26f, h * 0.77f, w * 0.74f, h * 0.84f), dp(3), dp(3), paint);
                break;

            case 1: {
                paint.setColor(accent);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(h * 0.34f);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText("HDMI", cx, cy + hdmiBaselineOffset, paint);
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setTypeface(Typeface.DEFAULT);
                break;
            }

            case 2: {
                if (!gearReady) buildGearPath(w, h);
                paint.setColor(accent);
                canvas.drawPath(path, paint);
                paint.setColor(light);
                canvas.drawCircle(cx, cy, m * 0.14f, paint);
                break;
            }

            case 3:
                paint.setColor(accent);
                canvas.drawRoundRect(rect(w * 0.22f, h * 0.36f, w * 0.78f, h * 0.74f), dp(9), dp(9), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, dp(3f)));
                canvas.drawLine(w * 0.36f, h * 0.36f, w * 0.29f, h * 0.22f, paint);
                canvas.drawLine(w * 0.64f, h * 0.36f, w * 0.71f, h * 0.22f, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(light);
                canvas.drawCircle(w * 0.38f, h * 0.53f, m * 0.055f, paint);
                canvas.drawCircle(w * 0.62f, h * 0.53f, m * 0.055f, paint);
                break;

            case 4:
                for (int i = 0; i < 3; i++) {
                    float y = h * (0.34f + i * 0.16f);
                    paint.setColor(light);
                    canvas.drawRoundRect(rect(w * 0.26f, y - dp(1.6f), w * 0.74f, y + dp(1.6f)), dp(1.6f), dp(1.6f), paint);
                    paint.setColor(accent);
                    canvas.drawCircle(w * (0.40f + i * 0.11f), y, dp(4.2f), paint);
                }
                break;

            default: {
                float len = m * 1.25f;
                float th = m * 0.50f;
                float x0 = cx - len / 2f, y0 = cy - th / 2f;
                float plug = len * 0.30f;
                paint.setColor(0xFFB9C6D8);
                canvas.drawRoundRect(rect(x0, y0 + th * 0.16f, x0 + plug, y0 + th * 0.84f), dp(2), dp(2), paint);
                paint.setColor(light);
                canvas.drawRect(x0 + plug * 0.14f, y0 + th * 0.30f, x0 + plug * 0.86f, y0 + th * 0.40f, paint);
                canvas.drawRect(x0 + plug * 0.14f, y0 + th * 0.60f, x0 + plug * 0.86f, y0 + th * 0.70f, paint);
                paint.setColor(accent);
                canvas.drawRoundRect(rect(x0 + plug, y0, x0 + len, y0 + th), th * 0.22f, th * 0.22f, paint);
                paint.setColor(light);
                canvas.drawRoundRect(rect(x0 + plug + len * 0.06f, y0 + th * 0.26f,
                        x0 + len * 0.62f, y0 + th * 0.44f), dp(2), dp(2), paint);
                paint.setColor(0xFF1E2733);
                canvas.drawCircle(x0 + len * 0.87f, cy, th * 0.14f, paint);
                break;
            }
        }
    }
}

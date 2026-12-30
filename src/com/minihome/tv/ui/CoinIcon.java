package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Значок валюты, нарисованный кодом: доллар, евро, биткоин или эфириум.
 */
public final class CoinIcon extends IconView {

    private final int kind;

    CoinIcon(Context c, int kind) {
        super(c);
        this.kind = kind;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(Math.max(2f, dp(1.6f)));

        if (kind == 2) {
            paint.setColor(0xFFF0A94A);
            canvas.drawLine(w * 0.30f, h * 0.20f, w * 0.30f, h * 0.80f, paint);
            canvas.drawArc(rect(w * 0.24f, h * 0.16f, w * 0.86f, h * 0.52f), -90f, 190f, false, paint);
            canvas.drawArc(rect(w * 0.24f, h * 0.48f, w * 0.86f, h * 0.84f), -90f, 190f, false, paint);
            canvas.drawLine(w * 0.44f, h * 0.10f, w * 0.44f, h * 0.24f, paint);
            canvas.drawLine(w * 0.60f, h * 0.10f, w * 0.60f, h * 0.24f, paint);
            canvas.drawLine(w * 0.44f, h * 0.76f, w * 0.44f, h * 0.90f, paint);
            canvas.drawLine(w * 0.60f, h * 0.76f, w * 0.60f, h * 0.90f, paint);
            return;
        }

        if (kind == 3) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFA9B4FF);
            path.reset();
            path.moveTo(cx, h * 0.08f); path.lineTo(w * 0.84f, h * 0.54f);
            path.lineTo(cx, h * 0.71f); path.lineTo(w * 0.16f, h * 0.54f); path.close();
            canvas.drawPath(path, paint);
            paint.setColor(0xFF7C89E8);
            path.reset();
            path.moveTo(cx, h * 0.79f); path.lineTo(w * 0.84f, h * 0.62f);
            path.lineTo(cx, h * 0.95f); path.lineTo(w * 0.16f, h * 0.62f); path.close();
            canvas.drawPath(path, paint);
            return;
        }

        paint.setColor(kind == 0 ? 0xFF8FD48F : 0xFF9FC0E8);
        canvas.drawCircle(cx, cy, Math.min(w, h) * 0.44f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(h * 0.60f);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        float off = (paint.descent() + paint.ascent()) / 2f;
        canvas.drawText(kind == 0 ? "$" : "€", cx, cy - off, paint);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(false);
    }
}

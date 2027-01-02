package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import com.minihome.tv.weather.WeatherEffects;

/**
 * Значок погоды: солнце, облако, дождь, гроза или снег.
 */
public final class WeatherIcon extends IconView {

    private static final float[] RAY_COS = {1f, 0.70710678f, 0f, -0.70710678f, -1f, -0.70710678f, 0f, 0.70710678f};
    private static final float[] RAY_SIN = {0f, 0.70710678f, 1f, 0.70710678f, 0f, -0.70710678f, -1f, -0.70710678f};

    private int code = -1;

    WeatherIcon(Context c) {
        super(c);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setCode(int c) {
        if (code != c) {
            code = c;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (code < 0) return;
        float w = getWidth(), h = getHeight();
        canvas.scale(0.84f, 0.84f, w * 0.5f, h * 0.5f);
        float m = Math.min(w, h);
        boolean sun = WeatherEffects.isSun(code);
        boolean rain = WeatherEffects.isRain(code);
        boolean snow = WeatherEffects.isSnow(code);
        boolean storm = WeatherEffects.isStorm(code);

        if (sun && !rain && !snow && !storm) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFC24D);
            float cx = w * 0.5f, cy = h * 0.5f;
            canvas.drawCircle(cx, cy, m * 0.24f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, m * 0.075f));
            float r1 = m * 0.33f, r2 = m * 0.46f;
            for (int i = 0; i < 8; i++) {
                float cs = RAY_COS[i], sn = RAY_SIN[i];
                canvas.drawLine(cx + cs * r1, cy + sn * r1, cx + cs * r2, cy + sn * r2, paint);
            }
            return;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFDCE9F7);
        float cy = h * 0.50f;
        canvas.drawCircle(w * 0.36f, cy, w * 0.15f, paint);
        canvas.drawCircle(w * 0.56f, cy - h * 0.08f, w * 0.21f, paint);
        canvas.drawCircle(w * 0.75f, cy, w * 0.15f, paint);
        canvas.drawRect(w * 0.36f, cy, w * 0.75f, cy + w * 0.15f, paint);

        if (rain || storm) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, m * 0.06f));
            paint.setColor(storm ? 0xFFFFD84D : 0xFF7FC8FF);
            for (int i = 0; i < 3; i++) {
                float x = w * (0.36f + i * 0.16f);
                canvas.drawLine(x, cy + w * 0.22f, x - w * 0.05f, cy + w * 0.38f, paint);
            }
            if (storm) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFB733);
                path.reset();
                path.moveTo(w * 0.52f, cy + w * 0.20f);
                path.lineTo(w * 0.41f, cy + w * 0.46f);
                path.lineTo(w * 0.50f, cy + w * 0.46f);
                path.lineTo(w * 0.43f, cy + w * 0.64f);
                path.lineTo(w * 0.62f, cy + w * 0.36f);
                path.lineTo(w * 0.53f, cy + w * 0.36f);
                path.close();
                canvas.drawPath(path, paint);
            }
            return;
        }
        if (snow) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, m * 0.05f));
            paint.setColor(0xFFFFFFFF);
            for (int i = 0; i < 3; i++) {
                float x = w * (0.38f + i * 0.16f), y = cy + w * 0.30f;
                canvas.drawLine(x, y - w * 0.07f, x, y + w * 0.07f, paint);
                canvas.drawLine(x - w * 0.06f, y, x + w * 0.06f, y, paint);
            }
        }
    }
}

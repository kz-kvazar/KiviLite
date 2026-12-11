package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/**
 * Значок погоды: солнце, облако, дождь, снег или луна — цветными линиями.
 * Рисуется кодом, чтобы не тянуть картинки в APK.
 */
public final class WeatherIcon extends IconView {

        private int code = -1;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** Переиспользуемая фигура: onDraw не создаёт мусор под GC. */
        private final Path path = new Path();

        WeatherIcon(Context c) {
            super(c);

            paint.setStrokeCap(Paint.Cap.ROUND);
            // Обводка: на жёлтом свечении жёлтое солнце сливается с фоном.
            setLayerType(LAYER_TYPE_SOFTWARE, null);              // тени фигур рисуются только программно
            paint.setShadowLayer(dp(2.5f), 0, 0, 0xE6000000);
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
            canvas.scale(0.84f, 0.84f, w * 0.5f, h * 0.5f);        // место под обводку, иначе её срежет край вида
            float m = Math.min(w, h);
            boolean sun = code == 0 || code == 1 || code == 2;
            boolean rain = (code >= 51 && code <= 67) || (code >= 80 && code <= 82);
            boolean snow = (code >= 71 && code <= 77) || code == 85 || code == 86;
            boolean storm = code >= 95;

            if ((sun || storm) && !rain && !snow) {
                // Солнце: тёплый диск и лучи
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFC24D);
                canvas.drawCircle(w * 0.5f, h * 0.5f, m * 0.24f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(2f, m * 0.075f));
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4.0;
                    canvas.drawLine(w * 0.5f + (float) Math.cos(a) * m * 0.33f,
                            h * 0.5f + (float) Math.sin(a) * m * 0.33f,
                            w * 0.5f + (float) Math.cos(a) * m * 0.46f,
                            h * 0.5f + (float) Math.sin(a) * m * 0.46f, paint);
                }
                return;
            }

            // Облако — светлое, читается на тёмном фоне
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
                    Path b = path;
                    b.reset();
                    b.moveTo(w * 0.52f, cy + w * 0.20f);
                    b.lineTo(w * 0.41f, cy + w * 0.46f);
                    b.lineTo(w * 0.50f, cy + w * 0.46f);
                    b.lineTo(w * 0.43f, cy + w * 0.64f);
                    b.lineTo(w * 0.62f, cy + w * 0.36f);
                    b.lineTo(w * 0.53f, cy + w * 0.36f);
                    b.close();
                    canvas.drawPath(b, paint);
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

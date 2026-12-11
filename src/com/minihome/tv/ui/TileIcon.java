package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/**
 * Крупный значок источника (ТВ, HDMI, настройки и т.д.), нарисованный кодом.
 * Ничего не знает про экран: рисует себя по имени вида и цвету.
 */
public final class TileIcon extends IconView {

        private final int kind;
        private final int accent;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        /** Переиспользуемые фигуры: onDraw не создаёт мусор под GC. */
        private final RectF box = new RectF();

        /** Возвращает готовый прямоугольник без создания нового объекта. */
        private RectF rect(float l, float t, float r, float b) {
            box.set(l, t, r, b);
            return box;
        }
        private final Path path = new Path();

        TileIcon(Context c, int kind, int accent) {
            super(c);

            this.kind = kind;
            this.accent = accent;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float m = Math.min(w, h);
            int light = 0xFFEAF2FB;                    // светлый элемент, как облако у погоды
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);

            switch (kind) {
                case 0:   // телевизор: корпус цветом, экран светлый
                    paint.setColor(accent);
                    canvas.drawRoundRect(rect(w * 0.13f, h * 0.22f, w * 0.87f, h * 0.68f), dp(6), dp(6), paint);
                    paint.setColor(light);
                    canvas.drawRoundRect(rect(w * 0.19f, h * 0.28f, w * 0.81f, h * 0.62f), dp(4), dp(4), paint);
                    paint.setColor(accent);
                    canvas.drawRoundRect(rect(w * 0.40f, h * 0.70f, w * 0.60f, h * 0.76f), dp(2), dp(2), paint);
                    canvas.drawRoundRect(rect(w * 0.26f, h * 0.77f, w * 0.74f, h * 0.84f), dp(3), dp(3), paint);
                    break;

                case 1: {  // HDMI: надпись заметно крупнее
                    paint.setColor(accent);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(h * 0.34f);
                    paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                    Paint.FontMetrics fm = paint.getFontMetrics();
                    canvas.drawText("HDMI", cx, cy - (fm.ascent + fm.descent) / 2f, paint);
                    paint.setTextAlign(Paint.Align.LEFT);
                    paint.setTypeface(android.graphics.Typeface.DEFAULT);
                    break;
                }

                case 2: {  // шестерёнка: сплошная, втулка светлая
                    int teeth = 8;
                    float rTip = m * 0.46f, rRoot = m * 0.33f;
                    float step = (float) (Math.PI * 2 / teeth), flank = step * 0.19f;
                    Path gear = path;
                    gear.reset();
                    for (int i = 0; i < teeth; i++) {
                        float a = i * step;
                        float v1 = a - step * 0.30f, t1 = a - flank, t2 = a + flank, v2 = a + step * 0.30f;
                        float x1 = cx + (float) Math.cos(v1) * rRoot, y1 = cy + (float) Math.sin(v1) * rRoot;
                        float x2 = cx + (float) Math.cos(t1) * rTip, y2 = cy + (float) Math.sin(t1) * rTip;
                        float x3 = cx + (float) Math.cos(t2) * rTip, y3 = cy + (float) Math.sin(t2) * rTip;
                        float x4 = cx + (float) Math.cos(v2) * rRoot, y4 = cy + (float) Math.sin(v2) * rRoot;
                        if (i == 0) gear.moveTo(x1, y1); else gear.lineTo(x1, y1);
                        gear.lineTo(x2, y2); gear.lineTo(x3, y3); gear.lineTo(x4, y4);
                    }
                    gear.close();
                    paint.setColor(accent);
                    canvas.drawPath(gear, paint);
                    paint.setColor(light);
                    canvas.drawCircle(cx, cy, m * 0.14f, paint);
                    break;
                }

                case 3:    // робот Android: сплошная голова со светлыми глазами
                    paint.setColor(accent);
                    canvas.drawRoundRect(rect(w * 0.22f, h * 0.36f, w * 0.78f, h * 0.74f), dp(9), dp(9), paint);
                    canvas.drawLine(w * 0.36f, h * 0.36f, w * 0.29f, h * 0.22f, paint);
                    canvas.drawLine(w * 0.64f, h * 0.36f, w * 0.71f, h * 0.22f, paint);
                    paint.setColor(light);
                    canvas.drawCircle(w * 0.38f, h * 0.53f, m * 0.055f, paint);
                    canvas.drawCircle(w * 0.62f, h * 0.53f, m * 0.055f, paint);
                    break;

                case 4:    // картинка: светлые дорожки, цветные ручки
                    for (int i = 0; i < 3; i++) {
                        float y = h * (0.34f + i * 0.16f);
                        paint.setColor(light);
                        canvas.drawRoundRect(rect(w * 0.26f, y - dp(1.6f), w * 0.74f, y + dp(1.6f)), dp(1.6f), dp(1.6f), paint);
                        paint.setColor(accent);
                        float kx = w * (0.40f + i * 0.11f);
                        canvas.drawCircle(kx, y, dp(4.2f), paint);
                    }
                    break;

                default: {  // файлы: флешка. Все размеры от min(w,h) — пропорции не плывут
                    float len = m * 1.25f;                 // длина — короче, чтобы вписаться в обводку
                    float th = m * 0.50f;                  // толщина
                    float x0 = cx - len / 2f, y0 = cy - th / 2f;
                    float plug = len * 0.30f;              // разъём — треть длины
                    paint.setColor(0xFFB9C6D8);            // металл разъёма
                    canvas.drawRoundRect(rect(x0, y0 + th * 0.16f, x0 + plug, y0 + th * 0.84f), dp(2), dp(2), paint);
                    paint.setColor(light);                 // контактные полоски
                    canvas.drawRect(x0 + plug * 0.14f, y0 + th * 0.30f, x0 + plug * 0.86f, y0 + th * 0.40f, paint);
                    canvas.drawRect(x0 + plug * 0.14f, y0 + th * 0.60f, x0 + plug * 0.86f, y0 + th * 0.70f, paint);
                    paint.setColor(accent);                // корпус
                    canvas.drawRoundRect(rect(x0 + plug, y0, x0 + len, y0 + th), th * 0.22f, th * 0.22f, paint);
                    paint.setColor(light);                 // светлая полоса на корпусе
                    canvas.drawRoundRect(rect(x0 + plug + len * 0.06f, y0 + th * 0.26f,
                            x0 + len * 0.62f, y0 + th * 0.44f), dp(2), dp(2), paint);
                    paint.setColor(0xFF1E2733);            // отверстие под шнурок
                    canvas.drawCircle(x0 + len * 0.87f, cy, th * 0.14f, paint);
                    break;
                }
            }
        }
    }

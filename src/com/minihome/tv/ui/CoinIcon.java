package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/**
 * Значок валюты, нарисованный кодом: цветной кружок с символом.
 * Отдельный View — шапка только ставит его в разметку.
 */
public final class CoinIcon extends View {

    private final float density;


    private int dp(float v) {
        return Math.round(v * density);
    }

        private final int kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CoinIcon(Context c, int kind) {
            super(c);

            density = c.getResources().getDisplayMetrics().density;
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
                // Биткоин: буква «B» с двумя парами штрихов.
                paint.setColor(0xFFF0A94A);
                canvas.drawLine(w * 0.30f, h * 0.20f, w * 0.30f, h * 0.80f, paint);
                canvas.drawArc(new RectF(w * 0.24f, h * 0.16f, w * 0.86f, h * 0.52f), -90f, 190f, false, paint);
                canvas.drawArc(new RectF(w * 0.24f, h * 0.48f, w * 0.86f, h * 0.84f), -90f, 190f, false, paint);
                canvas.drawLine(w * 0.44f, h * 0.10f, w * 0.44f, h * 0.24f, paint);
                canvas.drawLine(w * 0.60f, h * 0.10f, w * 0.60f, h * 0.24f, paint);
                canvas.drawLine(w * 0.44f, h * 0.76f, w * 0.44f, h * 0.90f, paint);
                canvas.drawLine(w * 0.60f, h * 0.76f, w * 0.60f, h * 0.90f, paint);
                return;
            }

            if (kind == 3) {
                // Эфириум: ромб из четырёх граней.
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFA9B4FF);
                Path up = new Path();
                up.moveTo(cx, h * 0.08f); up.lineTo(w * 0.84f, h * 0.54f);
                up.lineTo(cx, h * 0.71f); up.lineTo(w * 0.16f, h * 0.54f); up.close();
                canvas.drawPath(up, paint);
                paint.setColor(0xFF7C89E8);
                Path dn = new Path();
                dn.moveTo(cx, h * 0.79f); dn.lineTo(w * 0.84f, h * 0.62f);
                dn.lineTo(cx, h * 0.95f); dn.lineTo(w * 0.16f, h * 0.62f); dn.close();
                canvas.drawPath(dn, paint);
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

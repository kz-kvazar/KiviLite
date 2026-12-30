package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

import java.util.Random;

/**
 * Следы и капли дождя на «стекле» экрана.
 * Каждая капля на стекле рождается только по сигналу onDropHit от реально
 * долетевшей капли: при ударе расплющивается в крупный мягкий однородный овал,
 * затем плавно и почти вертикально (с минимальным поворотом) стекает вниз,
 * оставляя позади широкую мутную полупрозрачную полосу чуть уже самой капли.
 * Кольцевой буфер и примитивные массивы — без аллокаций в кадре.
 */
public final class GlassDrops implements DropSurface {

    private static final int TRACES = 20;
    private static final float TRACE_LIFE = 5.2f;             // сколько живёт след, с
    private static final int TRAIL = 26;                      // штампов влажной полосы на след
    /** Малый горизонтальный дрейф: стекающая капля лишь слегка покачивается (угол 2..5°). */
    private static final float MAX_DRIFT_X = 2.5f;

    private final Random rnd = new Random();
    private final Paint paint = new Paint();
    private final Rect dst = new Rect();

    private final float[] tx = new float[TRACES];
    private final float[] ty = new float[TRACES];
    private final float[] tscale = new float[TRACES];
    private final float[] tvy = new float[TRACES];
    private final float[] tvx = new float[TRACES];
    private final float[] tphase = new float[TRACES];
    private final float[] tlife = new float[TRACES];
    private final float[] trailX = new float[TRACES * TRAIL];
    private final float[] trailY = new float[TRACES * TRAIL];
    private final float[] lastStampX = new float[TRACES];
    private final float[] lastStampY = new float[TRACES];
    private final int[] tn = new int[TRACES];

    private int traceHead;
    private float ptime;
    private Bitmap traceSprite;

    @Override
    public void reset() {
        ptime = 0f;
        for (int i = 0; i < TRACES; i++) tlife[i] = 0f;
    }

    @Override
    public void onDropHit(float x, float y, float scale) {
        int i = traceHead;
        traceHead = (traceHead + 1) % TRACES;
        tx[i] = x;
        ty[i] = y;
        tscale[i] = scale;
        tvx[i] = (rnd.nextFloat() - 0.5f) * 1.8f;
        tvy[i] = 28f + rnd.nextFloat() * 26f;
        tphase[i] = rnd.nextFloat() * 6.28f;
        tlife[i] = TRACE_LIFE;
        tn[i] = 1;
        trailX[i * TRAIL] = x;
        trailY[i * TRAIL] = y;
        lastStampX[i] = x;
        lastStampY[i] = y;
    }

    @Override
    public void step(float dt, int height) {
        ptime += dt;
        float bottom = height * 0.97f;
        for (int i = 0; i < TRACES; i++) {
            if (tlife[i] <= 0f) continue;
            tlife[i] -= dt;
            if (tlife[i] <= 1.2f) continue;                   // фаза высыхания — след на месте
            if (ty[i] >= bottom) continue;                    // до нижней кромки не доезжает
            tvx[i] += (rnd.nextFloat() - 0.5f) * 14f * dt;    // едва заметное покачивание
            tvx[i] *= 1f - 2.0f * dt;
            if (tvx[i] > MAX_DRIFT_X) tvx[i] = MAX_DRIFT_X;
            else if (tvx[i] < -MAX_DRIFT_X) tvx[i] = -MAX_DRIFT_X;
            float vy = tvy[i] * (0.85f + 0.30f * (float) Math.sin(ptime * 1.8f + tphase[i]));
            tx[i] += tvx[i] * dt;
            ty[i] += vy * dt;
            float ddx = tx[i] - lastStampX[i];
            float ddy = ty[i] - lastStampY[i];
            float step = 8.0f * tscale[i];
            if (ddx * ddx + ddy * ddy >= step * step && tn[i] < TRAIL) {
                lastStampX[i] = tx[i];
                lastStampY[i] = ty[i];
                trailX[i * TRAIL + tn[i]] = tx[i];
                trailY[i * TRAIL + tn[i]] = ty[i];
                tn[i]++;
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        if (traceSprite == null) buildTraceSprite();
        if (traceSprite == null) return;
        int bw = traceSprite.getWidth(), bh = traceSprite.getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setFilterBitmap(true);
        for (int i = 0; i < TRACES; i++) {
            float l = tlife[i];
            if (l <= 0f) continue;
            float age = TRACE_LIFE - l;
            float k = Math.min(1f, Math.min(age / 0.25f, l / 1.4f));
            if (k <= 0.02f) continue;
            float sc = tscale[i];
            if (tn[i] >= 2) {                                 // широкая мутная полоса чуть уже самой капли
                int base = i * TRAIL;
                int tw = (int) (bw * 0.76f * sc);
                int th = (int) (bh * 0.56f * sc);
                for (int j = 0; j < tn[i]; j++) {
                    paint.setAlpha((int) (118 * k * (0.45f + 0.55f * j / (tn[i] - 1))));
                    int x = (int) trailX[base + j] - tw / 2;
                    int y = (int) trailY[base + j] - th / 2;
                    dst.set(x, y, x + tw, y + th);
                    canvas.drawBitmap(traceSprite, null, dst, paint);
                }
            }
            // Капля на стекле: при ударе расплющивается вширь и становится однородным мягким овалом.
            float grow = 0.65f + 0.35f * Math.min(1f, age / 0.25f);
            float sx = 1.35f - 0.35f * Math.min(1f, age / 0.45f);
            float sy = 0.85f + 0.15f * Math.min(1f, age / 0.45f);
            int dw = (int) (bw * sc * grow * sx);
            int dh = (int) (bh * sc * grow * sy);
            paint.setAlpha((int) (175 * k));
            int x = (int) tx[i] - dw / 2;
            int y = (int) ty[i] - dh / 2;
            dst.set(x, y, x + dw, y + dh);
            canvas.drawBitmap(traceSprite, null, dst, paint);
        }
        paint.setFilterBitmap(false);
        paint.setAlpha(255);
    }

    /**
     * Спрайт следа 56x72: крупное мутное однородное овальное пятно с мягким краем.
     * Радиус 0,44 от ширины гарантирует, что овал целиком внутри битмапа и не
     * обрезается краями в квадрат.
     */
    private void buildTraceSprite() {
        try {
            int w = 56, h = 72;
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float r = w * 0.44f;
            c.save();
            c.scale(1f, h / (float) w);
            p.setShader(new RadialGradient(w / 2f, w / 2f, r,
                    new int[]{0x70B4D6FF, 0x6CB4D6FF, 0x00B4D6FF},
                    new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(w / 2f, w / 2f, r, p);
            c.restore();
            traceSprite = bmp;
        } catch (Throwable ignored) {
            traceSprite = null;
        }
    }
}

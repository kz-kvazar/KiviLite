package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

import java.util.Random;

/**
 * Праздничный слой салюта (фейерверка) поверх фона:
 * ракеты плавно взлетают снизу с золотистым искрящимся следом и раскрываются
 * в верхней половине экрана четырьмя видами залпов (пион, двойное кольцо,
 * золотая ива и мерцающие блёстки).
 *
 * Все массивы примитивные, спрайты ореолов и вспышек пререндерены один раз —
 * в step() и draw() нет ни одной аллокации (комфортно для Mali-450 на 30 FPS).
 */
public final class FireworksLayer implements WeatherLayer {

    /** 6 сочных праздничных цветов (RGB без альфы). */
    private static final int[] PALETTE = {
            0xFFD859, // тёплое золото
            0xFF4D6D, // рубин / кармин
            0x3BE8FF, // ледяная бирюза
            0x4DFF9B, // изумруд
            0xC77DFF, // сирень / фиолетовый
            0xFF8C42  // мандарин / коралл
    };

    private static final int MAX_ROCKETS = 4;
    private static final int ROCKET_TRAIL = 8;
    private static final int MAX_FLASHES = 5;
    private static final int MAX_SPARKS = 220;

    private static final int TYPE_RING = 1;
    private static final int TYPE_WILLOW = 2;
    private static final int TYPE_STROBE = 3;

    private final Random rnd = new Random();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();

    private final Bitmap[] sparkGlow = new Bitmap[PALETTE.length];
    private Bitmap flashMask; // один ALPHA_8 64x64 (4 КБ) вместо 6 ARGB_8888 (98 КБ)
    private Bitmap rocketGlow;
    private boolean spritesReady;

    // Ракеты в полёте
    private final boolean[] rAlive = new boolean[MAX_ROCKETS];
    private final float[] rx = new float[MAX_ROCKETS];
    private final float[] ry = new float[MAX_ROCKETS];
    private final float[] rvx = new float[MAX_ROCKETS];
    private final float[] rvy = new float[MAX_ROCKETS];
    private final float[] rTargetY = new float[MAX_ROCKETS];
    private final int[] rColor = new int[MAX_ROCKETS];
    private final int[] rType = new int[MAX_ROCKETS];
    private final float[] rTrailX = new float[MAX_ROCKETS * ROCKET_TRAIL];
    private final float[] rTrailY = new float[MAX_ROCKETS * ROCKET_TRAIL];
    private final int[] rTrailLen = new int[MAX_ROCKETS];

    // Мягкие вспышки в центре взрыва
    private final float[] fx = new float[MAX_FLASHES];
    private final float[] fy = new float[MAX_FLASHES];
    private final float[] fAge = new float[MAX_FLASHES];
    private final float[] fMaxAge = new float[MAX_FLASHES];
    private final float[] fRadius = new float[MAX_FLASHES];
    private final int[] fColor = new int[MAX_FLASHES];

    // Пул искр взрывов
    private final boolean[] sAlive = new boolean[MAX_SPARKS];
    private final float[] sx = new float[MAX_SPARKS];
    private final float[] sy = new float[MAX_SPARKS];
    private final float[] spx = new float[MAX_SPARKS];
    private final float[] spy = new float[MAX_SPARKS];
    private final float[] svx = new float[MAX_SPARKS];
    private final float[] svy = new float[MAX_SPARKS];
    private final float[] sAge = new float[MAX_SPARKS];
    private final float[] sLife = new float[MAX_SPARKS];
    private final float[] sDrag = new float[MAX_SPARKS];
    private final float[] sGrav = new float[MAX_SPARKS];
    private final float[] sSize = new float[MAX_SPARKS];
    private final int[] sColor = new int[MAX_SPARKS];
    private final boolean[] sStrobe = new boolean[MAX_SPARKS];
    private final float[] sPhase = new float[MAX_SPARKS];

    private int width = -1, height = -1;
    private float spawnTimer;
    private int sparkCursor;
    private int flashCursor;
    private int lastColor = -1;

    public FireworksLayer() {
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    public boolean isAnimated() {
        return true;
    }

    @Override
    public void release() {
        for (int i = 0; i < PALETTE.length; i++) {
            if (sparkGlow[i] != null && !sparkGlow[i].isRecycled()) sparkGlow[i].recycle();
            sparkGlow[i] = null;
        }
        if (flashMask != null && !flashMask.isRecycled()) flashMask.recycle();
        flashMask = null;
        if (rocketGlow != null && !rocketGlow.isRecycled()) rocketGlow.recycle();
        rocketGlow = null;
        spritesReady = false;
    }

    @Override
    public void reset() {
        for (int i = 0; i < MAX_ROCKETS; i++) {
            rAlive[i] = false;
            rTrailLen[i] = 0;
        }
        for (int i = 0; i < MAX_FLASHES; i++) fAge[i] = fMaxAge[i] = 0f;
        for (int i = 0; i < MAX_SPARKS; i++) sAlive[i] = false;
        spawnTimer = 0.25f;
        sparkCursor = 0;
        flashCursor = 0;
    }

    @Override
    public void step(float dt) {
        if (width <= 1 || height <= 1) return;
        if (dt > 0.08f) dt = 0.08f;

        // 1. Запуск новых ракет с живым праздничным ритмом (частые парные и сольные залпы)
        spawnTimer -= dt;
        if (spawnTimer <= 0f) {
            if (launchRocket()) {
                spawnTimer = rnd.nextFloat() < 0.38f
                        ? (0.18f + rnd.nextFloat() * 0.22f)
                        : (0.55f + rnd.nextFloat() * 0.70f);
            } else {
                spawnTimer = 0.28f;
            }
        }

        // 2. Полёт ракет и подрыв в целевой точке
        for (int i = 0; i < MAX_ROCKETS; i++) {
            if (!rAlive[i]) continue;
            int base = i * ROCKET_TRAIL;
            int len = rTrailLen[i];
            if (len < ROCKET_TRAIL) len++;
            for (int k = len - 1; k > 0; k--) {
                rTrailX[base + k] = rTrailX[base + k - 1];
                rTrailY[base + k] = rTrailY[base + k - 1];
            }
            rTrailX[base] = rx[i];
            rTrailY[base] = ry[i];
            rTrailLen[i] = len;

            rx[i] += rvx[i] * dt;
            ry[i] += rvy[i] * dt;
            rvy[i] += height * 0.26f * dt; // лёгкое замедление при подъёме

            if (ry[i] <= rTargetY[i] || rvy[i] >= -height * 0.08f) {
                rAlive[i] = false;
                explode(rx[i], ry[i], rColor[i], rType[i]);
            }
        }

        // 3. Угасание центральных вспышек
        for (int i = 0; i < MAX_FLASHES; i++) {
            if (fMaxAge[i] > 0f && fAge[i] < fMaxAge[i]) {
                fAge[i] += dt;
            }
        }

        // 4. Физика разлёта искр (сопротивление воздуха + гравитация)
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (!sAlive[i]) continue;
            sAge[i] += dt;
            if (sAge[i] >= sLife[i]) {
                sAlive[i] = false;
                continue;
            }
            spx[i] = sx[i];
            spy[i] = sy[i];
            float damp = 1f - sDrag[i] * dt;
            if (damp < 0.7f) damp = 0.7f;
            svx[i] *= damp;
            svy[i] = svy[i] * damp + sGrav[i] * dt;
            sx[i] += svx[i] * dt;
            sy[i] += svy[i] * dt;
        }
    }

    @Override
    public void draw(Canvas canvas, Rect b) {
        int w = b.width(), h = b.height();
        if (w <= 1 || h <= 1) return;
        if (width != w || height != h) {
            width = w;
            height = h;
            reset();
            // Сразу два стартовых залпа с небольшим разносом, чтобы салют был виден мгновенно
            launchRocket();
            spawnTimer = 0.28f;
        }
        if (!spritesReady) buildSprites();
        if (!spritesReady) return;

        int ox = b.left, oy = b.top;
        float scale = h / 1080f;

        // 1. Мягкие отблески взрывов на ночном небе (один ALPHA_8 спрайт, окрашиваемый цветом залпа)
        for (int i = 0; i < MAX_FLASHES; i++) {
            if (fMaxAge[i] <= 0f || fAge[i] >= fMaxAge[i]) continue;
            float t = fAge[i] / fMaxAge[i];
            float inv = 1f - t;
            int alpha = (int) (inv * inv * 165f);
            if (alpha <= 2) continue;
            float r = fRadius[i] * (0.48f + 0.85f * t);
            bmpPaint.setColor((alpha << 24) | PALETTE[fColor[i]]);
            int cx = ox + Math.round(fx[i]);
            int cy = oy + Math.round(fy[i]);
            int ri = Math.round(r);
            dst.set(cx - ri, cy - ri, cx + ri, cy + ri);
            canvas.drawBitmap(flashMask, null, dst, bmpPaint);
        }
        bmpPaint.setColor(0xFFFFFFFF);

        // 2. Взлетающие ракеты с золотым хвостом
        for (int i = 0; i < MAX_ROCKETS; i++) {
            if (!rAlive[i]) continue;
            int base = i * ROCKET_TRAIL;
            int len = rTrailLen[i];
            float px = ox + rx[i], py = oy + ry[i];
            for (int k = 0; k < len; k++) {
                float tx = ox + rTrailX[base + k];
                float ty = oy + rTrailY[base + k];
                float f = 1f - (k / (float) ROCKET_TRAIL);
                linePaint.setStrokeWidth((3.2f * f + 0.8f) * scale);
                linePaint.setColor((((int) (235f * f)) << 24) | 0xFFE6A8);
                canvas.drawLine(px, py, tx, ty, linePaint);
                px = tx;
                py = ty;
            }
            bmpPaint.setAlpha(255);
            int r = Math.max(5, Math.round(16f * scale));
            int cx = ox + Math.round(rx[i]);
            int cy = oy + Math.round(ry[i]);
            dst.set(cx - r, cy - r, cx + r, cy + r);
            canvas.drawBitmap(rocketGlow, null, dst, bmpPaint);
        }

        // 3. Искры салютов (выразительный светящийся шлейф + сияющее ядро)
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (!sAlive[i]) continue;
            float t = sAge[i] / sLife[i];
            float fade = t < 0.28f ? 1f : (1f - (t - 0.28f) / 0.72f);
            fade *= fade;
            if (sStrobe[i] && t > 0.32f) {
                float blink = (float) Math.sin(sAge[i] * 28f + sPhase[i]);
                if (blink < -0.15f) continue;
                fade *= 0.55f + 0.45f * blink;
            }
            int alpha = (int) (fade * 255f);
            if (alpha <= 4) continue;

            float x1 = ox + sx[i], y1 = oy + sy[i];
            // Вытягиваем хвост вдоль вектора скорости для пышных лучей салюта
            float x0 = ox + spx[i] - svx[i] * 0.085f;
            float y0 = oy + spy[i] - svy[i] * 0.085f;

            int rgb = PALETTE[sColor[i]];
            int tailAlpha = (int) (alpha * 0.82f);
            linePaint.setStrokeWidth((1.8f + sSize[i] * 0.16f) * scale);
            linePaint.setColor((tailAlpha << 24) | rgb);
            canvas.drawLine(x0, y0, x1, y1, linePaint);

            bmpPaint.setAlpha(alpha);
            int rad = Math.max(4, Math.round(sSize[i] * (0.62f + 0.52f * fade) * scale));
            int cx = Math.round(x1), cy = Math.round(y1);
            dst.set(cx - rad, cy - rad, cx + rad, cy + rad);
            canvas.drawBitmap(sparkGlow[sColor[i]], null, dst, bmpPaint);
        }
        bmpPaint.setAlpha(255);
    }

    private boolean launchRocket() {
        for (int i = 0; i < MAX_ROCKETS; i++) {
            if (rAlive[i]) continue;
            rAlive[i] = true;
            rTrailLen[i] = 0;
            // Старт снизу в пределах 10..90% ширины; раскрытие в открытом верхнем небе
            // (9..24% — над плитками, особенно в центре) или в полосе 41..49% над сеткой
            rx[i] = width * (0.10f + rnd.nextFloat() * 0.80f);
            ry[i] = height * (0.96f + rnd.nextFloat() * 0.06f);
            boolean highSky = rnd.nextFloat() < 0.72f;
            rTargetY[i] = highSky
                    ? height * (0.09f + rnd.nextFloat() * 0.16f)
                    : height * (0.41f + rnd.nextFloat() * 0.08f);
            float flight = 0.68f + rnd.nextFloat() * 0.30f;
            float targetX = highSky
                    ? width * (0.20f + rnd.nextFloat() * 0.60f)
                    : Math.max(width * 0.10f, Math.min(width * 0.90f,
                            rx[i] + (rnd.nextFloat() - 0.5f) * width * 0.18f));
            rvx[i] = (targetX - rx[i]) / flight;
            float g = height * 0.26f;
            rvy[i] = (rTargetY[i] - ry[i] - 0.5f * g * flight * flight) / flight;

            int c = rnd.nextInt(PALETTE.length);
            if (c == lastColor) c = (c + 1 + rnd.nextInt(PALETTE.length - 1)) % PALETTE.length;
            lastColor = c;
            rColor[i] = c;
            rType[i] = rnd.nextInt(4);
            return true;
        }
        return false;
    }

    private void explode(float cx, float cy, int primaryColor, int type) {
        float unit = Math.min(width, height);
        // Центральная мягкая вспышка на небе
        int fi = flashCursor;
        flashCursor = (flashCursor + 1) % MAX_FLASHES;
        fx[fi] = cx;
        fy[fi] = cy;
        fAge[fi] = 0f;
        fMaxAge[fi] = 0.48f;
        fRadius[fi] = unit * (0.19f + rnd.nextFloat() * 0.08f);
        fColor[fi] = primaryColor;

        int secondaryColor = (primaryColor + 1 + rnd.nextInt(PALETTE.length - 1)) % PALETTE.length;

        if (type == TYPE_RING) {
            // Двойное концентрическое кольцо: внешнее основного цвета + яркое внутреннее другого
            int outer = 30;
            float baseSpeed = unit * (0.33f + rnd.nextFloat() * 0.08f);
            float tilt = 0.80f + rnd.nextFloat() * 0.20f;
            for (int i = 0; i < outer; i++) {
                double a = (2.0 * Math.PI * i) / outer + (rnd.nextFloat() - 0.5f) * 0.08;
                float sp = baseSpeed * (0.94f + rnd.nextFloat() * 0.12f);
                spawnSpark(cx, cy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp * tilt,
                        1.45f + rnd.nextFloat() * 0.35f, 1.45f, unit * 0.11f, 12.5f, primaryColor, false);
            }
            int inner = 18;
            float innerSpeed = baseSpeed * 0.54f;
            for (int i = 0; i < inner; i++) {
                double a = (2.0 * Math.PI * i) / inner + 0.2;
                float sp = innerSpeed * (0.92f + rnd.nextFloat() * 0.16f);
                spawnSpark(cx, cy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp * tilt,
                        1.20f + rnd.nextFloat() * 0.30f, 1.60f, unit * 0.09f, 10.5f, secondaryColor, true);
            }
        } else if (type == TYPE_WILLOW) {
            // Золотая ива: плавные длинные спадающие нити
            int count = 38;
            int gold = 0; // индекс тёплого золота в PALETTE
            for (int i = 0; i < count; i++) {
                double a = (2.0 * Math.PI * i) / count + (rnd.nextFloat() - 0.5f) * 0.16;
                float sp = unit * (0.18f + rnd.nextFloat() * 0.24f);
                spawnSpark(cx, cy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp - unit * 0.03f,
                        1.95f + rnd.nextFloat() * 0.55f, 1.00f, unit * 0.15f, 11.5f, gold, i % 3 == 0);
            }
        } else {
            // Классический пион или мерцающий строб-салют
            boolean strobe = (type == TYPE_STROBE);
            int count = 42;
            boolean dual = rnd.nextFloat() < 0.55f;
            for (int i = 0; i < count; i++) {
                double a = (2.0 * Math.PI * i) / count + (rnd.nextFloat() - 0.5f) * 0.18;
                // Неравномерная глубина сферы (имитация объёмного 3D-шара в 2D)
                float shell = 0.45f + 0.55f * (float) Math.sqrt(rnd.nextFloat());
                float sp = unit * (0.34f + rnd.nextFloat() * 0.09f) * shell;
                int col = (dual && shell < 0.72f) ? secondaryColor : primaryColor;
                spawnSpark(cx, cy, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp,
                        1.35f + rnd.nextFloat() * 0.55f, 1.38f, unit * 0.12f,
                        11f + shell * 4f, col, strobe || (rnd.nextFloat() < 0.25f));
            }
        }
    }

    private void spawnSpark(float x, float y, float vx, float vy, float life,
                            float drag, float grav, float size, int colorIdx, boolean strobe) {
        int idx = -1;
        for (int n = 0; n < MAX_SPARKS; n++) {
            int k = (sparkCursor + n) % MAX_SPARKS;
            if (!sAlive[k]) {
                idx = k;
                break;
            }
        }
        if (idx < 0) idx = sparkCursor;
        sparkCursor = (idx + 1) % MAX_SPARKS;

        sAlive[idx] = true;
        sx[idx] = spx[idx] = x;
        sy[idx] = spy[idx] = y;
        svx[idx] = vx;
        svy[idx] = vy;
        sAge[idx] = 0f;
        sLife[idx] = life;
        sDrag[idx] = drag;
        sGrav[idx] = grav;
        sSize[idx] = size;
        sColor[idx] = colorIdx;
        sStrobe[idx] = strobe;
        sPhase[idx] = rnd.nextFloat() * 6.283f;
    }

    private void buildSprites() {
        try {
            for (int i = 0; i < PALETTE.length; i++) {
                sparkGlow[i] = makeGlow(28, PALETTE[i], true);
            }
            flashMask = makeGlow(64, 0xFFFFFF, false);
            rocketGlow = makeGlow(28, 0xFFE699, true);
            spritesReady = true;
        } catch (Throwable ignored) {
            release();
        }
    }

    private static Bitmap makeGlow(int size, int rgb, boolean hotCore) {
        Bitmap bm = Bitmap.createBitmap(size, size, hotCore ? Bitmap.Config.ARGB_8888 : Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float r = size * 0.5f;
        int[] colors = hotCore
                ? new int[]{0xFFFFFFFF, (0xE8 << 24) | rgb, (0x5A << 24) | rgb, 0x00000000}
                : new int[]{0x90FFFFFF, 0x38FFFFFF, 0x00000000};
        float[] stops = hotCore
                ? new float[]{0f, 0.24f, 0.56f, 1f}
                : new float[]{0f, 0.45f, 1f};
        p.setShader(new RadialGradient(r, r, r, colors, stops, Shader.TileMode.CLAMP));
        c.drawCircle(r, r, r, p);
        p.setShader(null);
        return bm;
    }
}

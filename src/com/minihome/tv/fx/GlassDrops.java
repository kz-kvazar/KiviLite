package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/**
 * Фотореалистичные капли воды, роса и сплошные влажные потёки на «стекле» экрана.
 * Каждая капля и каждая росинка рождается исключительно из onDropHit от реально летевшей капли:
 *  - мелкие капли (scale < 0.55) оседают в слое живой росы/конденсата (54 шт.),
 *    а крупные при ударе роняют 1–2 крошечных брызга рядом;
 *  - крупные капли (> 0.86) стекают с физикой stick-slip, проглатывая встречные капли и росинки;
 *  - потёк рисуется ОДНОЙ непрерывной OpenGL-лентой (Canvas.drawBitmapMesh) без «бус» и стыков:
 *    плавное сужение и высыхание хвоста, мягкий водяной мениск по краям, живое микро-виляние;
 *  - стеклянная оптика капли: кристально-прозрачный центр, выраженная контактная тень снизу,
 *    тёмный перевёрнутый верх, живая цветная каустика (берёт цвет сияния ВЫШЕ капли) и
 *    двойной зеркальный блик (дуга неба + острая искра).
 */
public final class GlassDrops implements DropSurface, BackdropAware {

    private static final int TRACES = 26;
    private static final int MICROS = 40;                     // россыпь мелкой росы от мелких капель и брызг
    private static final int TRAIL = 16;                      // узлов mesh-ленты потёка
    private static final float MAX_DRIFT_X = 3.2f;            // минимальный естественный боковой ход
    private static final float MICRO_THRESHOLD = 0.55f;       // ниже -> мелкая росинка
    private static final float RUN_THRESHOLD = 0.86f;         // выше -> тяжёлая стекающая капля

    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();
    // Предвыделенный массив вершин для drawBitmapMesh (1 колонка -> 2 вершины на узел -> 4 float).
    private final float[] meshVerts = new float[(TRAIL + 1) * 4];

    // Крупные и средние капли
    private final float[] tx = new float[TRACES];
    private final float[] ty = new float[TRACES];
    private final float[] tscale = new float[TRACES];
    private final float[] tvyBase = new float[TRACES];
    private final float[] tvyCur = new float[TRACES];
    private final float[] tvx = new float[TRACES];
    private final float[] tlife = new float[TRACES];
    private final float[] tlifeMax = new float[TRACES];
    private final float[] tHold = new float[TRACES];
    private final float[] tRun = new float[TRACES];
    private final boolean[] tMobile = new boolean[TRACES];
    private final byte[] tVariant = new byte[TRACES];

    // Узлы траектории потёка + остаточные микро-капельки внутри следа
    private final float[] trailX = new float[TRACES * TRAIL];
    private final float[] trailY = new float[TRACES * TRAIL];
    private final byte[] trailBead = new byte[TRACES * TRAIL];
    private final float[] lastStampX = new float[TRACES];
    private final float[] lastStampY = new float[TRACES];
    private final int[] tn = new int[TRACES];

    // Мелкая роса на стекле (рождается только из мелких долетевших капель и брызг удара)
    private final float[] mx = new float[MICROS];
    private final float[] my = new float[MICROS];
    private final float[] msize = new float[MICROS];
    private final float[] mlife = new float[MICROS];
    private final float[] mlifeMax = new float[MICROS];

    // Кэш цвета преломления (каустики) для неподвижных капель в рамках текущего кадра сияния
    private final int[] tRefrColor = new int[TRACES];
    private final int[] tRefrGen = new int[TRACES];

    private int traceHead;
    private int microHead;
    private int screenW = 1920, screenH = 1080;
    private Bitmap cachedBackdrop;
    private int backdropGen;

    private final Bitmap[] runDrops = new Bitmap[3];
    private final Bitmap[] beadDrops = new Bitmap[2];
    private Bitmap microDrop;                                 // лёгкий 13x13 спрайт для росы (L1 кэш GPU)
    private Bitmap causticMask;                               // ALPHA_8 — мягкая цветная каустика снизу
    private Bitmap wetStreakBmp;                              // ARGB_8888 — бесшовная текстура для drawBitmapMesh

    @Override
    public void setBackdrop(Bitmap backdrop) {
        if (backdrop == null || backdrop == cachedBackdrop || backdrop.isRecycled()) return;
        if (backdrop.getWidth() <= 1 || backdrop.getHeight() <= 1) return;
        // Храним только ссылку на текущий кадр сияния: вместо буфера int[240*135] (130 КБ) и копирования
        // 32 400 пикселей на UI-потоке читаем ~15 точек getPixel() при смене backdropGen.
        cachedBackdrop = backdrop;
        backdropGen++;
    }

    @Override
    public void release() {
        cachedBackdrop = null;
        backdropGen++;
        recycleAll(runDrops);
        recycleAll(beadDrops);
        microDrop = recycleOne(microDrop);
        causticMask = recycleOne(causticMask);
        wetStreakBmp = recycleOne(wetStreakBmp);
    }

    private static void recycleAll(Bitmap[] arr) {
        for (int i = 0; i < arr.length; i++) {
            arr[i] = recycleOne(arr[i]);
        }
    }

    private static Bitmap recycleOne(Bitmap bm) {
        if (bm != null && !bm.isRecycled()) bm.recycle();
        return null;
    }

    @Override
    public void reset() {
        for (int i = 0; i < TRACES; i++) tlife[i] = 0f;
        for (int i = 0; i < MICROS; i++) mlife[i] = 0f;
    }

    @Override
    public void onDropHit(float x, float y, float scale) {
        if (scale < MICRO_THRESHOLD) {
            spawnMicro(x, y, 5f + scale * 15f);
            return;
        }
        int i = pickSlot();
        tx[i] = x;
        ty[i] = y;
        tscale[i] = scale;
        boolean mobile = scale >= RUN_THRESHOLD;
        tMobile[i] = mobile;
        tVariant[i] = (byte) rnd.nextInt(mobile ? 3 : 2);
        tvx[i] = (rnd.nextFloat() - 0.5f) * 2.2f;
        tvyBase[i] = mobile ? (44f + rnd.nextFloat() * 50f) * (0.85f + 0.25f * scale) : 0f;
        tvyCur[i] = 0f;
        float life = mobile ? (6.8f + rnd.nextFloat() * 2.8f) : (6.0f + rnd.nextFloat() * 3.8f);
        tlife[i] = life;
        tlifeMax[i] = life;
        tHold[i] = 0.16f + rnd.nextFloat() * 0.40f;
        tRun[i] = 0f;
        tRefrGen[i] = -1;
        tn[i] = 1;
        int base = i * TRAIL;
        trailX[base] = x;
        trailY[base] = y;
        trailBead[base] = 0;
        lastStampX[i] = x;
        lastStampY[i] = y;

        // Реальный микро-всплеск: крупная капля при ударе о стекло роняет 1–2 крошечных брызга рядом.
        int splashes = scale > 1.0f ? 2 : 1;
        for (int s = 0; s < splashes; s++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0;
            float dist = (11f + rnd.nextFloat() * 17f) * scale;
            spawnMicro(x + (float) Math.cos(ang) * dist, y + (float) Math.sin(ang) * dist,
                    4.2f + rnd.nextFloat() * 4.9f);
        }
    }

    private void spawnMicro(float x, float y, float pxSize) {
        int idx = pickMicroSlot();
        mx[idx] = x;
        my[idx] = y;
        msize[idx] = pxSize;
        float life = 9.0f + rnd.nextFloat() * 6.5f;
        mlife[idx] = life;
        mlifeMax[idx] = life;
    }

    private int pickSlot() {
        for (int k = 0; k < TRACES; k++) {
            int idx = (traceHead + k) % TRACES;
            if (tlife[idx] <= 0f) {
                traceHead = (idx + 1) % TRACES;
                return idx;
            }
        }
        int idx = traceHead;
        traceHead = (traceHead + 1) % TRACES;
        return idx;
    }

    private int pickMicroSlot() {
        for (int k = 0; k < MICROS; k++) {
            int idx = (microHead + k) % MICROS;
            if (mlife[idx] <= 0f) {
                microHead = (idx + 1) % MICROS;
                return idx;
            }
        }
        int idx = microHead;
        microHead = (microHead + 1) % MICROS;
        return idx;
    }

    @Override
    public void step(float dt, int height) {
        if (height > 1) screenH = height;
        for (int m = 0; m < MICROS; m++) {
            if (mlife[m] > 0f) mlife[m] -= dt;
        }
        float bottom = height * 0.96f;
        for (int i = 0; i < TRACES; i++) {
            if (tlife[i] <= 0f) continue;
            tlife[i] -= dt;
            if (tlife[i] <= 0f) continue;
            if (!tMobile[i]) continue;
            if (tlife[i] <= 1.6f || ty[i] >= bottom) {
                tvyCur[i] *= Math.max(0f, 1f - 5f * dt);
                continue;
            }

            if (tHold[i] > 0f) {
                tHold[i] -= dt;
                tvyCur[i] *= Math.max(0f, 1f - 8f * dt);
                if (tHold[i] <= 0f) {
                    tRun[i] = 0.48f + rnd.nextFloat() * 0.90f;
                }
            } else {
                tRun[i] -= dt;
                tvyCur[i] += (tvyBase[i] - tvyCur[i]) * Math.min(1f, 7.5f * dt);
                if (tRun[i] <= 0f) {
                    tHold[i] = 0.16f + rnd.nextFloat() * 0.46f;
                }
            }

            if (tvyCur[i] > 1.5f) {
                // Живое микро-виляние (капля обходит пылинки на стекле, без резких зигзагов).
                tvx[i] += (rnd.nextFloat() - 0.5f) * 20f * dt;
                tvx[i] *= Math.max(0f, 1f - 2.1f * dt);
                if (tvx[i] > MAX_DRIFT_X) tvx[i] = MAX_DRIFT_X;
                else if (tvx[i] < -MAX_DRIFT_X) tvx[i] = -MAX_DRIFT_X;

                tx[i] += tvx[i] * dt;
                ty[i] += tvyCur[i] * dt;

                absorbNearby(i);

                float ddx = tx[i] - lastStampX[i];
                float ddy = ty[i] - lastStampY[i];
                float step = 12.6f * tscale[i];
                if (ddx * ddx + ddy * ddy >= step * step && tn[i] < TRAIL) {
                    lastStampX[i] = tx[i];
                    lastStampY[i] = ty[i];
                    int pos = i * TRAIL + tn[i];
                    trailX[pos] = tx[i];
                    trailY[pos] = ty[i];
                    trailBead[pos] = (tn[i] >= 2 && rnd.nextFloat() < 0.30f)
                            ? (byte) (1 + rnd.nextInt(3)) : (byte) 0;
                    tn[i]++;
                }
            }
        }
    }

    /** Стекающая капля поглощает встречные крупные капли и мелкую росу, набирая массу и скорость. */
    private void absorbNearby(int i) {
        float x = tx[i], y = ty[i];
        float r = 18.2f * tscale[i];
        float r2 = r * r;
        for (int k = 0; k < TRACES; k++) {
            if (k == i || tlife[k] <= 0.3f) continue;
            float dy = ty[k] - y;
            if (dy < -6f || dy > r) continue;
            float dx = tx[k] - x;
            if (dx * dx + dy * dy <= r2) {
                float a = tscale[i], b = tscale[k] * 0.50f;
                float merged = (float) Math.sqrt(a * a + b * b);
                tscale[i] = Math.min(1.50f, merged);
                tvyBase[i] = Math.min(125f, tvyBase[i] + 20f);
                tvyCur[i] = Math.max(tvyCur[i], tvyBase[i] * 0.9f);
                tHold[i] = 0f;
                tRun[i] = Math.max(tRun[i], 0.6f);
                tlife[i] = Math.min(tlifeMax[i], tlife[i] + 1.3f);
                tlife[k] = 0f;
            }
        }
        // Проглатываем мелкую росу прямо под траекторией — капля «прочищает» стекло за собой.
        float mr = 15.4f * tscale[i];
        float mr2 = mr * mr;
        for (int m = 0; m < MICROS; m++) {
            if (mlife[m] <= 0f) continue;
            float dy = my[m] - y;
            if (dy < -7f || dy > mr) continue;
            float dx = mx[m] - x;
            if (dx * dx + dy * dy <= mr2) {
                mlife[m] = 0f;
                tscale[i] = Math.min(1.50f, tscale[i] + 0.025f);
                tvyBase[i] = Math.min(125f, tvyBase[i] + 3f);
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        if (canvas.getWidth() > 1) screenW = canvas.getWidth();
        if (canvas.getHeight() > 1) screenH = canvas.getHeight();
        if (runDrops[0] == null) buildSprites();
        if (runDrops[0] == null || beadDrops[0] == null || microDrop == null || causticMask == null || wetStreakBmp == null) return;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);

        // 0. Слой мелкой росы/конденсата на стекле.
        int lastAlpha = -1;
        for (int m = 0; m < MICROS; m++) {
            float l = mlife[m];
            if (l <= 0f) continue;
            float age = mlifeMax[m] - l;
            float k = Math.min(1f, Math.min(age / 0.14f, l / 2.0f));
            if (k <= 0.03f) continue;
            int sz = Math.max(4, (int) msize[m]);
            int x0 = (int) mx[m] - sz / 2;
            int y0 = (int) my[m] - sz / 2;
            int a = (int) (205 * k);
            if (a != lastAlpha) {
                paint.setAlpha(a);
                lastAlpha = a;
            }
            dst.set(x0, y0, x0 + sz, y0 + sz);
            canvas.drawBitmap(microDrop, null, dst, paint);
        }

        // 1. Крупные и стекающие капли + их бесшовные влажные дорожки.
        for (int i = 0; i < TRACES; i++) {
            float l = tlife[i];
            if (l <= 0f) continue;
            float age = tlifeMax[i] - l;
            float k = Math.min(1f, Math.min(age / 0.16f, l / 1.5f));
            if (k <= 0.02f) continue;
            float sc = tscale[i];

            if (tn[i] >= 2) {
                drawSeamlessTrail(canvas, i, sc, k);
            }

            float impact = 1f - Math.min(1f, age / 0.25f);
            float stretch = Math.min(0.16f, tvyCur[i] / 460f);
            float grow = 0.74f + 0.26f * Math.min(1f, age / 0.15f);
            float sx = (1f + 0.34f * impact) * (1f - 0.48f * stretch);
            float sy = (1f - 0.14f * impact) * (1f + stretch);

            boolean useRun = tMobile[i] && tn[i] >= 2;
            Bitmap sp = useRun ? runDrops[tVariant[i] % 3] : beadDrops[tVariant[i] & 1];
            int dw = Math.max(6, (int) (sp.getWidth() * sc * grow * sx));
            int dh = Math.max(6, (int) (sp.getHeight() * sc * grow * sy));
            int dx = (int) tx[i] - dw / 2;
            int dy = (int) ty[i] - dh / 2;
            dst.set(dx, dy, dx + dw, dy + dh);

            // Базовый 3D-спрайт стеклянной капли.
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha((int) (240 * k));
            canvas.drawBitmap(sp, null, dst, paint);

            // Насыщенная цветная каустика-рефракция в нижней трети капли (цвет сияния ВЫШЕ неё).
            int refrCol;
            if (tRefrGen[i] != backdropGen || (tMobile[i] && tvyCur[i] > 1.5f)) {
                refrCol = sampleRefractedColor(tx[i], ty[i] - dh * 1.6f);
                tRefrColor[i] = refrCol;
                tRefrGen[i] = backdropGen;
            } else {
                refrCol = tRefrColor[i];
            }
            paint.setColor(refrCol);
            paint.setAlpha((int) (112 * k));
            int cw = (int) (dw * 0.64f);
            int ch = (int) (dh * 0.42f);
            int cx0 = (int) tx[i] - cw / 2;
            int cy0 = dy + dh - ch - (int) (dh * 0.13f);
            dst.set(cx0, cy0, cx0 + cw, cy0 + ch);
            canvas.drawBitmap(causticMask, null, dst, paint);
        }

        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
    }

    /**
     * ОДИН вызов Canvas.drawBitmapMesh рисует всю влажную дорожку-потёк сплошной
     * непрерывной лентой (ZERO «бус», ZERO стыков, ZERO аллокаций) с плавным
     * сужением и высыханием от хвоста к самой капле + редкие микро-капельки в следе.
     */
    private void drawSeamlessTrail(Canvas canvas, int i, float sc, float k) {
        int base = i * TRAIL;
        int n = tn[i];
        // Узлов в сетке: n записанных + 1 текущая позиция капли -> rows = n.
        int rows = n;
        if (rows < 1 || rows > TRAIL) return;

        float maxHalfW = 10.15f * sc;                         // полная ширина ~20*sc (-30%, чуть уже капли)
        for (int j = 0; j <= rows; j++) {
            float x = (j < n) ? trailX[base + j] : tx[i];
            float y = (j < n) ? trailY[base + j] : ty[i];
            float frac = j / (float) rows;                    // 0 = верхний хвост, 1 = тело капли
            // Плавное расширение полосы к капле + мягкий спад в самом кончике хвоста.
            float hw = maxHalfW * (0.38f + 0.62f * frac);
            int v = j * 4;
            meshVerts[v] = x - hw;
            meshVerts[v + 1] = y;
            meshVerts[v + 2] = x + hw;
            meshVerts[v + 3] = y;
        }

        paint.setColor(0xFFFFFFFF);
        paint.setAlpha((int) (118 * k));
        canvas.drawBitmapMesh(wetStreakBmp, 1, rows, meshVerts, 0, null, 0, paint);

        // Редкие оторвавшиеся микро-капельки вдоль влажной дорожки.
        for (int j = 1; j < n - 1; j++) {
            int sz = trailBead[base + j];
            if (sz == 0) continue;
            float frac = j / (float) n;
            float msc = (0.12f + 0.045f * sz) * sc;
            Bitmap mb = beadDrops[j & 1];
            int mw = Math.max(4, (int) (mb.getWidth() * msc));
            int mh = Math.max(4, (int) (mb.getHeight() * msc));
            paint.setAlpha((int) (195 * k * (0.40f + 0.60f * frac)));
            int bx = (int) trailX[base + j] - mw / 2;
            int by = (int) trailY[base + j] - mh / 2;
            dst.set(bx, by, bx + mw, by + mh);
            canvas.drawBitmap(mb, null, dst, paint);
        }
    }

    /** Берёт цвет фона сияния напрямую из кадра (кэшируется в tRefrColor[i] до следующей смены backdropGen). */
    private int sampleRefractedColor(float sx, float sy) {
        Bitmap bm = cachedBackdrop;
        if (bm == null || bm.isRecycled()) return 0xFF8CD8FF;
        int bw = bm.getWidth(), bh = bm.getHeight();
        if (bw <= 1 || bh <= 1) return 0xFF8CD8FF;
        int bx = (int) (sx * bw / Math.max(1, screenW));
        int by = (int) (sy * bh / Math.max(1, screenH));
        if (bx < 0) bx = 0; else if (bx >= bw) bx = bw - 1;
        if (by < 0) by = 0; else if (by >= bh) by = bh - 1;
        int c = bm.getPixel(bx, by);
        int r = (c >> 16) & 0xFF;
        int g = (c >> 8) & 0xFF;
        int b = c & 0xFF;
        // Усиливаем цветность (вычитаем минимум -> насыщенное свечение бирюзы/золота/синего вместо серого).
        int mn = Math.min(r, Math.min(g, b));
        r = Math.min(255, (r * 3) / 2 + (r - mn) + 26);
        g = Math.min(255, (g * 3) / 2 + (g - mn) + 40);
        b = Math.min(255, (b * 3) / 2 + (b - mn) + 58);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void buildSprites() {
        try {
            runDrops[0] = buildDropSprite(46, 58, true, 0.0f);
            runDrops[1] = buildDropSprite(45, 62, true, -0.14f);
            runDrops[2] = buildDropSprite(48, 58, true, 0.14f);
            beadDrops[0] = buildDropSprite(35, 38, false, -0.08f);
            beadDrops[1] = buildDropSprite(39, 34, false, 0.09f);
            microDrop = buildDropSprite(13, 13, false, 0.0f);
            causticMask = buildCausticMask(32, 22);
            wetStreakBmp = buildWetStreakBitmap(32, 128);
        } catch (Throwable ignored) {
            release();
        }
    }

    /**
     * Кристально-стеклянная 3D-капля:
     *  - сильная мягкая контактная тень под каплей (привязывает каплю к стеклу);
     *  - почти прозрачная середина (вода, не пластик!), контрастный тёмный верхний мениск;
     *  - нижнее световое уплотнение;
     *  - двойной зеркальный блик (мягкая дуга неба + острая белая искра).
     */
    private static Bitmap buildDropSprite(int w, int h, boolean teardrop, float skew) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        float cx = w * 0.5f;
        float rx = w * 0.32f;
        float top = h * 0.13f, bot = h * 0.81f;
        float bodyH = bot - top;
        float sk = rx * skew;

        Path shape = new Path();
        if (teardrop) {
            float midY = top + bodyH * 0.59f;
            shape.moveTo(cx - sk * 0.5f, top);
            shape.cubicTo(cx + rx * 0.48f, top + bodyH * 0.12f,
                    cx + rx * 1.06f + sk, top + bodyH * 0.44f, cx + rx + sk * 0.5f, midY);
            shape.cubicTo(cx + rx * 0.96f, bot - bodyH * 0.05f,
                    cx + rx * 0.54f, bot, cx + sk * 0.4f, bot);
            shape.cubicTo(cx - rx * 0.54f, bot,
                    cx - rx * 0.96f, bot - bodyH * 0.05f, cx - rx + sk * 0.5f, midY);
            shape.cubicTo(cx - rx * 1.02f + sk, top + bodyH * 0.44f,
                    cx - rx * 0.48f, top + bodyH * 0.12f, cx - sk * 0.5f, top);
            shape.close();
        } else {
            float midY = top + bodyH * 0.54f;
            shape.moveTo(cx, top);
            shape.cubicTo(cx + rx * 0.66f, top, cx + rx * 1.02f + sk, top + bodyH * 0.28f, cx + rx, midY);
            shape.cubicTo(cx + rx * 0.98f, bot - bodyH * 0.08f, cx + rx * 0.58f, bot, cx, bot);
            shape.cubicTo(cx - rx * 0.58f, bot, cx - rx * 0.98f, bot - bodyH * 0.08f, cx - rx, midY);
            shape.cubicTo(cx - rx * 1.02f + sk, top + bodyH * 0.28f, cx - rx * 0.66f, top, cx, top);
            shape.close();
        }

        // 1. Выраженная контактная тень прямо под нижней кромкой капли (3D-посадка на стекло).
        c.save();
        c.translate(rx * 0.07f, h * 0.072f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x88010510);
        p.setMaskFilter(new BlurMaskFilter(w * 0.092f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(shape, p);
        p.setMaskFilter(null);
        c.restore();

        // 2. Прозрачное водяное тело (середина кристально прозрачная, контраст на верху и низу).
        p.setMaskFilter(new BlurMaskFilter(1.1f, BlurMaskFilter.Blur.NORMAL));
        p.setShader(new LinearGradient(cx, top, cx, bot,
                new int[]{0x70020714, 0x164E80B8, 0x2688BEEF, 0x72C4E6FF},
                new float[]{0f, 0.34f, 0.74f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(shape, p);
        p.setMaskFilter(null);

        // 3. Внутренняя оптика строго внутри капли.
        c.save();
        c.clipPath(shape);

        // Контрастная тёмная верхняя дуга (перевёрнутая линзой темнота).
        p.setShader(new RadialGradient(cx, top + bodyH * 0.12f, rx * 1.08f,
                new int[]{0x6A020612, 0x2C03091A, 0x0003091A},
                new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, top + bodyH * 0.12f, rx * 1.08f, p);

        // Нижняя внутренняя световая каустика (нейтральная база под цветной слой).
        float cauxY = bot - bodyH * 0.19f;
        p.setShader(new RadialGradient(cx, cauxY, rx * 0.85f,
                new int[]{0x58E8F7FF, 0x24B0DAFF, 0x00B0DAFF},
                new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cauxY, rx * 0.85f, p);
        p.setShader(null);

        // Двойной зеркальный блик неба на верхнем левом плече: мягкая дуга + живая мокрая искра.
        float bx = cx - rx * 0.34f;
        float by = top + bodyH * (teardrop ? 0.35f : 0.27f);
        p.setColor(0x6CE6F5FF);
        p.setMaskFilter(new BlurMaskFilter(Math.max(1.8f, w * 0.046f), BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.rotate(-32f, bx, by);
        c.drawOval(new RectF(bx - rx * 0.28f, by - rx * 0.10f, bx + rx * 0.28f, by + rx * 0.10f), p);
        c.restore();
        p.setColor(0xC8F7FCFF);
        p.setMaskFilter(new BlurMaskFilter(0.9f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(bx - rx * 0.04f, by - rx * 0.02f, Math.max(1.3f, rx * 0.085f), p);

        // Тончайший стеклянный край (Френель: темнее сверху, светящийся снизу).
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.2f, w * 0.024f));
        p.setShader(new LinearGradient(cx, top, cx, bot,
                new int[]{0x38020612, 0x12A8D2FA, 0x62E8F7FF},
                new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        p.setMaskFilter(new BlurMaskFilter(1.2f, BlurMaskFilter.Blur.NORMAL));
        c.drawPath(shape, p);
        p.setMaskFilter(null);
        p.setShader(null);
        c.restore();

        return bmp;
    }

    /** Маска ALPHA_8 мягкого серпа каустики — в draw() красится насыщенным цветом сияния без аллокаций. */
    private static Bitmap buildCausticMask(int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = w * 0.5f, cy = h * 0.54f;
        float r = w * 0.44f;
        c.save();
        c.scale(1f, h / (float) w, cx, cy);
        p.setShader(new RadialGradient(cx, cy, r,
                new int[]{0xE0FFFFFF, 0x72FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        c.restore();
        return bmp;
    }

    /**
     * Непрерывная текстура для drawBitmapMesh (ARGB_8888):
     *  - по ширине: размытый водяной мениск (чуть светлее у боковых кромок, прозрачнее в центре);
     *  - по высоте: строго монотонное плавное высыхание от 0% сверху к 100% у самой капли (ZERO «бус»).
     */
    private static Bitmap buildWetStreakBitmap(int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Shader horiz = new LinearGradient(0, 0, w, 0,
                new int[]{0x00C8E6FF, 0xC8D8EEFF, 0x6EBCE0FF, 0xC8D8EEFF, 0x00C8E6FF},
                new float[]{0.02f, 0.24f, 0.50f, 0.76f, 0.98f}, Shader.TileMode.CLAMP);
        Shader vert = new LinearGradient(0, 0, 0, h,
                new int[]{0x00FFFFFF, 0x4CFFFFFF, 0xB8FFFFFF, 0xFFFFFFFF, 0x40FFFFFF},
                new float[]{0.0f, 0.28f, 0.70f, 0.94f, 1.0f}, Shader.TileMode.CLAMP);
        p.setShader(new ComposeShader(horiz, vert, PorterDuff.Mode.DST_IN));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        return bmp;
    }
}

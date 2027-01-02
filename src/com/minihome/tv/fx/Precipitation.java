package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;

import java.util.Random;

/**
 * Слой падающих осадков: снежинки или дождь. Отвечает только за движение
 * и отрисовку летящих частиц — внешний вид задаёт {@link Style} (принцип O),
 * а капли и следы на стекле вынесены в {@link DropSurface} (принципы S и D).
 *
 * Дождь строится в трёх контрастных планах глубины резкости (DOF, 92 частицы):
 *  - дальний (42 шт.): тонкая тусклая пелена за окном;
 *  - средний (36 шт.): чёткие динамичные струи основного дождя;
 *  - ближний (14 шт.): длинные широкие размытые боке-полосы прямо перед стеклом.
 * Каждая капля и каждая росинка на стекле рождается из реально долетевшей капли.
 */
public final class Precipitation implements WeatherLayer, BackdropAware {

    private static final int GROUPS = 3;

    private abstract static class Style {
        final int count;
        final int[] alphas;

        Style(int count, int[] alphas) {
            this.count = count;
            this.alphas = alphas;
        }

        abstract Bitmap sprite(int group);

        int groupOf(int index) {
            return (index * GROUPS) / count;
        }

        float respawnOffset() {
            return 24f;
        }

        abstract void scatter(Random rnd, int[] group, float[] size, float[] speed, float[] drift, float[] freq);

        abstract float lateral(int i, int group, float ptime, float dt, float speed, float drift, float freq);

        abstract int drawSize(int group, float size);

        abstract float spriteScale(float size);

        abstract int alphaOf(int group, float size);

        int tint() {
            return 0xFFFFFFFF;
        }

        float hitChance(int group) {
            return 0f;
        }

        float headX(Bitmap bm, int group) {
            return bm.getWidth() * 0.5f;
        }

        float headY(Bitmap bm, int group) {
            return bm.getHeight() * 0.5f;
        }

        float traceScale(int group, float size) {
            return 1f;
        }
    }

    /** Снег: крупинки падают медленно и кружат, спрайт — шестилучевая звёздочка. */
    private static final class Snow extends Style {
        Snow() {
            super(100, new int[]{252, 214, 168});
        }

        @Override
        int tint() {
            return 0xFFEAF6FF;
        }

        @Override
        Bitmap sprite(int group) {
            if (group == 2) return makeFlake(12, 1);
            return makeFlake(18, group == 0 ? 1 : 0);
        }

        @Override
        void scatter(Random rnd, int[] group, float[] size, float[] speed, float[] drift, float[] freq) {
            for (int i = 0; i < count; i++) {
                // Группируем подряд по группам (0..2) для прямого линейного прохода в draw() без ветвлений.
                group[i] = (i * GROUPS) / count;
                size[i] = 15f + rnd.nextFloat() * 12f;
                speed[i] = 34f + rnd.nextFloat() * 46f;
                drift[i] = 10f + rnd.nextFloat() * 18f;
                freq[i] = 0.5f + rnd.nextFloat() * 0.9f;
            }
        }

        @Override
        float lateral(int i, int g, float ptime, float dt, float speed, float drift, float freq) {
            return (float) Math.sin(ptime * freq + i * 0.7f) * drift * dt;
        }

        @Override
        int drawSize(int group, float size) {
            return Math.round(size * (group == 2 ? 0.66f : 1f));
        }

        @Override
        float spriteScale(float size) {
            return 1f;
        }

        @Override
        int alphaOf(int group, float size) {
            return alphas[group];
        }
    }

    /**
     * Кинематографичный дождь с ярко выраженной глубиной резкости (3 плана):
     *  - план 0 (42 шт.): дальняя водяная дымка (тонкие, короткие, медленные, очень мягкие);
     *  - план 1 (36 шт.): чёткий средний ливень;
     *  - план 2 (14 шт.): редкие длинные широкие размытые полосы прямо перед стеклом (боке).
     */
    private static final class Rain extends Style {
        private static final int[] LEN = {44, 92, 240};
        private static final float[] THICK = {0.92f, 1.55f, 6.4f};
        private static final float[] BLUR = {0.95f, 0.35f, 4.6f};
        private static final float[] SLANTS = {0.105f, 0.145f, 0.190f};
        private static final float[] SPEED_MIN = {370f, 720f, 1260f};
        private static final float[] SPEED_SPAN = {120f, 220f, 400f};
        // Мелкие дальние капли чаще оседают мелкой росой, ближние тяжёлые рождают крупные стекающие капли.
        private static final float[] HIT_PROB = {0.14f, 0.15f, 0.32f};

        Rain() {
            super(92, new int[]{46, 134, 108});
        }

        @Override
        float respawnOffset() {
            return 240f;
        }

        @Override
        int groupOf(int index) {
            if (index < 42) return 0;
            if (index < 78) return 1;
            return 2;
        }

        @Override
        Bitmap sprite(int group) {
            return makeStreak(LEN[group], THICK[group], SLANTS[group], BLUR[group]);
        }

        @Override
        void scatter(Random rnd, int[] group, float[] size, float[] speed, float[] drift, float[] freq) {
            for (int i = 0; i < count; i++) {
                int g = groupOf(i);
                group[i] = g;
                size[i] = 0.76f + rnd.nextFloat() * 0.48f;
                speed[i] = SPEED_MIN[g] + rnd.nextFloat() * SPEED_SPAN[g];
                // Индивидуальная воздушная турбулентность угла (+-1.5°).
                drift[i] = SLANTS[g] + (rnd.nextFloat() - 0.5f) * 0.032f;
                freq[i] = 0f;
            }
        }

        @Override
        float lateral(int i, int g, float ptime, float dt, float speed, float drift, float freq) {
            return -speed * drift * dt;
        }

        @Override
        int drawSize(int group, float size) {
            return 0;
        }

        @Override
        float spriteScale(float size) {
            return size;
        }

        @Override
        int alphaOf(int group, float size) {
            int a = Math.round(alphas[group] * (0.70f + 0.36f * size));
            return a > 255 ? 255 : a;
        }

        @Override
        float hitChance(int group) {
            return HIT_PROB[group];
        }

        @Override
        float headX(Bitmap bm, int group) {
            return padOf(THICK[group], BLUR[group]) + THICK[group] * 0.5f;
        }

        @Override
        float headY(Bitmap bm, int group) {
            return padOf(THICK[group], BLUR[group]) + LEN[group];
        }

        @Override
        float traceScale(int group, float size) {
            // План 0 -> мелкий конденсат/роса (0.20..0.38), план 1 -> средние/крупные, план 2 -> тяжёлые бегущие.
            float base = group == 0 ? 0.30f : (group == 1 ? 0.88f : 1.24f);
            return base * size;
        }
    }

    public static Precipitation snow() {
        return new Precipitation(new Snow(), null);
    }

    public static Precipitation rain(DropSurface surface) {
        return new Precipitation(new Rain(), surface);
    }

    private final Style style;
    private final DropSurface surface;
    private final int count;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dst = new Rect();
    private final Random rnd = new Random();
    private final Bitmap[] sprites = new Bitmap[GROUPS];
    private final float[] headX = new float[GROUPS];
    private final float[] headY = new float[GROUPS];
    private final int[] group;
    private final float[] px, py, speed, size, drift, freq;
    private final float[] hitY;
    private final int[] drawW, drawH, drawAlpha;
    private final int[] groupStart = new int[GROUPS];
    private final int[] groupEnd = new int[GROUPS];
    private boolean seeded;
    private int seedW = -1, seedH = -1;
    private float ptime;

    private Precipitation(Style s, DropSurface surface) {
        this.style = s;
        this.surface = surface;
        this.count = s.count;
        this.group = new int[count];
        this.px = new float[count];
        this.py = new float[count];
        this.speed = new float[count];
        this.size = new float[count];
        this.drift = new float[count];
        this.freq = new float[count];
        this.hitY = new float[count];
        this.drawW = new int[count];
        this.drawH = new int[count];
        this.drawAlpha = new int[count];
    }

    @Override
    public boolean isAnimated() {
        return true;
    }

    @Override
    public void release() {
        for (int g = 0; g < GROUPS; g++) {
            if (sprites[g] != null && !sprites[g].isRecycled()) {
                sprites[g].recycle();
            }
            sprites[g] = null;
        }
        if (surface != null) surface.release();
        seeded = false;
    }

    @Override
    public void setBackdrop(Bitmap backdrop) {
        if (surface instanceof BackdropAware) {
            ((BackdropAware) surface).setBackdrop(backdrop);
        }
    }

    @Override
    public void reset() {
        seeded = false;
        ptime = 0f;
        if (surface != null) surface.reset();
    }

    @Override
    public void step(float dt) {
        if (!seeded) return;
        ptime += dt;
        int w = seedW, h = seedH;
        for (int i = 0; i < count; i++) {
            int g = group[i];
            py[i] += speed[i] * dt;
            px[i] += style.lateral(i, g, ptime, dt, speed[i], drift[i], freq[i]);

            if (surface != null && hitY[i] < Float.MAX_VALUE) {
                float sc = style.spriteScale(size[i]);
                float tipY = py[i] + headY[g] * sc;
                if (tipY >= hitY[i]) {
                    float tipX = px[i] + headX[g] * sc;
                    if (tipX >= 16f && tipX <= w - 16f) {
                        surface.onDropHit(tipX, hitY[i], style.traceScale(g, size[i]));
                    }
                    respawnTop(i, w, h, 0.14f);
                    continue;
                }
            }

            if (py[i] - size[i] > h) {
                respawnTop(i, w, h, 0.25f);
            }
            if (px[i] < -200f) px[i] = w + 120f;
            else if (px[i] > w + 200f) px[i] = -120f;
        }
        if (surface != null) surface.step(dt, h);
    }

    private void respawnTop(int i, int w, int h, float topSpread) {
        py[i] = -style.respawnOffset() - rnd.nextFloat() * h * topSpread;
        px[i] = rnd.nextFloat() * (w + 260f);
        hitY[i] = pickHitY(group[i], h);
    }

    private float pickHitY(int g, int h) {
        if (surface != null && rnd.nextFloat() < style.hitChance(g)) {
            return h * (0.06f + rnd.nextFloat() * 0.86f);
        }
        return Float.MAX_VALUE;
    }

    @Override
    public void draw(Canvas canvas, Rect b) {
        if (!seeded || seedW != b.width() || seedH != b.height()) seed(b);
        if (!seeded) return;
        if (sprites[0] == null) buildSprites();
        if (sprites[0] == null) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(style.tint());
        int lastAlpha = -1;
        for (int g = 0; g < GROUPS; g++) {
            Bitmap bm = sprites[g];
            if (bm == null) continue;
            int end = groupEnd[g];
            for (int i = groupStart[g]; i < end; i++) {
                int a = drawAlpha[i];
                if (a != lastAlpha) {
                    paint.setAlpha(a);
                    lastAlpha = a;
                }
                int x = (int) px[i], y = (int) py[i];
                dst.set(x, y, x + drawW[i], y + drawH[i]);
                canvas.drawBitmap(bm, null, dst, paint);
            }
        }
        if (surface != null) surface.draw(canvas);
        paint.setAlpha(255);
    }

    private void seed(Rect b) {
        int w = b.width(), h = b.height();
        if (w <= 1 || h <= 1) return;
        seedW = w;
        seedH = h;
        seeded = true;
        ptime = 0f;
        buildSprites();
        style.scatter(rnd, group, size, speed, drift, freq);
        for (int g = 0; g < GROUPS; g++) {
            groupStart[g] = count;
            groupEnd[g] = 0;
        }
        for (int i = 0; i < count; i++) {
            px[i] = rnd.nextFloat() * (w + 240f);
            py[i] = rnd.nextFloat() * (h + 260f) - 260f;
            int g = group[i];
            hitY[i] = pickHitY(g, h);
            if (i < groupStart[g]) groupStart[g] = i;
            if (i + 1 > groupEnd[g]) groupEnd[g] = i + 1;
            int s = style.drawSize(g, size[i]);
            if (s > 0) {
                drawW[i] = s;
                drawH[i] = s;
            } else {
                Bitmap bm = sprites[g];
                float sc = style.spriteScale(size[i]);
                drawW[i] = bm == null ? 0 : Math.round(bm.getWidth() * sc);
                drawH[i] = bm == null ? 0 : Math.round(bm.getHeight() * sc);
            }
            drawAlpha[i] = style.alphaOf(g, size[i]);
        }
    }

    private void buildSprites() {
        try {
            for (int g = 0; g < GROUPS; g++) {
                Bitmap bm = style.sprite(g);
                sprites[g] = bm;
                headX[g] = style.headX(bm, g);
                headY[g] = style.headY(bm, g);
            }
        } catch (Throwable ignored) {
            for (int g = 0; g < GROUPS; g++) {
                if (sprites[g] != null && !sprites[g].isRecycled()) sprites[g].recycle();
                sprites[g] = null;
            }
        }
    }

    private static int padOf(float thick, float blur) {
        return Math.round(thick * 1.5f + blur * 2.2f) + 3;
    }

    private static Bitmap makeFlake(int size, int variant) {
        // ALPHA_8: в 4 раза меньше RAM и texture bandwidth на GPU Mali-450; цвет задаёт paint.setColor(tint).
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = size / 2f, cy = size / 2f;
        float r = size / 2f - 1f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33FFFFFF);
        p.setMaskFilter(new BlurMaskFilter(size * 0.18f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, r * 0.42f, p);
        p.setMaskFilter(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, size / 11f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xE6FFFFFF);
        for (int k = 0; k < 6; k++) {
            double a = Math.PI * k / 3.0;
            float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
            c.drawLine(cx, cy, cx + dx * r, cy + dy * r, p);
            if (variant == 1) {
                float bx = cx + dx * r * 0.55f, by = cy + dy * r * 0.55f;
                for (int sd = -1; sd <= 1; sd += 2) {
                    double aa = a + sd * 1.05;
                    c.drawLine(bx, by, bx + (float) Math.cos(aa) * r * 0.34f,
                            by + (float) Math.sin(aa) * r * 0.34f, p);
                }
            }
        }
        return bmp;
    }

    private static Bitmap makeStreak(int len, float thick, float slant, float blur) {
        int dx = Math.max(1, Math.round(len * slant));
        int pad = padOf(thick, blur);
        int w = dx + Math.round(thick) + pad * 2;
        int h = len + pad * 2;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        float x0 = w - pad - thick * 0.5f, y0 = pad;
        float x1 = x0 - dx, y1 = pad + len;
        float dist = (float) Math.hypot(dx, len);
        float nx = len / dist, ny = dx / dist;

        float xm = x0 + (x1 - x0) * 0.76f, ym = y0 + (y1 - y0) * 0.76f;
        float rwTop = thick * 0.14f, rwMid = thick * 0.58f, rwTip = thick * 0.24f;
        Path body = new Path();
        body.moveTo(x0 + nx * rwTop, y0 + ny * rwTop);
        body.quadTo(xm + nx * rwMid, ym + ny * rwMid, x1 + nx * rwTip, y1 + ny * rwTip);
        body.quadTo(x1, y1 + thick * 0.45f, x1 - nx * rwTip, y1 - ny * rwTip);
        body.quadTo(xm - nx * rwMid, ym - ny * rwMid, x0 - nx * rwTop, y0 - ny * rwTop);
        body.close();

        p.setStyle(Paint.Style.FILL);
        if (blur > 0.3f) {
            p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        }
        p.setShader(new LinearGradient(x0, y0, x1, y1,
                new int[]{0x00CBE4FA, 0x38D6ECFF, 0x98E4F4FF, 0xE2F4FCFF, 0x28CBE4FA},
                new float[]{0f, 0.32f, 0.68f, 0.88f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setMaskFilter(null);
        p.setShader(null);
        return bmp;
    }
}

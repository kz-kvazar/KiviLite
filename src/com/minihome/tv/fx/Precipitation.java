package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;

import java.util.Random;

/**
 * Слой падающих осадков: снежинки или дождь. Отвечает только за движение
 * и отрисовку летящих частиц — внешний вид задаёт {@link Style} (принцип O),
 * а следы на стекле вынесены в {@link DropSurface} (принципы S и D).
 *
 * Каждая капля на стекле — это бывшая летевшая капля: доля HIT_CHANCE при
 * появлении сверху получает высоту касания стекла, и в момент достижения её
 * головкой этой точки летевшая капля исчезает и рождает след ровно там же
 * с масштабом, зависящим от её размера. Остальные капли летят до самого низа.
 */
public final class Precipitation implements WeatherLayer {

    private static final int COUNT = 100;
    private static final int GROUPS = 3;
    /** Наклон дождя: одинаковый у движения и у штриха, чтобы капля не «плыла» мимо траектории. */
    private static final float SLANT = 0.22f;
    /** Доля летящих капель, попадающих в «стекло» экрана; остальные пролетают весь экран. */
    private static final float HIT_CHANCE = 0.14f;

    /** Внешний вид и темп одного вида осадков. */
    private abstract static class Style {
        final int[] alphas;

        Style(int[] alphas) {
            this.alphas = alphas;
        }

        abstract Bitmap sprite(int group);

        abstract void scatter(Random rnd, float[] size, float[] speed, float[] drift, float[] freq);

        abstract float lateral(int i, float ptime, float dt, float speed, float drift, float freq);

        abstract int drawSize(int group, float size);

        abstract float spriteScale(float size);

        abstract int alphaOf(int group, float size);

        /** Координаты головки частицы внутри её спрайта (в пикселях спрайта). */
        float headX(Bitmap bm, int group) {
            return bm.getWidth() * 0.5f;
        }

        float headY(Bitmap bm, int group) {
            return bm.getHeight() * 0.5f;
        }

        /** Масштаб следа на стекле от размера именно этой летевшей капли. */
        float traceScale(int group, float size) {
            return 1f;
        }
    }

    /** Снег: крупинки падают медленно и кружат, спрайт — шестилучевая звёздочка. */
    private static final class Snow extends Style {
        Snow() {
            super(new int[]{252, 214, 168});
        }

        @Override
        Bitmap sprite(int group) {
            if (group == 2) return makeFlake(12, 1);
            return makeFlake(18, group == 0 ? 1 : 0);
        }

        @Override
        void scatter(Random rnd, float[] size, float[] speed, float[] drift, float[] freq) {
            for (int i = 0; i < COUNT; i++) {
                size[i] = 15f + rnd.nextFloat() * 12f;
                speed[i] = 34f + rnd.nextFloat() * 46f;
                drift[i] = 10f + rnd.nextFloat() * 18f;
                freq[i] = 0.5f + rnd.nextFloat() * 0.9f;
            }
        }

        @Override
        float lateral(int i, float ptime, float dt, float speed, float drift, float freq) {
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

    /** Дождь: наклонные штрихи с прозрачным верхом и капелькой-головкой, летят быстро. */
    private static final class Rain extends Style {
        private static final int[] LEN = {30, 46, 62};
        private static final int[] THICK = {2, 3, 4};

        Rain() {
            super(new int[]{205, 160, 118});
        }

        @Override
        Bitmap sprite(int group) {
            return makeStreak(LEN[group], THICK[group]);
        }

        @Override
        void scatter(Random rnd, float[] size, float[] speed, float[] drift, float[] freq) {
            for (int i = 0; i < COUNT; i++) {
                size[i] = 0.82f + rnd.nextFloat() * 0.36f;
                speed[i] = 380f + rnd.nextFloat() * 240f;
                drift[i] = 0f;
                freq[i] = 0f;
            }
        }

        @Override
        float lateral(int i, float ptime, float dt, float speed, float drift, float freq) {
            return -speed * SLANT * dt;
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
            int a = Math.round(alphas[group] * size);
            return a > 255 ? 255 : a;
        }

        @Override
        float headX(Bitmap bm, int group) {
            return padOf(THICK[group]) + THICK[group] * 0.5f;
        }

        @Override
        float headY(Bitmap bm, int group) {
            return padOf(THICK[group]) + LEN[group];
        }

        @Override
        float traceScale(int group, float size) {
            // Чем крупнее и длиннее летевшая капля, тем крупнее пятно при ударе о стекло.
            float base = group == 0 ? 0.88f : (group == 1 ? 1.12f : 1.36f);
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
    private final Paint paint = new Paint();
    private final Rect dst = new Rect();
    private final Random rnd = new Random();
    private final Bitmap[] sprites = new Bitmap[GROUPS];
    private final float[] headX = new float[GROUPS];
    private final float[] headY = new float[GROUPS];
    private final float[] px = new float[COUNT], py = new float[COUNT];
    private final float[] speed = new float[COUNT], size = new float[COUNT];
    private final float[] drift = new float[COUNT], freq = new float[COUNT];
    /** Высота касания стекла для капель, летящих в стекло; Float.MAX_VALUE — летит до низа. */
    private final float[] hitY = new float[COUNT];
    private boolean seeded;
    private int seedW = -1, seedH = -1;
    private float ptime;

    private Precipitation(Style s, DropSurface surface) {
        this.style = s;
        this.surface = surface;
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
        for (int i = 0; i < COUNT; i++) {
            py[i] += speed[i] * dt;
            px[i] += style.lateral(i, ptime, dt, speed[i], drift[i], freq[i]);

            if (surface != null && hitY[i] < Float.MAX_VALUE) {
                int g = i % GROUPS;
                float sc = style.spriteScale(size[i]);
                float tipY = py[i] + headY[g] * sc;
                if (tipY >= hitY[i]) {
                    float tipX = px[i] + headX[g] * sc;
                    if (tipX >= 16f && tipX <= w - 16f) {
                        surface.onDropHit(tipX, hitY[i], style.traceScale(g, size[i]));
                    }
                    // Летевшая капля превратилась в каплю на стекле — заново входит сверху.
                    respawnTop(i, w, h, 0.1f);
                    continue;
                }
            }

            if (py[i] - size[i] > h) {
                respawnTop(i, w, h, 0.3f);
            }
            if (px[i] < -80f) px[i] = w + 60f;
            else if (px[i] > w + 80f) px[i] = -60f;
        }
        if (surface != null) surface.step(dt, h);
    }

    private void respawnTop(int i, int w, int h, float topSpread) {
        py[i] = -size[i] - rnd.nextFloat() * h * topSpread;
        px[i] = rnd.nextFloat() * w;
        hitY[i] = pickHitY(h);
    }

    private float pickHitY(int h) {
        if (surface != null && rnd.nextFloat() < HIT_CHANCE) {
            return h * (0.14f + rnd.nextFloat() * 0.72f);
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
        paint.setColor(0xFFFFFFFF);
        paint.setFilterBitmap(true);
        for (int g = 0; g < GROUPS; g++) {
            Bitmap bm = sprites[g];
            for (int i = g; i < COUNT; i += GROUPS) {
                int s = style.drawSize(g, size[i]);
                float sc = style.spriteScale(size[i]);
                int dw, dh;
                if (s > 0) {
                    dw = dh = s;
                } else {
                    dw = Math.round(bm.getWidth() * sc);
                    dh = Math.round(bm.getHeight() * sc);
                }
                paint.setAlpha(style.alphaOf(g, size[i]));
                int x = (int) px[i], y = (int) py[i];
                dst.set(x, y, x + dw, y + dh);
                canvas.drawBitmap(bm, null, dst, paint);
            }
        }
        if (surface != null) surface.draw(canvas);
        paint.setFilterBitmap(false);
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
        style.scatter(rnd, size, speed, drift, freq);
        for (int i = 0; i < COUNT; i++) {
            px[i] = rnd.nextFloat() * w;
            py[i] = -rnd.nextFloat() * h * 1.25f;
            hitY[i] = pickHitY(h);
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
            sprites[0] = null;
        }
    }

    private static int padOf(int thick) {
        return Math.round(thick * 2.4f) + 2;
    }

    /** Снежинка: мягкое ядро и шесть лучей. variant 0 — простая, 1 — с отростками. */
    private static Bitmap makeFlake(int size, int variant) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = size / 2f, cy = size / 2f;
        float r = size / 2f - 1f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33DCEBFF);
        p.setMaskFilter(new android.graphics.BlurMaskFilter(size * 0.18f,
                android.graphics.BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(cx, cy, r * 0.42f, p);
        p.setMaskFilter(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, size / 11f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xE6F2FAFF);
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

    /** Дождевой штрих: мягкое сияние, яркое ядро и головка с ореолом на нижнем конце. */
    private static Bitmap makeStreak(int len, int thick) {
        int dx = Math.max(1, Math.round(len * SLANT));
        int pad = padOf(thick);
        int w = dx + thick + pad * 2, h = len + pad * 2;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float xr = w - pad - thick * 0.5f;
        float x0 = xr, y0 = pad;
        float x1 = xr - dx, y1 = pad + len;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setShader(new LinearGradient(x0, y0, x1, y1,
                0x009FD4FF, 0x4D9FD4FF, Shader.TileMode.CLAMP));
        p.setStrokeWidth(thick * 2.2f);
        c.drawLine(x0, y0, x1, y1, p);
        p.setShader(new LinearGradient(x0, y0, x1, y1,
                0x00EAF7FF, 0xF2F8FFFF, Shader.TileMode.CLAMP));
        p.setStrokeWidth(thick);
        c.drawLine(x0, y0, x1, y1, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x599FD4FF);
        c.drawCircle(x1, y1 - thick * 0.2f, thick * 1.9f, p);
        p.setColor(0xF7FCFFFF);
        c.drawCircle(x1, y1 - thick * 0.2f, thick * 0.95f, p);
        return bmp;
    }
}

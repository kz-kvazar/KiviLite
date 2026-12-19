package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;

import java.util.Random;

/**
 * Слой осадков: снежинки или дождь. Здесь только движение частиц и их копирование
 * на экран — внешний вид и темп задаёт {@link Style}. Новый вид осадков — это новый
 * Style, существующий код не меняется (принцип O); фон знает осадки только через
 * контракт {@link WeatherLayer} (принцип D).
 *
 * Спрайты собираются один раз, частицы рисуются тремя группами прозрачности
 * (дальний план тусклее и мельче) — три смены состояния краски на кадр, не сто.
 */
public final class Precipitation implements WeatherLayer {

    private static final int COUNT = 100;
    private static final int GROUPS = 3;
    /** Наклон дождя: на каждый пиксель вниз штрих уходит влево на SLANT.
     *  Один и тот же коэффициент у движения и у картинки — штрих не «плывёт» мимо траектории. */
    private static final float SLANT = 0.22f;

    /** Внешний вид и темп одного вида осадков. */
    private abstract static class Style {
        /** Прозрачность по группам: 0 — ближайший слой, 2 — дальний. */
        final int[] alphas;

        Style(int[] alphas) {
            this.alphas = alphas;
        }

        /** Спрайт группы: собирается один раз при первом кадре. */
        abstract Bitmap sprite(int group);

        /** Разброс частиц по размеру, скорости и боковому дрейфу. */
        abstract void scatter(Random rnd, float[] size, float[] speed, float[] drift, float[] freq);

        /** Боковое смещение частицы i за шаг dt: кружение снега или наклон дождя. */
        abstract float lateral(int i, float ptime, float dt, float speed, float drift, float freq);

        /** Размер спрайта на экране; 0 — рисуем в натуральную величину спрайта. */
        abstract int drawSize(int group, float size);

        /** Множитель к натуральному размеру спрайта: разброс капель по длине. */
        abstract float spriteScale(float size);

        /** Прозрачность частицы: в группе капли ещё и по-разному тусклые. */
        abstract int alphaOf(int group, float size);

        /** Оставляет ли следы на «стекле» экрана: у дождя — да, у снега — нет. */
        abstract boolean leavesTraces();
    }

    /** Снег: крупинки падают медленно и кружат, спрайт — шестилучевая звёздочка. */
    private static final class Snow extends Style {
        private final int[] styleAlphas;

        Snow() {
            super(new int[]{252, 214, 168});
            styleAlphas = alphas;
        }

        @Override
        Bitmap sprite(int group) {
            if (group == 2) return makeFlake(12, 1);
            return makeFlake(18, group == 0 ? 1 : 0);
        }

        @Override
        void scatter(Random rnd, float[] size, float[] speed, float[] drift, float[] freq) {
            for (int i = 0; i < COUNT; i++) {
                size[i] = 15f + rnd.nextFloat() * 12f;               // снежинка: от 15 до 27 точек
                speed[i] = 34f + rnd.nextFloat() * 46f;              // падает медленно
                drift[i] = 10f + rnd.nextFloat() * 18f;              // и кружит
                freq[i] = 0.5f + rnd.nextFloat() * 0.9f;
            }
        }

        @Override
        float lateral(int i, float ptime, float dt, float speed, float drift, float freq) {
            return (float) Math.sin(ptime * freq + i * 0.7f) * drift * dt;
        }

        @Override
        int drawSize(int group, float size) {
            return Math.round(size * (group == 2 ? 0.66f : 1f));     // дальний план мельче
        }

        @Override
        float spriteScale(float size) {
            return 1f;                                               // размер уже в drawSize
        }

        @Override
        int alphaOf(int group, float size) {
            return styleAlphas[group];                               // вся прозрачность — в группе
        }

        @Override
        boolean leavesTraces() {
            return false;                                            // снежинка стекла не касается
        }
    }

    /** Дождь: наклонные штрихи с прозрачным верхом и капелькой-головкой, летят быстро. */
    private static final class Rain extends Style {
        private static final int[] LEN = {30, 46, 62};               // длина штриха по группам
        private static final int[] THICK = {2, 3, 4};                // толщина по группам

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
                size[i] = 0.82f + rnd.nextFloat() * 0.36f;           // разброс капель по длине
                speed[i] = 380f + rnd.nextFloat() * 240f;            // летит быстро
                drift[i] = 0f;
                freq[i] = 0f;
            }
        }

        @Override
        float lateral(int i, float ptime, float dt, float speed, float drift, float freq) {
            return -speed * SLANT * dt;                              // дождь идёт под наклоном
        }

        @Override
        int drawSize(int group, float size) {
            return 0;                                                // штрих — в натуральную величину
        }

        @Override
        float spriteScale(float size) {
            return size;                                             // 0,82–1,18 от длины спрайта
        }

        @Override
        int alphaOf(int group, float size) {
            int a = Math.round(alphas[group] * size);                // короткие капли тусклее
            return a > 255 ? 255 : a;
        }

        @Override
        boolean leavesTraces() {
            return true;                                             // капля долетает до «стекла» экрана
        }
    }

    public static Precipitation snow() {
        return new Precipitation(new Snow());
    }

    public static Precipitation rain() {
        return new Precipitation(new Rain());
    }

    private final Style style;
    private final Paint paint = new Paint();
    private final Rect dst = new Rect();
    private final Random rnd = new Random();
    private final Bitmap[] sprites = new Bitmap[GROUPS];
    private final float[] px = new float[COUNT], py = new float[COUNT];
    private final float[] speed = new float[COUNT], size = new float[COUNT];
    private final float[] drift = new float[COUNT], freq = new float[COUNT];
    private boolean seeded;
    private int seedW = -1, seedH = -1;
    private float ptime;

    // Следы капель на «стекле» экрана: капля долетает до своей высоты и исчезает,
    // а в точке её падения остаётся контур капли с бликом. Контур хаотично сползает
    // вниз, оставляя влажный путь, затем всё вместе медленно высыхает.
    // Кольцевой буфер и массивы пути — без аллокаций в кадре.
    private static final int TRACES = 20;
    private static final float TRACE_LIFE = 4.0f;                    // сколько живёт след, с
    private static final int TRAIL = 10;                             // штампов влажного пути на след
    private final float[] tx = new float[TRACES], ty = new float[TRACES];
    private final float[] tscale = new float[TRACES], tvy = new float[TRACES];
    private final float[] tvx = new float[TRACES], tphase = new float[TRACES];
    private final float[] tlife = new float[TRACES];
    private final float[] trailX = new float[TRACES * TRAIL];
    private final float[] trailY = new float[TRACES * TRAIL];
    private final int[] tn = new int[TRACES];                        // записано точек пути
    private final float[] tdist = new float[TRACES];                 // путь до следующей точки следа
    private final float[] hitY = new float[COUNT];                   // высота «стекла» для каждой капли
    private int traceHead;
    private Bitmap traceSprite;                                      // мутное пятно: контур и штампы пути

    private Precipitation(Style s) {
        style = s;
    }

    @Override
    public void reset() {
        // Частицы рассыпаются заново при первом шаге после смены эффекта.
        seeded = false;
        ptime = 0f;
        for (int i = 0; i < TRACES; i++) tlife[i] = 0f;              // старые следы высыхают сразу
    }

    @Override
    public void step(float dt) {
        if (!seeded) return;
        ptime += dt;
        int w = seedW, h = seedH;
        boolean traces = style.leavesTraces();
        for (int i = 0; i < COUNT; i++) {
            py[i] += speed[i] * dt;
            px[i] += style.lateral(i, ptime, dt, speed[i], drift[i], freq[i]);
            if (traces && py[i] >= hitY[i]) {                        // капля долетела до «стекла»
                if (rnd.nextFloat() < 0.07f) {                       // след остаётся не от каждой капли
                    spawnTrace(px[i], hitY[i], 0.8f + rnd.nextFloat() * 0.8f);
                    py[i] = -size[i] - rnd.nextFloat() * h * 0.1f;   // капля исчезла — новая летит сверху
                    px[i] = rnd.nextFloat() * w;
                    hitY[i] = h * (0.18f + rnd.nextFloat() * 0.72f);
                    continue;
                }
                hitY[i] = h + 200f;                                  // стекла не коснулась — летит до низа
            }
            if (py[i] - size[i] > h) {                               // ушла за низ — входит сверху заново
                py[i] = -size[i] - rnd.nextFloat() * h * 0.3f;
                px[i] = rnd.nextFloat() * w;
                hitY[i] = h * (0.18f + rnd.nextFloat() * 0.72f);
            }
            if (px[i] < -80f) px[i] = w + 60f;
            else if (px[i] > w + 80f) px[i] = -60f;
        }
        if (traces) stepTraces(dt, h);
    }

    /** Скольжение контуров по «стеклу»: хаотичный дрейф в стороны плюс сползание вниз. */
    private void stepTraces(float dt, int h) {
        float bottom = h * 0.97f;
        for (int i = 0; i < TRACES; i++) {
            if (tlife[i] <= 0f) continue;
            tlife[i] -= dt;
            if (tlife[i] <= 1.0f) continue;                          // фаза высыхания — след на месте
            if (ty[i] >= bottom) continue;                           // до нижней кромки не доезжает
            tvx[i] += (rnd.nextFloat() - 0.5f) * 140f * dt;          // хаотичный дрейф по горизонтали
            tvx[i] *= 1f - 1.4f * dt;
            if (tvx[i] > 18f) tvx[i] = 18f;
            else if (tvx[i] < -18f) tvx[i] = -18f;
            float vy = tvy[i] * (0.8f + 0.4f * (float) Math.sin(ptime * 2f + tphase[i]));
            float nx = tx[i] + tvx[i] * dt, ny = ty[i] + vy * dt;
            float ddx = nx - tx[i], ddy = ny - ty[i];
            tdist[i] += (float) Math.sqrt(ddx * ddx + ddy * ddy);
            tx[i] = nx;
            ty[i] = ny;
            if (tdist[i] >= 8f && tn[i] < TRAIL) {                   // очередная точка влажного пути
                tdist[i] = 0f;
                trailX[i * TRAIL + tn[i]] = nx;
                trailY[i * TRAIL + tn[i]] = ny;
                tn[i]++;
            }
        }
    }

    /** Контур капли на «стекле» в точке её падения; буфер полон — выталкивает самый старый. */
    private void spawnTrace(float x, float y, float scale) {
        int i = traceHead;
        traceHead = (traceHead + 1) % TRACES;
        tx[i] = x;
        ty[i] = y;
        tscale[i] = scale;
        tvx[i] = (rnd.nextFloat() - 0.5f) * 10f;
        tvy[i] = 10f + rnd.nextFloat() * 12f;
        tphase[i] = rnd.nextFloat() * 6.28f;
        tlife[i] = TRACE_LIFE;
        tn[i] = 1;
        tdist[i] = 0f;
        trailX[i * TRAIL] = x;
        trailY[i * TRAIL] = y;
    }

    @Override
    public void draw(Canvas canvas, Rect b) {
        if (!seeded || seedW != b.width() || seedH != b.height()) seed(b);
        if (!seeded) return;                          // разметка ещё не прошла
        if (sprites[0] == null) buildSprites();
        if (sprites[0] == null) return;               // не удалось собрать спрайты
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setFilterBitmap(true);                  // спрайт рисуется своего размера — сглаживание по краям
        for (int g = 0; g < GROUPS; g++) {
            Bitmap bm = sprites[g];
            for (int i = g; i < COUNT; i += GROUPS) {
                int s = style.drawSize(g, size[i]);
                float sc = style.spriteScale(size[i]);
                int dw, dh;
                if (s > 0) {
                    dw = dh = s;
                } else {
                    dw = Math.round(bm.getWidth() * sc);   // штрих — пропорционально, без искажений
                    dh = Math.round(bm.getHeight() * sc);
                }
                paint.setAlpha(style.alphaOf(g, size[i]));
                int x = (int) px[i], y = (int) py[i];
                dst.set(x, y, x + dw, y + dh);
                canvas.drawBitmap(bm, null, dst, paint);
            }
        }
        if (style.leavesTraces()) drawTraces(canvas);
        paint.setFilterBitmap(false);
        paint.setAlpha(255);
    }

    /**
     * Следы поверх падающих капель — мутные, почти прозрачные, без ярких колец.
     * В момент удара пятно расплющивается: становится шире, подрастает и выравнивается
     * до однородного. Дальше пятно хаотично сползает, штампуя позади себя влажную
     * полосу чуть у́же самого пятна; в конце жизни всё вместе медленно высыхает.
     */
    private void drawTraces(Canvas canvas) {
        if (traceSprite == null) buildTraceSprite();
        if (traceSprite == null) return;
        int bw = traceSprite.getWidth(), bh = traceSprite.getHeight();
        paint.setStyle(Paint.Style.FILL);
        paint.setFilterBitmap(true);
        for (int i = 0; i < TRACES; i++) {
            float l = tlife[i];
            if (l <= 0f) continue;
            float age = TRACE_LIFE - l;
            float k = Math.min(1f, Math.min(age / 0.25f, l / 1.2f)); // проявление и высыхание
            if (k <= 0.02f) continue;
            float sc = tscale[i];
            if (tn[i] >= 2) {                                        // влажная полоса из штампов пятна
                int base = i * TRAIL;
                int tw = (int) (bw * 0.62f * sc), th = (int) (bh * 0.5f * sc);
                for (int j = 0; j < tn[i]; j++) {
                    paint.setAlpha((int) (95 * k * (0.75f + 0.25f * j / (tn[i] - 1))));
                    int x = (int) trailX[base + j] - tw / 2, y = (int) trailY[base + j] - th / 2;
                    dst.set(x, y, x + tw, y + th);
                    canvas.drawBitmap(traceSprite, null, dst, paint);
                }
            }
            // пятно следа: при ударе расплющивается (шире, ниже) и подрастает до однородного
            float grow = 0.6f + 0.4f * Math.min(1f, age / 0.25f);
            float sx = 1.35f - 0.35f * Math.min(1f, age / 0.45f);    // расплющивание по горизонтали
            float sy = 0.85f + 0.15f * Math.min(1f, age / 0.45f);
            int dw = (int) (bw * sc * grow * sx), dh = (int) (bh * sc * grow * sy);
            paint.setAlpha((int) (125 * k));
            int x = (int) tx[i] - dw / 2, y = (int) ty[i] - dh / 2;
            dst.set(x, y, x + dw, y + dh);
            canvas.drawBitmap(traceSprite, null, dst, paint);
        }
    }

    /**
     * Спрайт следа: мутное однородное пятно с мягким краем — плотная середина,
     * никакой яркой сердцевины. Собирается один раз.
     */
    private void buildTraceSprite() {
        try {
            int w = 26, h = 34;
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float r = w * 0.44f;                                     // овал целиком внутри битмапа
            c.save();
            c.scale(1f, h / (float) w);                              // круг растягивается в овал
            p.setShader(new android.graphics.RadialGradient(w / 2f, w / 2f, r,
                    new int[]{0x59A8CCFF, 0x59A8CCFF, 0x00A8CCFF},   // однородная середина, мягкий край
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(w / 2f, w / 2f, r, p);
            c.restore();
            traceSprite = bmp;
        } catch (Throwable ignored) {
            traceSprite = null;
        }
    }

    /** Раскладываем частицы по экрану; при разметке шире прежней — рассыпаем заново. */
    private void seed(Rect b) {
        int w = b.width(), h = b.height();
        if (w <= 1 || h <= 1) return;                 // разметка ещё не прошла
        seedW = w;
        seedH = h;
        seeded = true;
        ptime = 0f;
        buildSprites();
        style.scatter(rnd, size, speed, drift, freq);
        for (int i = 0; i < COUNT; i++) {
            px[i] = rnd.nextFloat() * w;
            py[i] = -rnd.nextFloat() * h * 1.25f;     // часть уже в пути, часть входит сверху
            hitY[i] = h * (0.18f + rnd.nextFloat() * 0.72f);
        }
    }

    /** Спрайты групп собираем один раз — при первом кадре с разметкой. */
    private void buildSprites() {
        try {
            for (int g = 0; g < GROUPS; g++) {
                sprites[g] = style.sprite(g);
            }
        } catch (Throwable ignored) {
            sprites[0] = null;
        }
    }

    /**
     * Снежинка: мягкое ядро и шесть лучей. variant 0 — простая, 1 — с отростками.
     * Сглаживание считается один раз при сборке картинки, в кадре остаётся только копирование.
     */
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
        c.drawCircle(cx, cy, r * 0.42f, p);                   // мягкое свечение в середине
        p.setMaskFilter(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, size / 11f));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0xE6F2FAFF);                               // чуть мягче чистого белого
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

    /**
     * Дождевой штрих: диагональная линия под углом SLANT, летит вниз и влево
     * ({@code lateral} в Rain смещает частицу на -SLANT за каждый пиксель вниз),
     * поэтому штрих лежит на траектории и не «плывёт» мимо падения.
     *
     * Красота собирается тремя проходами при сборке спрайта (в кадре — одно
     * копирование): мягкое сияние вокруг струи, тонкое яркое ядро и головка
     * с ореолом — по бокам струя голубеет и тает, к низу горит белым.
     */
    private static Bitmap makeStreak(int len, int thick) {
        int dx = Math.max(1, Math.round(len * SLANT));
        int pad = Math.round(thick * 2.4f) + 2;               // запас под сияние и головку
        int w = dx + thick + pad * 2, h = len + pad * 2;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float xr = w - pad - thick * 0.5f;            // верхний конец у правого края
        float x0 = xr, y0 = pad;
        float x1 = xr - dx, y1 = pad + len;           // нижний конец левее верхнего
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        // 1) мягкое сияние: широкая полупрозрачная струя, книзу чуть ярче
        p.setShader(new LinearGradient(x0, y0, x1, y1,
                0x009FD4FF, 0x4D9FD4FF, Shader.TileMode.CLAMP));
        p.setStrokeWidth(thick * 2.2f);
        c.drawLine(x0, y0, x1, y1, p);
        // 2) ядро: кверху растворяется в ноль, книзу горит почти белым
        p.setShader(new LinearGradient(x0, y0, x1, y1,
                0x00EAF7FF, 0xF2F8FFFF, Shader.TileMode.CLAMP));
        p.setStrokeWidth(thick);
        c.drawLine(x0, y0, x1, y1, p);
        // 3) головка: голубой ореол и яркое ядро на нижнем конце
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x599FD4FF);
        c.drawCircle(x1, y1 - thick * 0.2f, thick * 1.9f, p);
        p.setColor(0xF7FCFFFF);
        c.drawCircle(x1, y1 - thick * 0.2f, thick * 0.95f, p);
        return bmp;
    }
}

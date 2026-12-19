package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import com.minihome.tv.core.Style;
import com.minihome.tv.weather.WeatherEffects;

/**
 * Фон главного экрана: северное сияние и погодные слои поверх него.
 * Сам фон умеет только сияние: кадры рисуются один раз в уменьшенном размере,
 * дальше идёт только их копирование, поэтому движение почти не стоит процессора.
 * Погода (солнце, дождь, снег) живёт в отдельных слоях за контрактом {@link WeatherLayer}:
 * новый эффект добавляется новым классом, без правки фона.
 */
public final class WeatherBackground extends Drawable {

    /** Плотность экрана: размеры занавесей заданы в dp. */
    private final float density;

    public WeatherBackground(android.content.Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    /** Сколько кадров в цикле движения: больше — плавнее, но и памяти больше. */
    private static final int FRAMES = 20;
    /** Во сколько раз уменьшаем кадр при растяжении на весь экран: 8 — 240x135 точек
     *  на 1920x1080, ступенек не видно, а 20 кадров занимают около 2,6 МБ. */
    private static final int SCALE = 8;

    // DITHER_FLAG сглаживает переходы между уровнями цвета — без него на плавных
    // градиентах видны полосы (в 8-битном цвете всего 256 уровней на канал).
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private Bitmap[] frames;
    private int cacheW, cacheH, frameIdx, prevIdx;
    /** Сколько кадров уже готово (пишется из фонового потока, читается на экране). */
    private volatile int readyCount;
    /** Плотность перехода к текущему кадру: предыдущий гаснет, новый проявляется. */
    private float blend = 1f;

    /** Погодные слои по коду эффекта: 0 — чисто, 1 — солнце, 2 — дождь, 3 — снег. */
    private final WeatherLayer[] layers = {
            null, new SunLayer(), Precipitation.rain(), Precipitation.snow()
    };
    private int effect = WeatherEffects.PLAIN;

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (frames == null || cacheW != b.width() || cacheH != b.height()) {
            buildFrames(b.width(), b.height());
        }
        Bitmap shown = frames == null ? null : frames[frameIdx];
        if (shown == null) {
            paintBackground(canvas, b, 0f);
        } else {
            Bitmap prev = frames[prevIdx];
            if (prev != null && prev != shown && blend < 1f) {
                // Новый кадр — основа, старый поверх него гаснет: у старого прозрачность растёт,
                // у нового падает. Поэтому смена картинки идёт мягко, а не подменой кадра.
                canvas.drawBitmap(shown, null, b, paint);
                paint.setAlpha((int) (255 * (1f - blend)));
                canvas.drawBitmap(prev, null, b, paint);
                paint.setAlpha(255);
            } else {
                canvas.drawBitmap(shown, null, b, paint);
            }
        }
        WeatherLayer layer = layers[effect];
        if (layer != null) layer.draw(canvas, b);
    }

    /**
     * Следующий кадр движения. Вызывается по таймеру, пока лаунчер на экране.
     * Стоит это ровно одну копию картинки — поэтому аврора не грузит процессор.
     */
    public void nextFrame() {
        if (frames == null) return;
        int next = (frameIdx + 1) % FRAMES;
        if (next >= readyCount) return;      // кадр ещё рисуется — стоим на текущем
        prevIdx = frameIdx;
        frameIdx = next;
        blend = 0f;                          // начинаем переход прозрачности
        invalidateSelf();
    }

    /** Шаг перехода: старый кадр гаснет, новый проявляется. Вызывается каждый кадр экрана. */
    public void fadeStep() {
        if (blend >= 1f) return;
        blend += 1f / 4f;                    // 4 шага по 66 мс ≈ 265 мс — как в проверенном режиме
        if (blend > 1f) blend = 1f;
        invalidateSelf();
    }

    /** Шаг погодного слоя по таймеру: слой сам двигает частицы, фон только перерисовывается. */
    public void stepParticles(float dt) {
        WeatherLayer layer = layers[effect];
        if (layer == null) return;
        layer.step(dt);
        invalidateSelf();
    }

    /** Смена погодного эффекта: слой начинается с чистого состояния, экран перерисовывается сразу. */
    public void setEffect(int e) {
        if (e == effect) return;
        effect = e;
        WeatherLayer layer = layers[e];
        if (layer != null) layer.reset();
        invalidateSelf();
    }

    /**
     * Кадры движения рисуем один раз в уменьшенном разрешении и потом только копируем.
     * Так анимация почти не стоит процессора: смена кадра — это одна копия картинки.
     * Первый кадр делаем сразу (экран не ждёт), остальные — в фоновом потоке с низким
     * приоритетом, чтобы не мешать отрисовке интерфейса и запуску приложений.
     */
    private void buildFrames(final int w, final int h) {
        cacheW = w;
        cacheH = h;
        frameIdx = 0;
        prevIdx = 0;
        readyCount = 0;
        try {
            frames = new Bitmap[FRAMES];
            frames[0] = makeFrame(w, h, 0f);
            readyCount = 1;
        } catch (Throwable t) {
            frames = null;
            return;
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                for (int i = 1; i < FRAMES; i++) {
                    try {
                        frames[i] = makeFrame(w, h, i / (float) FRAMES);
                        readyCount = i + 1;
                    } catch (Throwable e) {
                        return;
                    }
                }
            }
        }, "bg-frames");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private Bitmap makeFrame(int w, int h, float phase) {
        Bitmap bm = Bitmap.createBitmap(
                Math.max(1, w / SCALE), Math.max(1, h / SCALE), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.scale(1f / SCALE, 1f / SCALE);
        paintBackground(c, new Rect(0, 0, w, h), phase);
        return bm;
    }

    private void paintBackground(Canvas canvas, Rect b, float phase) {
        float w = b.width(), h = b.height();

        // Ночное небо
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, b.top, 0, b.bottom, Style.BG_TOP, Style.BG_BOTTOM, Shader.TileMode.CLAMP));
        canvas.drawRect(b, paint);
        paint.setShader(null);

        // Занавеси северного сияния — без точек и звёзд.
        // Полосы продлены за нижнюю кромку (botF больше единицы): раньше они заканчивались
        // на 84-100% высоты, и нижняя треть экрана оставалась ровной чёрной.
        curtain(canvas, b, 0.09f, 0.32f, 1.40f, 0x3BE8A8, 0x52, phase, 0);   // зелёный
        curtain(canvas, b, 0.32f, 0.48f, 1.45f, 0x2FD8D8, 0x44, phase, 1);   // бирюзовый до самого низа
        curtain(canvas, b, 0.44f, 0.34f, 1.38f, 0xFFB733, 0x4A, phase, 5);   // жёлтый - 557,7 нм, главный цвет сияния
        curtain(canvas, b, 0.56f, 0.30f, 1.33f, 0x8A6CF0, 0x3E, phase, 2);   // фиолетовый
        curtain(canvas, b, 0.79f, 0.36f, 1.43f, 0x3BE8A8, 0x30, phase, 3);   // ещё зелёный
        curtain(canvas, b, 0.98f, 0.26f, 1.29f, 0x5AD8FF, 0x28, phase, 4);   // голубой у правого края

        // Мягкое свечение у верхней кромки — медленно дышит
        int glowA = (int) (0x22 * (0.60f + 0.40f * (float) Math.sin(phase * 2 * Math.PI)));
        if (glowA < 5) glowA = 5;
        paint.setShader(new RadialGradient(w * 0.5f, b.top, w * 0.75f,
                new int[]{(glowA << 24) | 0x5FE8C0, 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(b.left, b.top, b.right, h * 0.5f, paint);
        paint.setShader(null);

        // Плавное затухание до самого низа: без чёрного, в тёмно-синий
        paint.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                new int[]{0x00000000, 0x100A1024, 0x260C1430, 0x440C1430, 0x620E1630, 0x7A0E1630},
                new float[]{0f, 0.25f, 0.48f, 0.68f, 0.88f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(b, paint);
        paint.setShader(null);

        // Виньетка по краям
        paint.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.76f,
                new int[]{0x00000000, 0x00000000, 0x380C1430}, new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(b, paint);
        paint.setShader(null);
    }

    /**
     * Занавесь сияния: волнистая вертикальная полоса.
     * Края мягкие по бокам, а книзу полоса растворяется — резкой границы нет.
     */
    private void curtain(Canvas canvas, Rect b, float cxF, float hwF, float botF,
                         int color, int alpha, float phase, int idx) {
        float w = b.width(), h = b.height();

        // Движение задаём фазой. Множители ЦЕЛЫЕ — тогда цикл замкнут и переход
        // последнего кадра в первый незаметен: швов в анимации нет.
        // У каждой полосы своя скорость хода (1/2/3 оборота за цикл) и своя начальная
        // фаза, поэтому полосы не идут в такт и не собираются в одних и тех же местах.
        float ph = phase + idx * 0.43f;                 // один оборот за цикл, но фаза у каждой своя
        float sway = (float) Math.sin(2 * Math.PI * ph);                    // блуждание в стороны
        float breathe = (float) Math.sin(2 * Math.PI * (ph * 2 + 0.31f));   // дыхание по ширине
        float pulse = (float) Math.sin(2 * Math.PI * (ph * 3 + 0.62f));     // мерцание яркости

        cxF += 0.038f * sway;                           // прежний размах (было 0.085 — выходила дискотека)
        hwF *= (1f + 0.15f * breathe);
        botF += 0.050f * pulse;
        int a = (int) (alpha * (0.78f + 0.22f * (pulse * 0.5f + 0.5f)));
        if (a < 4) a = 4;
        if (a > 255) a = 255;

        float cx = b.left + w * cxF, hw = w * hwF, bot = b.top + h * botF;
        int c = (a << 24) | (color & 0x00FFFFFF);
        Path p = new Path();
        p.moveTo(cx - hw, b.top - dp(4));
        p.cubicTo(cx - hw * 1.18f, h * 0.22f, cx - hw * 0.68f, h * 0.48f, cx - hw * 0.92f, bot);
        p.lineTo(cx + hw * 0.92f, bot);
        p.cubicTo(cx + hw * 0.68f, h * 0.48f, cx + hw * 1.18f, h * 0.22f, cx + hw, b.top - dp(4));
        p.close();

        // Мягкие края по бокам
        Shader side = new LinearGradient(cx - hw, 0, cx + hw, 0,
                new int[]{0x00000000, c, c, 0x00000000}, new float[]{0f, 0.32f, 0.68f, 1f}, Shader.TileMode.CLAMP);
        // И плавное растворение книзу — строго до нуля у нижней кромки
        Shader fadeOut = new LinearGradient(0, b.top, 0, bot,
                new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0xA0FFFFFF, 0x28FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.30f, 0.62f, 0.86f, 1f}, Shader.TileMode.CLAMP);
        paint.setShader(new ComposeShader(side, fadeOut, PorterDuff.Mode.DST_IN));
        canvas.drawPath(p, paint);
        paint.setShader(null);
    }

    @Override
    public void setAlpha(int alpha) {
        // Плотность фона задаётся самим рисунком, отдельная прозрачность не нужна.
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter cf) {
        // Фильтры не используются.
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}

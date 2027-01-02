package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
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

import com.minihome.tv.weather.WeatherEffects;

import com.minihome.tv.core.Threads;

import java.util.concurrent.ExecutorService;

/**
 * Фон главного экрана: северное сияние и погодные слои поверх него.
 * Не зависит от пакета core (цвета фона передаются в конструктор -> 0 циклов пакетов),
 * сам управляет расписанием кадров анимации (tickAnimation / tickIntervalMs)
 * и освобождает Bitmap-буферы в release().
 */
public final class WeatherBackground extends Drawable {

    private static final int FRAMES = 20;
    private static final int SCALE = 8;
    private static final long MOTION_INTERVAL_MS = 33L;
    /** 198 мс в покое: сохраняет ритм 594 мс/кадр и 198 мс/фейд, но в 3× реже будит Looper. */
    private static final long IDLE_INTERVAL_MS = 198L;

    private static final int[] DIM_COLORS = {
            0x00000000, 0x100A1024, 0x260C1430, 0x440C1430, 0x620E1630, 0x7A0E1630
    };
    private static final float[] DIM_STOPS = {0f, 0.25f, 0.48f, 0.68f, 0.88f, 1f};
    private static final int[] VIGNETTE_COLORS = {0x00000000, 0x00000000, 0x380C1430};
    private static final float[] VIGNETTE_STOPS = {0f, 0.62f, 1f};
    private static final float[] CURTAIN_SIDE_STOPS = {0f, 0.32f, 0.68f, 1f};
    private static final int[] CURTAIN_FADE_COLORS = {
            0xFFFFFFFF, 0xFFFFFFFF, 0xA0FFFFFF, 0x28FFFFFF, 0x00FFFFFF
    };
    private static final float[] CURTAIN_FADE_STOPS = {0f, 0.30f, 0.62f, 0.86f, 1f};

    private static final ExecutorService FRAME_EXEC = Threads.pool(1, 15L, Thread.MIN_PRIORITY, "bg-frames");

    private final float density;
    private final int bgTop;
    private final int bgBottom;
    private final WeatherLayer[] layers;
    private final BackdropAware[] backdropTargets;
    private final WeatherLayer holidayOverlay;
    /** Paint только для UI-потока (draw): без лишнего ANTI_ALIAS для прямоугольных drawBitmap/drawRect. */
    private final Paint drawPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    private volatile Bitmap[] frames;
    private int cacheW, cacheH, frameIdx, prevIdx;
    private volatile int readyCount;
    private float blend = 1f;
    private int effect = WeatherEffects.PLAIN;
    private boolean holidayActive;
    private int masterAlpha = 255;
    private int animTick;

    public WeatherBackground(float density, int bgTop, int bgBottom, WeatherLayer[] layers) {
        this(density, bgTop, bgBottom, layers, null);
    }

    public WeatherBackground(float density, int bgTop, int bgBottom,
                             WeatherLayer[] layers, WeatherLayer holidayOverlay) {
        this.density = density;
        this.bgTop = bgTop;
        this.bgBottom = bgBottom;
        this.layers = layers;
        this.backdropTargets = new BackdropAware[layers.length];
        for (int i = 0; i < layers.length; i++) {
            if (layers[i] instanceof BackdropAware) {
                this.backdropTargets[i] = (BackdropAware) layers[i];
            }
        }
        this.holidayOverlay = holidayOverlay;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private static Paint newFramePaint() {
        return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    }

    private WeatherLayer layerOf(int e) {
        return (e >= 0 && e < layers.length) ? layers[e] : null;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int bw = b.width(), bh = b.height();
        if (bw <= 1 || bh <= 1) return;
        if (frames == null || cacheW != bw || cacheH != bh) {
            buildFrames(bw, bh);
        }
        Bitmap[] arr = frames;
        Bitmap shown = (arr != null && frameIdx < arr.length) ? arr[frameIdx] : null;
        if (shown == null || shown.isRecycled()) {
            drawPaint.setShader(null);
            drawPaint.setColor(bgTop);
            drawPaint.setAlpha(masterAlpha);
            canvas.drawRect(b, drawPaint);
        } else {
            Bitmap prev = prevIdx < arr.length ? arr[prevIdx] : null;
            if (prev != null && !prev.isRecycled() && prev != shown && blend < 1f) {
                drawPaint.setAlpha(masterAlpha);
                canvas.drawBitmap(shown, null, b, drawPaint);
                drawPaint.setAlpha((int) (masterAlpha * (1f - blend)));
                canvas.drawBitmap(prev, null, b, drawPaint);
                drawPaint.setAlpha(masterAlpha);
            } else {
                drawPaint.setAlpha(masterAlpha);
                canvas.drawBitmap(shown, null, b, drawPaint);
            }
        }
        WeatherLayer layer = layerOf(effect);
        if (layer != null) {
            BackdropAware target = backdropTargets[effect];
            if (target != null) target.setBackdrop(shown);
            layer.draw(canvas, b);
        }
        if (holidayActive && holidayOverlay != null) {
            holidayOverlay.draw(canvas, b);
        }
    }

    public boolean hasMotion() {
        WeatherLayer layer = layerOf(effect);
        return (layer != null && layer.isAnimated())
                || (holidayActive && holidayOverlay != null && holidayOverlay.isAnimated());
    }

    /** Интервал следующего кадра: 30 FPS при движущихся слоях, ~5 FPS (198 мс) в покое. */
    public long tickIntervalMs() {
        return hasMotion() ? MOTION_INTERVAL_MS : IDLE_INTERVAL_MS;
    }

    /**
     * Один шаг фоновой анимации (сияние + осадки) с единственным invalidateSelf().
     * Расписание смены кадров инкапсулировано внутри фонового слоя (MVC).
     */
    public void tickAnimation() {
        animTick++;
        if (hasMotion()) {
            stepMotionFrame(MOTION_INTERVAL_MS / 1000f, animTick % 18 == 0, animTick % 6 == 0);
        } else if (animTick % 3 == 0) {
            nextFrame();
        } else {
            fadeStep();
        }
    }

    public void nextFrame() {
        if (frames == null) return;
        int next = (frameIdx + 1) % FRAMES;
        if (next >= readyCount) return;
        prevIdx = frameIdx;
        frameIdx = next;
        // Сразу 1/3 вместо 0: убираем впустую перерисовываемый кадр со 100% overdraw prev поверх shown,
        // а на 3-м тике (blend=1) рисуем только один drawBitmap(shown) (-33% полноэкранных заливок).
        blend = 1f / 3f;
        invalidateSelf();
    }

    public void fadeStep() {
        if (blend >= 1f) return;
        blend += 1f / 3f;
        if (blend >= 0.99f) blend = 1f;
        invalidateSelf();
    }

    private void stepMotionFrame(float dt, boolean stepGlow, boolean stepFade) {
        if (stepGlow && frames != null) {
            int next = (frameIdx + 1) % FRAMES;
            if (next < readyCount) {
                prevIdx = frameIdx;
                frameIdx = next;
                blend = 1f / 3f;
            }
        } else if (stepFade && blend < 1f) {
            blend += 1f / 3f;
            if (blend >= 0.99f) blend = 1f;
        }
        WeatherLayer layer = layerOf(effect);
        if (layer != null) layer.step(dt);
        if (holidayActive && holidayOverlay != null) holidayOverlay.step(dt);
        invalidateSelf();
    }

    public void setEffect(int e) {
        if (e == effect || e < 0 || e >= layers.length) return;
        WeatherLayer prev = layerOf(effect);
        if (prev != null) prev.release();
        effect = e;
        WeatherLayer layer = layerOf(e);
        if (layer != null) layer.reset();
        invalidateSelf();
    }

    /** Включает или выключает праздничный слой поверх текущей погоды (например, салют 1 января). */
    public void setHolidayOverlayActive(boolean active) {
        if (holidayActive == active) return;
        holidayActive = active;
        if (holidayOverlay != null) {
            if (active) holidayOverlay.reset();
            else holidayOverlay.release();
        }
        invalidateSelf();
    }

    /** Освобождает кэшированные кадры сияния и спрайты всех слоёв при закрытии Activity. */
    public void release() {
        Bitmap[] old = frames;
        frames = null;
        readyCount = 0;
        cacheW = 0;
        cacheH = 0;
        scheduleRecycle(old);
        for (int i = 0; i < layers.length; i++) {
            if (layers[i] != null) layers[i].release();
        }
        if (holidayOverlay != null) holidayOverlay.release();
    }

    /**
     * Освобождение старого массива кадров выполняется в том же FIFO-исполнителе FRAME_EXEC,
     * что и рендер — исключает гонку recycle() с ещё рисующимся в фоне кадром.
     */
    private static void scheduleRecycle(final Bitmap[] old) {
        if (old == null) return;
        FRAME_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < old.length; i++) {
                    if (old[i] != null && !old[i].isRecycled()) {
                        old[i].recycle();
                    }
                    old[i] = null;
                }
            }
        });
    }

    private void buildFrames(final int w, final int h) {
        Bitmap[] previous = frames;
        cacheW = w;
        cacheH = h;
        frameIdx = 0;
        prevIdx = 0;
        readyCount = 0;
        final Bitmap[] target;
        try {
            target = new Bitmap[FRAMES];
            target[0] = makeFrame(w, h, 0f, newFramePaint(), new Path());
            frames = target;
            readyCount = 1;
        } catch (Throwable t) {
            frames = null;
            scheduleRecycle(previous);
            return;
        }
        scheduleRecycle(previous);
        FRAME_EXEC.execute(new Runnable() {
            @Override
            public void run() {
                Paint localPaint = newFramePaint();
                Path localPath = new Path();
                for (int i = 1; i < FRAMES; i++) {
                    if (frames != target) return;
                    try {
                        Bitmap bm = makeFrame(w, h, i / (float) FRAMES, localPaint, localPath);
                        if (frames != target) {
                            if (bm != null && !bm.isRecycled()) bm.recycle();
                            return;
                        }
                        target[i] = bm;
                        readyCount = i + 1;
                    } catch (Throwable e) {
                        return;
                    }
                }
            }
        });
    }

    private Bitmap makeFrame(int w, int h, float phase, Paint p, Path path) {
        // Непрозрачный фон сияния в RGB_565: -50% RAM (2.59 -> 1.30 МБ) и -50% GPU texture bandwidth на Mali-450.
        Bitmap bm = Bitmap.createBitmap(
                Math.max(1, w / SCALE), Math.max(1, h / SCALE), Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bm);
        c.scale(1f / SCALE, 1f / SCALE);
        paintBackground(c, new Rect(0, 0, w, h), phase, p, path);
        return bm;
    }

    private void paintBackground(Canvas canvas, Rect b, float phase, Paint p, Path path) {
        float w = b.width(), h = b.height();

        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, b.top, 0, b.bottom, bgTop, bgBottom, Shader.TileMode.CLAMP));
        canvas.drawRect(b, p);
        p.setShader(null);

        curtain(canvas, b, 0.09f, 0.32f, 1.40f, 0x3BE8A8, 0x52, phase, 0, p, path);
        curtain(canvas, b, 0.32f, 0.48f, 1.45f, 0x2FD8D8, 0x44, phase, 1, p, path);
        curtain(canvas, b, 0.44f, 0.34f, 1.38f, 0xFFB733, 0x4A, phase, 5, p, path);
        curtain(canvas, b, 0.56f, 0.30f, 1.33f, 0x8A6CF0, 0x3E, phase, 2, p, path);
        curtain(canvas, b, 0.79f, 0.36f, 1.43f, 0x3BE8A8, 0x30, phase, 3, p, path);
        curtain(canvas, b, 0.98f, 0.26f, 1.29f, 0x5AD8FF, 0x28, phase, 4, p, path);

        int glowA = (int) (0x22 * (0.60f + 0.40f * (float) Math.sin(phase * 2 * Math.PI)));
        if (glowA < 5) glowA = 5;
        p.setShader(new RadialGradient(w * 0.5f, b.top, w * 0.75f,
                new int[]{(glowA << 24) | 0x5FE8C0, 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(b.left, b.top, b.right, h * 0.5f, p);
        p.setShader(null);

        p.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                DIM_COLORS, DIM_STOPS, Shader.TileMode.CLAMP));
        canvas.drawRect(b, p);
        p.setShader(null);

        p.setShader(new RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.76f,
                VIGNETTE_COLORS, VIGNETTE_STOPS, Shader.TileMode.CLAMP));
        canvas.drawRect(b, p);
        p.setShader(null);
    }

    private void curtain(Canvas canvas, Rect b, float cxF, float hwF, float botF,
                         int color, int alpha, float phase, int idx, Paint p, Path path) {
        float w = b.width(), h = b.height();
        float ph = phase + idx * 0.43f;
        float sway = (float) Math.sin(2 * Math.PI * ph);
        float breathe = (float) Math.sin(2 * Math.PI * (ph * 2 + 0.31f));
        float pulse = (float) Math.sin(2 * Math.PI * (ph * 3 + 0.62f));

        cxF += 0.038f * sway;
        hwF *= (1f + 0.15f * breathe);
        botF += 0.050f * pulse;
        int a = (int) (alpha * (0.78f + 0.22f * (pulse * 0.5f + 0.5f)));
        if (a < 4) a = 4;
        if (a > 255) a = 255;

        float cx = b.left + w * cxF, hw = w * hwF, bot = b.top + h * botF;
        int c = (a << 24) | (color & 0x00FFFFFF);
        path.reset();
        path.moveTo(cx - hw, b.top - dp(4));
        path.cubicTo(cx - hw * 1.18f, h * 0.22f, cx - hw * 0.68f, h * 0.48f, cx - hw * 0.92f, bot);
        path.lineTo(cx + hw * 0.92f, bot);
        path.cubicTo(cx + hw * 0.68f, h * 0.48f, cx + hw * 1.18f, h * 0.22f, cx + hw, b.top - dp(4));
        path.close();

        Shader side = new LinearGradient(cx - hw, 0, cx + hw, 0,
                new int[]{0x00000000, c, c, 0x00000000}, CURTAIN_SIDE_STOPS, Shader.TileMode.CLAMP);
        Shader fadeOut = new LinearGradient(0, b.top, 0, bot,
                CURTAIN_FADE_COLORS, CURTAIN_FADE_STOPS, Shader.TileMode.CLAMP);
        p.setShader(new ComposeShader(side, fadeOut, PorterDuff.Mode.DST_IN));
        canvas.drawPath(path, p);
        p.setShader(null);
    }

    @Override
    public void setAlpha(int alpha) {
        masterAlpha = Math.max(0, Math.min(255, alpha));
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        drawPaint.setColorFilter(cf);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return masterAlpha < 255 ? PixelFormat.TRANSLUCENT : PixelFormat.OPAQUE;
    }
}

package com.minihome.tv.fx;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import com.minihome.tv.core.Style;
import com.minihome.tv.weather.WeatherEffects;

/**
 * Фон главного экрана: северное сияние, солнце и осадки.
 * Кадры сияния рисуются один раз в уменьшенном размере, дальше идёт только их копирование,
 * поэтому движение почти не стоит процессора. Погодный слой — отдельный слой поверх кадра.
 */
public final class WeatherBackground extends Drawable {

    /** Плотность экрана: размеры внутри фона заданы в dp. */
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
        private android.graphics.Bitmap[] frames;
        private int cacheW, cacheH, frameIdx;
        /** Сколько кадров уже готово (пишется из фонового потока, читается на экране). */
        private volatile int readyCount;
        /** Предыдущий кадр и плотность перехода к текущему: старый гаснет, новый проявляется. */
        private int prevIdx;
        private float blend = 1f;

        /** Что рисуем поверх сияния: 0 — ничего, 1 — солнце, 2 — капли дождя, 3 — снежинки. */
        private int effect = WeatherEffects.PLAIN;
        /** Краска погодного слоя — отдельная, чтобы не сбивать прозрачность кадров. */
        private final Paint wxPaint = new Paint(Paint.DITHER_FLAG);   // без сглаживания: с ним
        // GPU разбирает каждую снежинку на треугольники заново — замер показал до +6 % процессора
        private android.graphics.Shader sunWash, sunGlow;
        private int sunW, sunH;
        // Частицы осадков: снежинки кружат и падают медленно, капли дождя летят штрихами.
        private static final int PARTICLES = 100;
        /** Прозрачность частиц — тремя группами, а не каждой своей: смена краски на каждую
         *  снежинку заметно грузила отрисовку (замер: снег стоил +5 % процессора). */
        private final int[] snowAlpha = {252, 214, 168};
        private final int[] rainAlpha = (new int[] {210, 168, 126});
        private final float[] px = new float[PARTICLES], py = new float[PARTICLES];
        private final float[] pv = new float[PARTICLES], psz = new float[PARTICLES];
        private final float[] pdrift = new float[PARTICLES], pfreq = new float[PARTICLES];
        private boolean seeded;
        private int seedW, seedH;
        private float ptime;
        private final java.util.Random rnd = new java.util.Random();

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (frames == null || cacheW != b.width() || cacheH != b.height()) {
                buildFrames(b.width(), b.height());
            }
            android.graphics.Bitmap shown = frames == null ? null : frames[frameIdx];
            if (shown == null) {
                paintBackground(canvas, b, 0f);
            } else {
                android.graphics.Bitmap prev = frames[prevIdx];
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
            // Погодный слой идёт поверх кадра и двигается вместе с ним, extra-перерисовок не требует.
            if (effect == WeatherEffects.SUN) drawSun(canvas, b);
            else if (effect == WeatherEffects.SNOW || effect == WeatherEffects.RAIN) drawParticles(canvas, b);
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
            readyCount = 0;
            try {
                frames = new android.graphics.Bitmap[FRAMES];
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

        private android.graphics.Bitmap makeFrame(int w, int h, float phase) {
            android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(
                    Math.max(1, w / SCALE), Math.max(1, h / SCALE), android.graphics.Bitmap.Config.ARGB_8888);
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
            paint.setShader(new android.graphics.ComposeShader(side, fadeOut, android.graphics.PorterDuff.Mode.DST_IN));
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
            return android.graphics.PixelFormat.OPAQUE;
        }

        /** Смена погодного эффекта: частицы рассыпаем заново, экран перерисовываем сразу. */
        public void setEffect(int e) {
            if (e == effect) return;
            effect = e;
            seeded = false;
            ptime = 0f;
            sunWash = null;
            seedParticles();
            invalidateSelf();
        }

        /** Солнце: на аврору добавляем жёлтого — тёплое свечение у верха и жёлтая пелена по экрану. */
        private void drawSun(Canvas canvas, Rect b) {
            if (sunWash == null || sunW != b.width() || sunH != b.height()) {
                sunW = b.width();
                sunH = b.height();
                sunWash = new LinearGradient(0, b.top, 0, b.bottom,
                        new int[]{0x44FFC24D, 0x26FFB733, 0x0EFF9E2E, 0x00000000},
                        new float[]{0f, 0.34f, 0.72f, 1f}, Shader.TileMode.CLAMP);
                sunGlow = new RadialGradient(b.width() * 0.5f, b.top + b.height() * 0.10f,
                        b.height() * 0.55f,
                        new int[]{0x4CFFE08A, 0x18FFC24D, 0x00000000}, new float[]{0f, 0.45f, 1f},
                        Shader.TileMode.CLAMP);
            }
            wxPaint.setStyle(Paint.Style.FILL);
            wxPaint.setShader(sunWash);
            canvas.drawRect(b, wxPaint);
            wxPaint.setShader(sunGlow);
            canvas.drawRect(b, wxPaint);
            wxPaint.setShader(null);
        }

        /**
         * Осадки рисуем готовыми картинками: снежинка — шестилучевая звёздочка,
         * капля — яркая головка с затухающим хвостом. Раньше в кадре были квадраты
         * и штрихи, и они читались как мусор на экране. Сглаживание считается один раз
         * при сборке картинки, в кадре остаётся только копирование — оно дешевле,
         * чем рисовать сглаженные фигуры сто раз за кадр.
         */
        private android.graphics.Bitmap flakeBig, flakeSmall, flakeBig2, flakeSmall2, dropLong, dropShort;
        private final Rect partDst = new Rect();

        /** Снежинка: мягкое ядро и шесть лучей. variant 0 — простая, 1 — с отростками. */
        private android.graphics.Bitmap makeFlake(int size, int variant) {
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float cx = size / 2f, cy = size / 2f;
            float r = size / 2f - 1f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x33DCEBFF);
            p.setMaskFilter(new android.graphics.BlurMaskFilter(size * 0.18f, android.graphics.BlurMaskFilter.Blur.NORMAL));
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

        /** Капля: узкий прозрачный хвост, к головке шире и ярче; головка — овал. */
        private android.graphics.Bitmap makeDrop(int w, int h) {
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                    w, h, android.graphics.Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            float head = h - Math.max(2f, w * 0.34f);   // где начинается головка
            int seg = 4;
            for (int i = 0; i < seg; i++) {
                float t0 = i / (float) seg, t1 = (i + 1) / (float) seg;
                p.setStrokeWidth(Math.max(1f, w * (0.10f + 0.26f * t1)));
                p.setColor(0x00E6F4FF);
                p.setAlpha((int) (0x9E * t1));                        // хвост растворяется кверху
                c.drawLine(w * 0.62f - w * 0.24f * t0, 1f + head * t0,
                        w * 0.62f - w * 0.24f * t1, 1f + head * t1, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xF2F8FCFF);
            float hw = Math.max(1.6f, w * 0.44f);
            float hh = Math.max(2f, w * 0.58f);
            c.drawOval(new RectF(w * 0.5f - hw, head - hh * 0.6f, w * 0.5f + hw, head + hh * 0.6f), p);
            return bmp;
        }

        /** Картинки осадков собираем один раз — при первом кадре нужного эффекта. */
        private void buildPrecipitation() {
            try {
                if (flakeBig == null) {
                    flakeBig = makeFlake(18, 1);
                    flakeSmall = makeFlake(12, 0);
                    flakeBig2 = makeFlake(18, 0);
                    flakeSmall2 = makeFlake(12, 1);
                }
                if (dropLong == null) {
                    dropLong = makeDrop(8, 30);
                    dropShort = makeDrop(6, 18);
                }
            } catch (Throwable ignored) {
                flakeBig = null;
            }
        }

        /** Раскладываем частицы по экрану. Размер берём из границ: до разметки он пуст. */
        private void seedParticles() {
            Rect b = getBounds();
            int w = b.width(), h = b.height();
            if (w <= 1 || h <= 1) return;                  // разметка ещё не прошла — разложим при первой отрисовке
            seedW = w;
            seedH = h;
            seeded = true;
            boolean snow = effect == WeatherEffects.SNOW;
            buildPrecipitation();
            for (int i = 0; i < PARTICLES; i++) {
                px[i] = rnd.nextFloat() * w;
                py[i] = -rnd.nextFloat() * h * 1.25f;      // часть уже в пути, часть входит сверху
                if (snow) {
                    psz[i] = 15f + rnd.nextFloat() * 12f;                // снежинка: от 15 до 27 точек
                    pv[i] = 34f + rnd.nextFloat() * 46f;                 // падает медленно
                    pdrift[i] = 10f + rnd.nextFloat() * 18f;             // и кружит
                    pfreq[i] = 0.5f + rnd.nextFloat() * 0.9f;
                } else {
                    psz[i] = 30f + rnd.nextFloat() * 22f;                // длина капли с хвостом
                    pv[i] = 300f + rnd.nextFloat() * 230f;               // летит быстро
                    pdrift[i] = 0f;
                    pfreq[i] = 0f;
                }
            }
        }

        /** Шаг осадков. Зовётся из кадрового таймера: своей перерисовки не заводит. */
        public void stepParticles(float dt) {
            if (effect != WeatherEffects.SNOW && effect != WeatherEffects.RAIN) return;
            if (!seeded || seedW != getBounds().width() || seedH != getBounds().height()) seedParticles();
            if (!seeded) return;
            ptime += dt;
            float w = seedW, h = seedH;
            for (int i = 0; i < PARTICLES; i++) {
                py[i] += pv[i] * dt;
                if (effect == WeatherEffects.SNOW) px[i] += (float) Math.sin(ptime * pfreq[i] + i * 0.7f) * pdrift[i] * dt;
                else px[i] -= pv[i] * 0.20f * dt;                       // дождь идёт под наклоном
                if (py[i] - psz[i] > h) {                               // ушла за низ — входит сверху заново
                    py[i] = -psz[i] - rnd.nextFloat() * h * 0.3f;
                    px[i] = rnd.nextFloat() * w;
                }
                if (px[i] < -80f) px[i] = w + 60f;
                else if (px[i] > w + 80f) px[i] = -60f;
            }
            invalidateSelf();
        }

        /** Рисуем осадки готовыми картинками: три группы прозрачности, три смены состояния краски. */
        private void drawParticles(Canvas canvas, Rect b) {
            if (!seeded || seedW != b.width() || seedH != b.height()) return;
            if (flakeBig == null || dropLong == null) return;
            boolean snow = effect == WeatherEffects.SNOW;
            wxPaint.setStyle(Paint.Style.FILL);
            wxPaint.setColor(0xFFFFFFFF);
            wxPaint.setFilterBitmap(true);                 // картинки мельче/крупнее своего размера — сглаживаем при копировании
            for (int g = 0; g < 3; g++) {
                wxPaint.setAlpha(snow ? snowAlpha[g] : rainAlpha[g]);
                for (int i = g; i < PARTICLES; i += 3) {
                    android.graphics.Bitmap bm;
                    int dw, dh;
                    if (snow) {
                        if (psz[i] > 13.5f) bm = (i % 2 == 0) ? flakeBig : flakeBig2;
                        else bm = (i % 2 == 0) ? flakeSmall : flakeSmall2;
                        dw = dh = (int) psz[i];
                    } else {
                        bm = psz[i] > 40f ? dropLong : dropShort;
                        dw = Math.max(4, (int) (psz[i] * 0.36f));
                        dh = (int) psz[i];
                    }
                    int x = (int) px[i], y = (int) py[i];
                    partDst.set(x, y, x + dw, y + dh);
                    canvas.drawBitmap(bm, null, partDst, wxPaint);
                }
            }
            wxPaint.setFilterBitmap(false);
            wxPaint.setAlpha(255);
        }
    }

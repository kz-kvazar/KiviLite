package com.minihome.tv.fx;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

/**
 * Солнечный слой: тёплое свечение у верха и жёлтая пелена по экрану.
 * Слой статичен (не запускает 30 FPS цикл) и кэшируется в один лёгкий Bitmap 1/8
 * вместо двух полноэкранных градиент-шейдеров на каждом кадре (оптимизация под Mali-450).
 */
public final class SunLayer implements WeatherLayer {

    private static final int SCALE = 8;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private Bitmap cache;
    private int w, h;

    @Override
    public boolean isAnimated() {
        return false;
    }

    @Override
    public void reset() {
        // Солнце не движется — сбрасывать нечего.
    }

    @Override
    public void step(float dt) {
        // Статичный слой без движения.
    }

    @Override
    public void draw(Canvas canvas, Rect b) {
        int bw = b.width(), bh = b.height();
        if (bw <= 1 || bh <= 1) return;
        if (cache == null || w != bw || h != bh) {
            rebuild(bw, bh);
        }
        if (cache != null) {
            canvas.drawBitmap(cache, null, b, paint);
        }
    }

    @Override
    public void release() {
        if (cache != null && !cache.isRecycled()) {
            cache.recycle();
        }
        cache = null;
        w = 0;
        h = 0;
    }

    private void rebuild(int bw, int bh) {
        release();
        w = bw;
        h = bh;
        int cw = Math.max(1, bw / SCALE);
        int ch = Math.max(1, bh / SCALE);
        try {
            Bitmap bm = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            c.scale(1f / SCALE, 1f / SCALE);
            Paint p = new Paint(Paint.DITHER_FLAG);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, bh,
                    new int[]{0x44FFC24D, 0x26FFB733, 0x0EFF9E2E, 0x00000000},
                    new float[]{0f, 0.34f, 0.72f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, bw, bh, p);
            p.setShader(new RadialGradient(bw * 0.5f, bh * 0.10f, bh * 0.55f,
                    new int[]{0x4CFFE08A, 0x18FFC24D, 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, bw, bh, p);
            p.setShader(null);
            cache = bm;
        } catch (Throwable ignored) {
            cache = null;
        }
    }
}

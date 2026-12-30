package com.minihome.tv.fx;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;

/**
 * Солнечный слой: тёплое свечение у верха и жёлтая пелена по экрану.
 * Шейдеры собираются один раз на размер экрана и переиспользуются.
 */
public final class SunLayer implements WeatherLayer {

    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private Shader wash, glow;
    private int w, h;

    @Override
    public void reset() {
        // Солнце не движется — сбрасывать нечего.
    }

    @Override
    public void step(float dt) {
        // Единственный слой без движения.
    }

    @Override
    public void draw(Canvas canvas, Rect b) {
        if (wash == null || w != b.width() || h != b.height()) {
            w = b.width();
            h = b.height();
            wash = new LinearGradient(0, b.top, 0, b.bottom,
                    new int[]{0x44FFC24D, 0x26FFB733, 0x0EFF9E2E, 0x00000000},
                    new float[]{0f, 0.34f, 0.72f, 1f}, Shader.TileMode.CLAMP);
            glow = new RadialGradient(b.width() * 0.5f, b.top + b.height() * 0.10f,
                    b.height() * 0.55f,
                    new int[]{0x4CFFE08A, 0x18FFC24D, 0x00000000}, new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(wash);
        canvas.drawRect(b, paint);
        paint.setShader(glow);
        canvas.drawRect(b, paint);
        paint.setShader(null);
    }
}

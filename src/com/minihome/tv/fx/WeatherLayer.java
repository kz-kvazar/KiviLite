package com.minihome.tv.fx;

import android.graphics.Canvas;
import android.graphics.Rect;

/**
 * Один погодный слой поверх фона: солнце, дождь, снег.
 * Фон (WeatherBackground) знает только этот контракт — новый эффект
 * добавляется новым классом, без правки фона (принципы O и D).
 */
public interface WeatherLayer {

    /** Есть ли у слоя собственная анимация (30 FPS) или он статичен поверх сияния. */
    boolean isAnimated();

    /** Сброс состояния: частицы рассыпаются заново при следующем шаге. */
    void reset();

    /** Шаг движения по таймеру (dt в секундах). */
    void step(float dt);

    /** Отрисовка слоя поверх кадра. */
    void draw(Canvas canvas, Rect bounds);

    /** Освобождение Bitmap-спрайтов при уничтожении экрана. */
    void release();
}

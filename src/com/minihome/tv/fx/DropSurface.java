package com.minihome.tv.fx;

import android.graphics.Canvas;

/**
 * Поверхность, на которую попадают летящие капли (например, стекло экрана).
 * Осадки не знают, как рисуются следы и потёки — только передают точку
 * и масштаб ударившейся капли (принципы S, O, D).
 */
public interface DropSurface {

    void reset();

    /** Летевшая капля попала в стекло в точке (x, y) с заданным масштабом. */
    void onDropHit(float x, float y, float scale);

    void step(float dt, int height);

    void draw(Canvas canvas);

    void release();
}

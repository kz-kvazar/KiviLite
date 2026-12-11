package com.minihome.tv.ui;

import android.content.Context;
import android.view.View;

/**
 * Общая основа нарисованных кодом значков: плотность экрана и перевод dp в пиксели.
 * Раньше каждый значок держал свою копию этих двух строк.
 */
abstract class IconView extends View {

    private final float density;

    IconView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
    }

    final int dp(float v) {
        return Math.round(v * density);
    }
}

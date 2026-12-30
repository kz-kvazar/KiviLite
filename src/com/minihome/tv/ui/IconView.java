package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Общая основа нарисованных кодом значков: плотность экрана, перевод dp
 * в пиксели и переиспользуемые Paint/Path/RectF без мусора под GC.
 */
abstract class IconView extends View {

    private final float density;
    private final RectF box = new RectF();
    protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Path path = new Path();

    IconView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
    }

    final int dp(float v) {
        return Math.round(v * density);
    }

    final RectF rect(float l, float t, float r, float b) {
        box.set(l, t, r, b);
        return box;
    }
}

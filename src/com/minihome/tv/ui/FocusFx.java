package com.minihome.tv.ui;

import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.minihome.tv.core.Style;

/**
 * Подсветка элемента под курсором: скруглённая тень и небольшое увеличение из центра.
 * Без анимаций — по требованию владельца: увеличение и тень ставятся сразу.
 */
public final class FocusFx {

    public static ViewOutlineProvider roundOutline(final Style style) {
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), style.dp(14));
            }
        };
    }

    public static View.OnFocusChangeListener listener(final Style style, final float scale) {
        return new View.OnFocusChangeListener() {
            public void onFocusChange(View view, boolean has) {
                if (Build.VERSION.SDK_INT >= 21) view.setElevation(has ? style.dp(6) : 0f);
                if (view.getWidth() > 0) {
                    view.setPivotX(view.getWidth() / 2f);
                    view.setPivotY(view.getHeight() / 2f);
                }
                float k = has ? scale : 1f;
                view.setScaleX(k);
                view.setScaleY(k);
            }
        };
    }

    public static void apply(Style style, View v, float scale) {
        if (Build.VERSION.SDK_INT >= 21) {
            v.setOutlineProvider(roundOutline(style));
            v.setClipToOutline(false);
        }
        v.setOnFocusChangeListener(listener(style, scale));
    }

    private FocusFx() {
    }
}

package com.minihome.tv.ui;

import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.minihome.tv.core.Style;

/**
 * Подсветка элемента под курсором по MD3 for TV: скруглённый контур,
 * аппаратная тень elevation (2 dp -> 10 dp) и точное увеличение из центра.
 * Без анимаций — по требованию владельца: увеличение и тень ставятся сразу.
 */
public final class FocusFx {

    public static ViewOutlineProvider roundOutline(final Style style) {
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), style.dp(Style.CARD_RADIUS_DP));
            }
        };
    }

    public static ViewOutlineProvider pillOutline() {
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                int w = view.getWidth(), h = view.getHeight();
                outline.setRoundRect(0, 0, w, h, h / 2f);
            }
        };
    }

    public static View.OnFocusChangeListener listener(final Style style, final float scale) {
        return new View.OnFocusChangeListener() {
            public void onFocusChange(View view, boolean has) {
                if (Build.VERSION.SDK_INT >= 21) {
                    view.setElevation(has ? style.dp(8) : 0f);
                }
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

    public static void applyPill(Style style, View v, float scale) {
        if (Build.VERSION.SDK_INT >= 21) {
            v.setOutlineProvider(pillOutline());
            v.setClipToOutline(false);
        }
        v.setOnFocusChangeListener(listener(style, scale));
    }

    private FocusFx() {
    }
}

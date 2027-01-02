package com.minihome.tv.ui;

import android.graphics.Outline;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

import com.minihome.tv.core.Style;

/**
 * Подсветка элемента под курсором по MD3 for TV: скруглённый контур,
 * аппаратная тень elevation (0 dp в покое -> 8 dp в фокусе) и точное увеличение из центра.
 * Без анимаций — по требованию владельца: увеличение и тень ставятся сразу.
 */
public final class FocusFx {

    private static final ViewOutlineProvider PILL_OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth(), h = view.getHeight();
            outline.setRoundRect(0, 0, w, h, h / 2f);
        }
    };

    public static ViewOutlineProvider roundOutline(final Style style) {
        final float r = style.dp(Style.CARD_RADIUS_DP);
        return new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        };
    }

    public static ViewOutlineProvider pillOutline() {
        return PILL_OUTLINE;
    }

    public static View.OnFocusChangeListener listener(final Style style, final float scale) {
        final float elev = style.dp(8);
        return new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean has) {
                if (Build.VERSION.SDK_INT >= 21) {
                    view.setElevation(has ? elev : 0f);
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

    public static void apply(ViewOutlineProvider outline, View.OnFocusChangeListener focus, View v) {
        if (Build.VERSION.SDK_INT >= 21 && outline != null) {
            v.setOutlineProvider(outline);
            v.setClipToOutline(false);
        }
        v.setOnFocusChangeListener(focus);
    }

    public static void apply(Style style, View v, float scale) {
        apply(Build.VERSION.SDK_INT >= 21 ? roundOutline(style) : null, listener(style, scale), v);
    }

    public static void applyPill(Style style, View v, float scale) {
        apply(Build.VERSION.SDK_INT >= 21 ? PILL_OUTLINE : null, listener(style, scale), v);
    }

    private FocusFx() {
    }
}

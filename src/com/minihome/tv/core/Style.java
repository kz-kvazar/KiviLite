package com.minihome.tv.core;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * Внешний вид лаунчера: цвета, размеры в dp и фоновые Drawable.
 * Здесь нет ни данных, ни событий — только оформление, поэтому класс меняется
 * только когда меняется внешний вид (единственная ответственность).
 */
public final class Style {

    public static final int BG_TOP = 0xFF0C1424;      // тёмно-синяя вода
    public static final int BG_BOTTOM = 0xFF101838;   // глубокий синий у низа, без черноты
    public static final int CARD = 0xFF1E2733;
    public static final int CARD_BORDER = 0x33FFFFFF;
    public static final int CARD_FOCUS = 0xFF4FD08A;   // как зелёный провод у значка сети
    public static final int TEXT_MAIN = 0xFFF1F5FA;
    public static final int TEXT_DIM = 0xFF97A7B8;
    public static final int HEADER_TEXT = 0xFFDCE9F7;
    public static final int SHADOW = 0xE6000000;
    public static final int ACCENT_EDIT = 0xFFE06C75;
    public static final int ACCENT_OK = 0xFF7ED07A;
    public static final int SEPARATOR = 0x662F76C4;

    /** Насколько плитка крупнее в выделении: 1.12 — на 12 процентов, без анимации. */
    public static final float FOCUS_SCALE = 1.12f;
    /** Увеличение карточки приложения в выделении: карточки стоят плотно, растём меньше. */
    public static final float GRID_FOCUS_SCALE = 1.10f;

    private final float density;
    /** Фон карточек строим один раз, но каждому элементу отдаём свой экземпляр:
     *  один общий Drawable запоминает состояние наведения и «залипает» на чужих карточках. */
    private Drawable.ConstantState cardAppState, cardEditState, cardEditHiddenState;

    public Style(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    public int dp(float v) {
        return Math.round(v * density);
    }

    public Drawable rounded(int fill, int strokeColor, int strokeWidthDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(14));
        g.setColor(fill);
        if (strokeWidthDp > 0) g.setStroke(dp(strokeWidthDp), strokeColor);
        return g;
    }

    public Drawable tileCard(int accent) {
        StateListDrawable s = new StateListDrawable();
        // Выделение везде одно и то же — стекло, как у приложений.
        s.addState(new int[]{android.R.attr.state_focused}, glassCard());
        s.addState(new int[]{android.R.attr.state_pressed}, glassCard());
        s.addState(new int[]{android.R.attr.state_selected}, glassCard());
        s.addState(new int[]{}, rounded(CARD, accent, 3));
        return s;
    }

    public Drawable appCard() {
        if (cardAppState == null) {
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, glassCard());
            s.addState(new int[]{android.R.attr.state_pressed}, glassCard());
            s.addState(new int[]{android.R.attr.state_selected}, glassCard());
            s.addState(new int[]{}, rounded(CARD, CARD_BORDER, 2));
            cardAppState = s.getConstantState();
        }
        return cardAppState.newDrawable();
    }

    /** Плитка в режиме управления: красная рамка — можно удалить или скрыть, зелёная — скрытое. */
    public Drawable editCard(boolean hidden) {
        if (hidden) {
            if (cardEditHiddenState == null) cardEditHiddenState = buildEditCard(true).getConstantState();
            return cardEditHiddenState.newDrawable();
        }
        if (cardEditState == null) cardEditState = buildEditCard(false).getConstantState();
        return cardEditState.newDrawable();
    }

    private Drawable buildEditCard(boolean hidden) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(CARD_FOCUS, 0xFFFFFFFF, 4));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(CARD_FOCUS, 0xFFFFFFFF, 4));
        s.addState(new int[]{android.R.attr.state_selected}, rounded(CARD_FOCUS, 0xFFFFFFFF, 4));
        s.addState(new int[]{}, rounded(CARD, hidden ? ACCENT_OK : ACCENT_EDIT, 3));
        return s;
    }

    /**
     * Выделение «жидкое стекло»: не белая плёнка на всю плитку, а дымчатое стекло —
     * сквозь него видно фон, объём дают светлый блик сверху, яркое пятно у верхней кромки,
     * свечение по нижней кромке и тонкая светлая окантовка. Тело тёмное — содержимое
     * плитки остаётся контрастным. Всё на штатных GradientDrawable.
     */
    public Drawable glassCard() {
        final float r = dp(14);

        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xCC1B2942, 0xD2132036});
        body.setShape(GradientDrawable.RECTANGLE);
        body.setCornerRadius(r);

        // мягкое тёмное пятно под содержимым: значок и надпись читаются на любом фоне
        GradientDrawable scrim = new GradientDrawable();
        scrim.setShape(GradientDrawable.RECTANGLE);
        scrim.setCornerRadius(r);
        scrim.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        scrim.setGradientCenter(0.5f, 0.68f);
        scrim.setGradientRadius(dp(110));
        scrim.setColors(new int[]{0x1F05101C, 0x0005101C});

        // блик в левом верхнем углу: свет ловится на кромке
        GradientDrawable glintTL = new GradientDrawable();
        glintTL.setShape(GradientDrawable.RECTANGLE);
        glintTL.setCornerRadius(r);
        glintTL.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glintTL.setGradientCenter(0.05f, 0.06f);
        glintTL.setGradientRadius(dp(30));
        glintTL.setColors(new int[]{0x85FFFFFF, 0x00FFFFFF});

        // отблеск в правом нижнем углу: нижняя дуга кромки
        GradientDrawable glintBR = new GradientDrawable();
        glintBR.setShape(GradientDrawable.RECTANGLE);
        glintBR.setCornerRadius(r);
        glintBR.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glintBR.setGradientCenter(0.95f, 0.94f);
        glintBR.setGradientRadius(dp(30));
        glintBR.setColors(new int[]{0x4AFFFFFF, 0x00FFFFFF});

        // внутренняя тень снизу — толщина стекла
        GradientDrawable inner = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0x14000000, 0x00000000});
        inner.setShape(GradientDrawable.RECTANGLE);
        inner.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});

        // кромка: тонкая светлая линия по периметру — главный признак стекла
        GradientDrawable rim = new GradientDrawable();
        rim.setShape(GradientDrawable.RECTANGLE);
        rim.setCornerRadius(r);
        rim.setColor(0x00000000);
        rim.setStroke(Math.max(1, dp(1.5f)), 0xA6FFFFFF);

        return new LayerDrawable(new Drawable[]{body, scrim, glintTL, glintBR, inner, rim});
    }
}

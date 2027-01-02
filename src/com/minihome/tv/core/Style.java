package com.minihome.tv.core;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * Оформление лаунчера по рекомендациям Google Material Design 3 для Android TV (Dark Theme):
 * тональные поверхности (Surface Container), крупные скругления 20 dp, капсулы-чипы,
 * чёткое кольцо фокуса (Focus Ring) и иерархия типографики 10-foot UI.
 * Фон экрана (BG_TOP / BG_BOTTOM) не изменяется.
 */
public final class Style {

    public static final int BG_TOP = 0xFF0C1424;
    public static final int BG_BOTTOM = 0xFF101838;

    // MD3 Dark Surface & Outline Tokens (Blue-Slate Neutral)
    public static final int CARD = 0xCC161E2C;               // surfaceContainer (80%)
    public static final int SURFACE_PILL = 0xB4131B29;       // surfaceContainerLow для капсул шапки
    public static final int SURFACE_FOCUS_TOP = 0xEE2E4263;  // surfaceContainerHighest (верх)
    public static final int SURFACE_FOCUS_BOT = 0xF223344F;  // surfaceContainerHighest (низ)
    public static final int CARD_BORDER = 0x24D8E6FA;        // outlineVariant (1 dp)
    public static final int FOCUS_RING = 0xF2EAF2FF;         // MD3 TV Focus Ring (2.5 dp)
    public static final int CARD_FOCUS = 0xFF5AD6C0;         // MD3 Teal-80 (режим правки)

    // MD3 Typography & Semantic Tokens
    public static final int TEXT_MAIN = 0xFFF2F6FC;          // onSurface (High Emphasis)
    public static final int TEXT_DIM = 0xFFAAB8CC;           // onSurfaceVariant (Medium Emphasis)
    public static final int HEADER_TEXT = 0xFFBAC8DC;        // дата и вторичные подписи шапки
    public static final int SHADOW = 0xA8000000;             // мягкая MD3-тень на живом фоне
    public static final int ACCENT_EDIT = 0xFFF28B82;        // MD3 Error-80
    public static final int ACCENT_OK = 0xFF81C995;          // MD3 Green-80
    public static final int SEPARATOR = 0x28D8E6FA;

    // MD3 Shape & Motion Scales (анимации отключены по требованию владельца)
    public static final float CARD_RADIUS_DP = 20f;
    public static final float PILL_RADIUS_DP = 24f;
    public static final float FOCUS_SCALE = 1.12f;
    public static final float GRID_FOCUS_SCALE = 1.10f;
    public static final float CHIP_FOCUS_SCALE = 1.05f;

    private final float density;
    private final Typeface fontMedium;
    private final Typeface fontRegular;
    private Drawable.ConstantState focusState;
    private Drawable.ConstantState cardAppState, cardEditState, cardEditHiddenState;
    private Drawable.ConstantState pillState;
    private Drawable.ConstantState panelRowState;

    public Style(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        fontMedium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        fontRegular = Typeface.create("sans-serif", Typeface.NORMAL);
    }

    public float density() {
        return density;
    }

    public int dp(float v) {
        return Math.round(v * density);
    }

    public Typeface fontMedium() {
        return fontMedium;
    }

    public Typeface fontRegular() {
        return fontRegular;
    }

    public Drawable rounded(int fill, int strokeColor, int strokeWidthDp) {
        return rounded(fill, strokeColor, strokeWidthDp, CARD_RADIUS_DP);
    }

    public Drawable rounded(int fill, int strokeColor, float strokeWidthDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setCornerRadius(dp(radiusDp));
        g.setColor(fill);
        if (strokeWidthDp > 0f) g.setStroke(Math.max(1, dp(strokeWidthDp)), strokeColor);
        return g;
    }

    /** Тональная капсула шапки (курсы, погода, сеть). */
    public Drawable pillSurface() {
        if (pillState == null) {
            pillState = rounded(SURFACE_PILL, CARD_BORDER, 1f, PILL_RADIUS_DP).getConstantState();
        }
        return pillState.newDrawable();
    }

    /**
     * Плитка верхнего ряда: MD3 Tonal Surface без шумных цветных рамок —
     * деликатный 10% тинт акцента сверху + тонкая кромка outlineVariant, в фокусе — MD3 Focus Ring.
     */
    public Drawable tileCard(int accent) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, glassCard());
        s.addState(new int[]{android.R.attr.state_pressed}, glassCard());
        s.addState(new int[]{android.R.attr.state_selected}, glassCard());
        s.addState(new int[]{}, buildTonalTileRest(accent));
        return s;
    }

    private Drawable buildTonalTileRest(int accent) {
        final float r = dp(CARD_RADIUS_DP);

        GradientDrawable base = new GradientDrawable();
        base.setShape(GradientDrawable.RECTANGLE);
        base.setCornerRadius(r);
        base.setColor(CARD);

        int tintTop = (accent & 0x00FFFFFF) | 0x1E000000;
        int tintBot = (accent & 0x00FFFFFF) | 0x05000000;
        GradientDrawable tint = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{tintTop, tintBot});
        tint.setShape(GradientDrawable.RECTANGLE);
        tint.setCornerRadius(r);
        tint.setStroke(Math.max(1, dp(1f)), CARD_BORDER);

        return new LayerDrawable(new Drawable[]{base, tint});
    }

    /** MD3 Assist/Filter Chip (капсула «Приховані: N»). */
    public Drawable chipCard(int accent) {
        int restFill = 0xCC18262A;
        int restStroke = (accent & 0x00FFFFFF) | 0x66000000;
        Drawable.ConstantState focusCs = buildFocusSurface(PILL_RADIUS_DP, 2.2f).getConstantState();
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focusCs.newDrawable());
        s.addState(new int[]{android.R.attr.state_pressed}, focusCs.newDrawable());
        s.addState(new int[]{android.R.attr.state_selected}, focusCs.newDrawable());
        s.addState(new int[]{}, rounded(restFill, restStroke, 1f, PILL_RADIUS_DP));
        return s;
    }

    /** Строка панели изображения MD3 for TV: StateListDrawable без пересоздания фонов при навигации. */
    public Drawable panelRowCard() {
        if (panelRowState == null) {
            Drawable.ConstantState focusCs = buildFocusSurface(14f, 2.5f).getConstantState();
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, focusCs.newDrawable());
            s.addState(new int[]{android.R.attr.state_pressed}, focusCs.newDrawable());
            s.addState(new int[]{android.R.attr.state_selected}, focusCs.newDrawable());
            s.addState(new int[]{}, rounded(0x661C273A, 0x1FD8E6FA, 1f, 14f));
            panelRowState = s.getConstantState();
        }
        return panelRowState.newDrawable();
    }

    /** Карточка приложения в сетке: чистая MD3 Surface Container. */
    public Drawable appCard() {
        if (cardAppState == null) {
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, glassCard());
            s.addState(new int[]{android.R.attr.state_pressed}, glassCard());
            s.addState(new int[]{android.R.attr.state_selected}, glassCard());
            s.addState(new int[]{}, rounded(CARD, CARD_BORDER, 1f, CARD_RADIUS_DP));
            cardAppState = s.getConstantState();
        }
        return cardAppState.newDrawable();
    }

    /** Карточка в режиме управления: MD3 Error/Green тинт вместо грубой рамки. */
    public Drawable editCard(boolean hidden) {
        if (hidden) {
            if (cardEditHiddenState == null) cardEditHiddenState = buildEditCard(true).getConstantState();
            return cardEditHiddenState.newDrawable();
        }
        if (cardEditState == null) cardEditState = buildEditCard(false).getConstantState();
        return cardEditState.newDrawable();
    }

    private Drawable buildEditCard(boolean hidden) {
        int accent = hidden ? ACCENT_OK : ACCENT_EDIT;
        int restStroke = (accent & 0x00FFFFFF) | 0xCC000000;
        Drawable.ConstantState focusCs = rounded(0xEE1F3A36, FOCUS_RING, 3f, CARD_RADIUS_DP).getConstantState();
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, focusCs.newDrawable());
        s.addState(new int[]{android.R.attr.state_pressed}, focusCs.newDrawable());
        s.addState(new int[]{android.R.attr.state_selected}, focusCs.newDrawable());
        s.addState(new int[]{}, rounded(CARD, restStroke, 2f, CARD_RADIUS_DP));
        return s;
    }

    /**
     * Единая подсветка фокуса MD3 for TV: приподнятая тональная поверхность,
     * мягкий верхний световой градиент elevation и чёткое кольцо фокуса 2.5 dp.
     */
    public Drawable glassCard() {
        if (focusState == null) focusState = buildFocusSurface(CARD_RADIUS_DP, 2.5f).getConstantState();
        return focusState.newDrawable();
    }

    private Drawable buildFocusSurface(float radiusDp, float ringDp) {
        final float r = dp(radiusDp);

        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{SURFACE_FOCUS_TOP, SURFACE_FOCUS_BOT});
        body.setShape(GradientDrawable.RECTANGLE);
        body.setCornerRadius(r);

        // Мягкий MD3 tonal elevation highlight сверху + чёткое кольцо фокуса MD3 TV на одном слое.
        GradientDrawable topSheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x1FFFFFFF, 0x00FFFFFF});
        topSheen.setShape(GradientDrawable.RECTANGLE);
        topSheen.setCornerRadius(r);
        topSheen.setStroke(Math.max(2, dp(ringDp)), FOCUS_RING);

        return new LayerDrawable(new Drawable[]{body, topSheen});
    }
}

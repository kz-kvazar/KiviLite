package com.minihome.tv.picture;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;

/**
 * Визуальный слой панели изображения в стиле Google Material Design 3 for TV (MVC View).
 * Использует общие токены и шрифты {@link Style}, единый MD3 Focus Ring, скругления 20 dp
 * и описания доступности (contentDescription).
 */
public final class PicturePanelView {

    public interface Host {
        void onStep(int index, int delta);
        void onOpenVendorPicture();
        void onOpenVendorDisplay();
        void onDismiss();
    }

    private static final int TRACK_COLOR = 0x33D8E6FA;
    private static final int FILL_IDLE = 0xFF7AB8FF;
    private static final int FILL_FOCUS = 0xFFAAD2FF;

    private final FrameLayout root;
    private final View[] allRows = new View[PictureRepository.COUNT + 2];
    private final TextView[] valViews = new TextView[PictureRepository.COUNT];
    private final Bar[] bars = new Bar[PictureRepository.COUNT];
    private final Style style;
    private final Host host;
    private final String[] labels;
    private int focusIdx;

    public PicturePanelView(Context c, Style style, int[] initialVals, final Host host) {
        this.style = style;
        this.host = host;
        this.labels = Texts.picLabels();

        root = new FrameLayout(c);
        root.setBackgroundColor(0x00000000);
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.onDismiss();
            }
        });

        LinearLayout panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(panelSurface());
        panel.setPadding(style.dp(24), style.dp(22), style.dp(24), style.dp(20));
        panel.setClickable(true);
        if (Build.VERSION.SDK_INT >= 21) panel.setElevation(style.dp(12));

        TextView title = new TextView(c);
        title.setText(Texts.of(Texts.PIC_TITLE));
        title.setTextColor(Style.TEXT_MAIN);
        title.setTextSize(22f);
        title.setTypeface(style.fontMedium());
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(style.dp(4), 0, style.dp(4), style.dp(12));
        panel.addView(title, tp);

        for (int i = 0; i < PictureRepository.COUNT; i++) {
            LinearLayout row = buildSliderRow(c, i, initialVals[i]);
            allRows[i] = row;
            panel.addView(row);
        }

        View openRow = buildActionRow(c, PictureRepository.COUNT, Texts.of(Texts.PIC_OPEN_ROW),
                new View.OnClickListener() {
                    public void onClick(View v) {
                        host.onOpenVendorPicture();
                    }
                });
        allRows[PictureRepository.COUNT] = openRow;
        panel.addView(openRow);

        View dispRow = buildActionRow(c, PictureRepository.COUNT + 1, Texts.of(Texts.PIC_DISP_ROW),
                new View.OnClickListener() {
                    public void onClick(View v) {
                        host.onOpenVendorDisplay();
                    }
                });
        allRows[PictureRepository.COUNT + 1] = dispRow;
        panel.addView(dispRow);

        TextView hint = new TextView(c);
        hint.setText(Texts.of(Texts.PIC_HINT));
        hint.setTextColor(Style.TEXT_DIM);
        hint.setTextSize(14f);
        hint.setTypeface(style.fontRegular());
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.setMargins(0, style.dp(12), 0, 0);
        panel.addView(hint, hp);

        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                style.dp(476), ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        pp.setMargins(0, style.dp(20), style.dp(36), style.dp(20));
        root.addView(panel, pp);
    }

    public View root() {
        return root;
    }

    public void focusFirst() {
        if (allRows[0] != null) {
            allRows[0].post(new Runnable() {
                public void run() {
                    allRows[0].requestFocus();
                }
            });
        }
    }

    public void moveFocus(int delta) {
        int next = Math.max(0, Math.min(allRows.length - 1, focusIdx + delta));
        if (allRows[next] != null) allRows[next].requestFocus();
    }

    public void updateRow(int idx, int value) {
        if (idx < 0 || idx >= PictureRepository.COUNT) return;
        valViews[idx].setText(String.valueOf(value));
        bars[idx].setValue(value);
        allRows[idx].setContentDescription(labels[idx] + " " + value);
    }

    public void updateAll(int[] values) {
        for (int i = 0; i < PictureRepository.COUNT; i++) {
            updateRow(i, values[i]);
        }
    }

    private LinearLayout buildSliderRow(Context c, final int idx, int initialVal) {
        final LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setFocusable(true);
        row.setClickable(true);
        row.setPadding(style.dp(14), style.dp(10), style.dp(14), style.dp(10));
        row.setBackground(rowSurface(false));
        row.setContentDescription(labels[idx] + " " + initialVal);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, style.dp(4), 0, style.dp(4));
        row.setLayoutParams(rlp);

        LinearLayout top = new LinearLayout(c);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new TextView(c);
        lbl.setText(labels[idx]);
        lbl.setTextColor(Style.TEXT_MAIN);
        lbl.setTextSize(17f);
        lbl.setTypeface(style.fontMedium());
        top.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView vv = new TextView(c);
        vv.setText(String.valueOf(initialVal));
        vv.setTextColor(Style.HEADER_TEXT);
        vv.setTextSize(17f);
        vv.setTypeface(style.fontMedium());
        if (Build.VERSION.SDK_INT >= 21) vv.setFontFeatureSettings("tnum");
        valViews[idx] = vv;
        top.addView(vv);
        row.addView(top);

        final Bar bar = new Bar(c, style);
        bar.setValue(initialVal);
        bars[idx] = bar;
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, style.dp(10));
        bp.setMargins(0, style.dp(8), 0, style.dp(2));
        row.addView(bar, bp);

        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                row.setBackground(rowSurface(has));
                bar.setFocused(has);
                if (has) focusIdx = idx;
            }
        });
        row.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent ev) {
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_MINUS) {
                    v.playSoundEffect(SoundEffectConstants.NAVIGATION_LEFT);
                    host.onStep(idx, -2);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT || code == KeyEvent.KEYCODE_PLUS) {
                    v.playSoundEffect(SoundEffectConstants.NAVIGATION_RIGHT);
                    host.onStep(idx, +2);
                    return true;
                }
                return false;
            }
        });
        return row;
    }

    private TextView buildActionRow(Context c, final int rowIdx, String text, View.OnClickListener click) {
        final TextView tv = new TextView(c);
        tv.setText(text);
        tv.setTextColor(FILL_FOCUS);
        tv.setTextSize(16f);
        tv.setTypeface(style.fontMedium());
        tv.setFocusable(true);
        tv.setClickable(true);
        tv.setPadding(style.dp(14), style.dp(11), style.dp(14), style.dp(11));
        tv.setBackground(rowSurface(false));
        tv.setContentDescription(text);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, style.dp(6), 0, style.dp(2));
        tv.setLayoutParams(lp);
        tv.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                tv.setBackground(rowSurface(has));
                if (has) focusIdx = rowIdx;
            }
        });
        tv.setOnClickListener(click);
        tv.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent ev) {
                if (code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    if (ev.getAction() == KeyEvent.ACTION_UP) {
                        v.playSoundEffect(SoundEffectConstants.CLICK);
                        v.performClick();
                    }
                    return true;
                }
                return false;
            }
        });
        return tv;
    }

    private Drawable panelSurface() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xF2172030, 0xF5111826});
        d.setCornerRadius(style.dp(Style.CARD_RADIUS_DP));
        d.setStroke(style.dp(1), Style.CARD_BORDER);
        return d;
    }

    private Drawable rowSurface(boolean focused) {
        float r = style.dp(14);
        if (!focused) {
            GradientDrawable d = new GradientDrawable();
            d.setColor(0x661C273A);
            d.setCornerRadius(r);
            d.setStroke(style.dp(1), 0x1FD8E6FA);
            return d;
        }
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Style.SURFACE_FOCUS_TOP, Style.SURFACE_FOCUS_BOT});
        base.setCornerRadius(r);
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(0x00000000);
        ring.setCornerRadius(r);
        ring.setStroke(style.dp(2.5f), Style.FOCUS_RING);
        return new LayerDrawable(new Drawable[]{base, ring});
    }

    private static final class Bar extends View {
        private final Style style;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int val = 50;
        private boolean focused;

        Bar(Context c, Style style) {
            super(c);
            this.style = style;
        }

        void setValue(int v) {
            val = Math.max(0, Math.min(100, v));
            invalidate();
        }

        void setFocused(boolean f) {
            focused = f;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            float r = h * 0.5f;
            paint.setColor(TRACK_COLOR);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, r, r, paint);
            float fw = w * (val / 100f);
            if (fw > 0) {
                paint.setColor(focused ? FILL_FOCUS : FILL_IDLE);
                rect.set(0, 0, Math.max(fw, style.dp(6)), h);
                canvas.drawRoundRect(rect, r, r, paint);
            }
        }
    }
}

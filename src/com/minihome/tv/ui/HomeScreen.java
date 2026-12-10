package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Sources;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.fx.WeatherBackground;

/**
 * Главный экран: шапка с курсами, погодой, сетью и часами, ряд плиток,
 * строка с кнопкой скрытых и сетка приложений.
 *
 * Класс только собирает разметку и показывает значения. Что делать по нажатию,
 * решает экран через Host — поэтому вид и поведение меняются независимо.
 */
public final class HomeScreen {

    /** Что вид сообщает экрану о действиях пользователя. */
    public interface Host {
        void onTileClick(int index);

        void onHiddenChip();
    }

    private final HomeScreen self = this;

    private final LinearLayout root;
    private final LinearLayout tileRow;
    private final LinearLayout captionRow;
    private final HomeGrid grid;
    private final WeatherBackground background;
    private final TextView captionView;
    private final TextView hiddenChip;
    private final HeaderBar header;
    private View firstTile;
    public HomeScreen(Context c, Style style, HomeGrid.Host gridHost, final Host host) {

        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        background = new WeatherBackground(c);
        root.setBackgroundDrawable(background);
        // Карточки в выделении растут за свои границы — родители не должны их срезать.
        root.setClipChildren(false);
        root.setClipToPadding(false);

        header = new HeaderBar(c, style);
        root.addView(header.view(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Плитки: одинаковая высота, значок вместо подписи.
        tileRow = new LinearLayout(c);
        tileRow.setOrientation(LinearLayout.HORIZONTAL);
        tileRow.setPadding(style.dp(26), style.dp(14), style.dp(26), style.dp(14));
        tileRow.setClipChildren(false);
        tileRow.setClipToPadding(false);
        for (int i = 0; i < Sources.TILES.length; i++) {
            final int idx = i;
            final int accent = Color.parseColor("#" + Sources.TILES[i][2]);
            TileIcon tile = new TileIcon(c, i, accent);
            if (i == 0) firstTile = tile;
            tile.setContentDescription(Sources.label(Sources.TILES[i]));
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setBackgroundDrawable(style.tileCard(accent));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, style.dp(80), 1f);
            lp.setMargins(style.dp(7), style.dp(6), style.dp(7), style.dp(6));
            tile.setLayoutParams(lp);
            tile.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    host.onTileClick(idx);
                }
            });
            FocusFx.apply(style, tile, Style.FOCUS_SCALE);
            tileRow.addView(tile);
        }
        root.addView(tileRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Тонкая светящаяся линия под плитками.
        View divider = new View(c);
        divider.setBackgroundDrawable(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0x002F76C4, Style.SEPARATOR, 0x002F76C4}));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, style.dp(1)));
        dlp.setMargins(style.dp(40), 0, style.dp(40), 0);
        root.addView(divider, dlp);

        captionRow = new LinearLayout(c);
        captionRow.setOrientation(LinearLayout.HORIZONTAL);
        captionRow.setGravity(Gravity.CENTER_VERTICAL);
        captionRow.setPadding(style.dp(36), 0, style.dp(36), 0);
        captionRow.setClipChildren(false);
        captionRow.setClipToPadding(false);

        captionView = new TextView(c);
        captionView.setText("");
        captionView.setVisibility(View.GONE);
        captionView.setTextColor(Style.TEXT_DIM);
        captionView.setTextSize(15f);
        LinearLayout.LayoutParams cvp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        captionRow.addView(captionView, cvp);

        // Кнопка «Скрытые: N» — видно, куда уходят скрытые приложения, и их можно вернуть.
        hiddenChip = new TextView(c);
        hiddenChip.setTextSize(15f);
        hiddenChip.setTypeface(Typeface.DEFAULT_BOLD);
        hiddenChip.setTextColor(Style.TEXT_MAIN);
        hiddenChip.setFocusable(true);
        hiddenChip.setClickable(true);
        hiddenChip.setPadding(style.dp(16), style.dp(8), style.dp(16), style.dp(8));
        hiddenChip.setBackgroundDrawable(style.tileCard(Style.ACCENT_OK));
        hiddenChip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.onHiddenChip();
            }
        });
        hiddenChip.setOnKeyListener(new View.OnKeyListener() {
            public boolean onKey(View v, int code, KeyEvent ev) {
                if (code == KeyEvent.KEYCODE_DPAD_DOWN && ev.getAction() == KeyEvent.ACTION_DOWN) {
                    android.widget.ListAdapter a = self.grid.getAdapter();
                    self.grid.focusPosition(self.grid.getSelectedItemPosition(), a == null ? 0 : a.getCount());
                    return true;
                }
                return false;
            }
        });
        FocusFx.apply(style, hiddenChip, Style.FOCUS_SCALE);
        LinearLayout.LayoutParams hcp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcp.setMargins(0, 0, style.dp(12), 0);
        captionRow.addView(hiddenChip, hcp);

        root.addView(captionRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new HomeGrid(c, style);
        grid.setHost(gridHost);
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public View root() {
        return root;
    }

    public HomeGrid grid() {
        return grid;
    }

    public WeatherBackground background() {
        return background;
    }

    public View firstTile() {
        return firstTile;
    }

    public TextView hiddenChip() {
        return hiddenChip;
    }

    public void setWeather(int code, String text) {
        header.setWeather(code, text);
    }

    public void setRates(String usd, String eur, String btc, String eth) {
        header.setRates(usd, eur, btc, eth);
    }

    public void setClock(String time, String date) {
        header.setClock(time, date);
    }

    public void setNetKind(int kind) {
        header.setNetKind(kind);
    }

    /** Режим управления: подсказка в строке над сеткой (в обычном виде строки нет). */
    public void setEditMode(boolean on) {
        captionView.setText(on ? Texts.HINT[Texts.lang()] : "");
        captionView.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    public void setHiddenCount(int n) {
        if (n <= 0) {
            hiddenChip.setVisibility(View.GONE);
        } else {
            hiddenChip.setVisibility(View.VISIBLE);
            hiddenChip.setText(Texts.HIDDEN_CAPTION[Texts.lang()] + " " + n);
        }
    }

    /** Есть ли на экране настоящее выделение: корень в фокусе пульт не двигает. */
    public boolean hasUsefulFocus() {
        View f = root.findFocus();
        if (f == null) return false;
        if (f == firstTile || f == grid || f == hiddenChip) return true;
        for (int i = 0; i < grid.getChildCount(); i++) {
            if (grid.getChildAt(i) == f) return true;
        }
        for (int i = 0; i < tileRow.getChildCount(); i++) {
            if (tileRow.getChildAt(i) == f) return true;
        }
        return false;
    }
}

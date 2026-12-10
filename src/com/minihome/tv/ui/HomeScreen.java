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

    private final Context ctx;
    private final Style style;
    private final HomeScreen self = this;

    private final LinearLayout root;
    private final LinearLayout tileRow;
    private final LinearLayout captionRow;
    private final HomeGrid grid;
    private final WeatherBackground background;
    private final TextView clockView;
    private final TextView dateView;
    private final TextView captionView;
    private final TextView hiddenChip;
    private final TextView weatherView;
    private final WeatherIcon weatherIcon;
    private final NetIcon netView;
    private final TextView[] rateViews = new TextView[4];
    private View firstTile;
    private boolean editMode;

    public HomeScreen(Context c, Style style, HomeGrid.Host gridHost, final Host host) {
        this.ctx = c;
        this.style = style;

        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        background = new WeatherBackground(c);
        root.setBackgroundDrawable(background);
        // Карточки в выделении растут за свои границы — родители не должны их срезать.
        root.setClipChildren(false);
        root.setClipToPadding(false);

        LinearLayout header = new LinearLayout(c);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(style.dp(40), 0, style.dp(40), 0);

        // Курсы валют слева: значок и число, обновление редко.
        LinearLayout ratesBox = new LinearLayout(c);
        ratesBox.setOrientation(LinearLayout.HORIZONTAL);
        ratesBox.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 4; i++) {
            LinearLayout rateBox = new LinearLayout(c);
            rateBox.setOrientation(LinearLayout.HORIZONTAL);
            rateBox.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rbp.setMargins(style.dp(24), 0, 0, 0);
            rateBox.setLayoutParams(rbp);

            CoinIcon icon = new CoinIcon(c, i);
            rateBox.addView(icon, new LinearLayout.LayoutParams(style.dp(26), style.dp(26)));

            TextView rv = new TextView(c);
            rv.setTextColor(Style.TEXT_MAIN);
            rv.setTextSize(16f);
            rv.setTypeface(Typeface.DEFAULT_BOLD);
            rv.setShadowLayer(style.dp(3f), 0, 0, Style.SHADOW);
            LinearLayout.LayoutParams rvp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rvp.setMargins(style.dp(6), 0, 0, 0);
            rateBox.addView(rv, rvp);
            rateViews[i] = rv;
            ratesBox.addView(rateBox);
        }
        header.addView(ratesBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Погода: значок и температура рядом с часами, крупно.
        LinearLayout weatherRow = new LinearLayout(c);
        weatherRow.setOrientation(LinearLayout.HORIZONTAL);
        weatherRow.setGravity(Gravity.CENTER_VERTICAL);
        weatherIcon = new WeatherIcon(c);
        weatherRow.addView(weatherIcon, new LinearLayout.LayoutParams(style.dp(42), style.dp(42)));
        weatherView = new TextView(c);
        weatherView.setTextColor(Style.TEXT_MAIN);
        weatherView.setTextSize(30f);
        weatherView.setTypeface(Typeface.DEFAULT_BOLD);
        weatherView.setShadowLayer(style.dp(3f), 0, 0, Style.SHADOW);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(style.dp(10), 0, 0, 0);
        weatherRow.addView(weatherView, wlp);
        LinearLayout.LayoutParams wrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrp.setMargins(0, 0, style.dp(26), 0);
        header.addView(weatherRow, wrp);

        // Сеть: значок в мягкой подложке.
        LinearLayout netChip = new LinearLayout(c);
        netChip.setGravity(Gravity.CENTER);
        netChip.setBackgroundDrawable(style.rounded(0x1FFFFFFF, 0, 0));
        netChip.setPadding(style.dp(10), style.dp(6), style.dp(10), style.dp(6));
        netView = new NetIcon(c);
        netChip.addView(netView, new LinearLayout.LayoutParams(style.dp(46), style.dp(40)));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.setMargins(0, 0, style.dp(26), 0);
        header.addView(netChip, np);

        // Часы и дата справа.
        LinearLayout timeCol = new LinearLayout(c);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        timeCol.setGravity(Gravity.RIGHT);
        clockView = new TextView(c);
        clockView.setTextColor(Style.TEXT_MAIN);
        clockView.setTextSize(54f);
        clockView.setTypeface(Typeface.DEFAULT_BOLD);
        clockView.setShadowLayer(style.dp(3f), 0, 0, Style.SHADOW);
        clockView.setGravity(Gravity.RIGHT);
        timeCol.addView(clockView);
        dateView = new TextView(c);
        dateView.setTextColor(Style.HEADER_TEXT);
        dateView.setTextSize(20f);
        dateView.setShadowLayer(style.dp(3f), 0, 0, Style.SHADOW);
        dateView.setGravity(Gravity.RIGHT);
        timeCol.addView(dateView);
        header.addView(timeCol);

        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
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
        weatherIcon.setCode(code);
        weatherView.setText(text);
    }

    public void setRates(String usd, String eur, String btc, String eth) {
        String[] v = {usd, eur, btc, eth};
        for (int i = 0; i < rateViews.length; i++) rateViews[i].setText(v[i] == null ? "" : v[i]);
    }

    public void setClock(String time, String date) {
        clockView.setText(time);
        dateView.setText(date);
    }

    public void setNetKind(int kind) {
        netView.set(kind);
    }

    /** Режим управления: подсветка кнопки и подсказка в строке над сеткой. */
    public void setEditMode(boolean on) {
        editMode = on;
        captionView.setText(on ? Texts.HINT[Texts.lang()] : "");
        captionView.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    public boolean isEditMode() {
        return editMode;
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

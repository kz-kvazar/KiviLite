package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.ListAdapter;
import android.widget.TextView;

import com.minihome.tv.core.Sources;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.fx.WeatherBackground;

/**
 * Главный экран: шапка с курсами, погодой, сетью и часами, ряд плиток,
 * строка с кнопкой скрытых и сетка приложений.
 * Инкапсулирует внутреннее дерево фокуса (включая переход из сетки на чип скрытых)
 * и не раскрывает контроллеру внутренние View-узлы (MVC).
 */
public final class HomeScreen {

    public interface Host {
        void onTileClick(int index);
        void onHiddenChip();
    }

    private final LinearLayout root;
    private final LinearLayout tileRow;
    private final LinearLayout captionRow;
    private final HomeGrid grid;
    private final WeatherBackground background;
    private final TextView captionView;
    private final TextView hiddenChip;
    private final HeaderBar header;
    private final TileIcon[] tiles;
    private View firstTile;
    private int lastHiddenCount = -1;
    private Boolean lastEditMode;
    private int pendingAppCount;
    private final Runnable ensureFocusTask = new Runnable() {
        public void run() {
            if (hasUsefulFocus()) return;
            if (pendingAppCount > 0) grid.focusPosition(0, pendingAppCount);
            else if (firstTile != null) firstTile.requestFocus();
        }
    };

    public HomeScreen(Context c, Style style, WeatherBackground bg, final Host host) {
        root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        background = bg;
        root.setBackground(background);
        root.setClipChildren(false);
        root.setClipToPadding(false);

        header = new HeaderBar(c, style);
        root.addView(header.view(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        tileRow = new LinearLayout(c);
        tileRow.setOrientation(LinearLayout.HORIZONTAL);
        tileRow.setPadding(style.dp(28), style.dp(10), style.dp(28), style.dp(8));
        tileRow.setClipChildren(false);
        tileRow.setClipToPadding(false);
        tiles = new TileIcon[Sources.TILES.length];
        View.OnKeyListener numpadOk = new View.OnKeyListener() {
            @Override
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
        };
        ViewOutlineProvider tileOutline = Build.VERSION.SDK_INT >= 21
                ? FocusFx.roundOutline(style) : null;
        View.OnFocusChangeListener tileFocus = FocusFx.listener(style, Style.FOCUS_SCALE);
        for (int i = 0; i < Sources.TILES.length; i++) {
            final int idx = i;
            final int accent = Color.parseColor("#" + Sources.TILES[i][2]);
            TileIcon tile = new TileIcon(c, i, accent);
            tile.setId(View.generateViewId());
            tiles[i] = tile;
            if (i == 0) firstTile = tile;
            tile.setContentDescription(Sources.label(Sources.TILES[i]));
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setBackground(style.tileCard(accent));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, style.dp(76), 1f);
            lp.setMargins(style.dp(8), style.dp(4), style.dp(8), style.dp(4));
            tile.setLayoutParams(lp);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.onTileClick(idx);
                }
            });
            tile.setOnKeyListener(numpadOk);
            FocusFx.apply(tileOutline, tileFocus, tile);
            tileRow.addView(tile);
        }
        // Явная горизонтальная цепочка фокуса с самозамыканием краёв (Google TV D-pad Guidelines)
        for (int i = 0; i < tiles.length; i++) {
            tiles[i].setNextFocusLeftId(i > 0 ? tiles[i - 1].getId() : tiles[i].getId());
            tiles[i].setNextFocusRightId(i + 1 < tiles.length ? tiles[i + 1].getId() : tiles[i].getId());
            tiles[i].setNextFocusUpId(tiles[i].getId());
        }
        root.addView(tileRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        captionRow = new LinearLayout(c);
        captionRow.setOrientation(LinearLayout.HORIZONTAL);
        captionRow.setGravity(Gravity.CENTER_VERTICAL);
        captionRow.setPadding(style.dp(36), style.dp(4), style.dp(36), style.dp(4));
        captionRow.setClipChildren(false);
        captionRow.setClipToPadding(false);

        captionView = new TextView(c);
        captionView.setText("");
        captionView.setVisibility(View.GONE);
        captionView.setTextColor(Style.TEXT_DIM);
        captionView.setTextSize(14f);
        captionView.setTypeface(style.fontMedium());
        LinearLayout.LayoutParams cvp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        captionRow.addView(captionView, cvp);

        hiddenChip = new TextView(c);
        hiddenChip.setId(View.generateViewId());
        hiddenChip.setTextSize(14f);
        hiddenChip.setTypeface(style.fontMedium());
        hiddenChip.setIncludeFontPadding(false);
        hiddenChip.setTextColor(Style.TEXT_MAIN);
        hiddenChip.setFocusable(true);
        hiddenChip.setClickable(true);
        hiddenChip.setPadding(style.dp(16), style.dp(8), style.dp(16), style.dp(8));
        hiddenChip.setBackground(style.chipCard(Style.ACCENT_OK));
        if (tiles.length > 0) hiddenChip.setNextFocusUpId(tiles[tiles.length - 1].getId());
        hiddenChip.setNextFocusLeftId(hiddenChip.getId());
        hiddenChip.setNextFocusRightId(hiddenChip.getId());
        hiddenChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.onHiddenChip();
            }
        });
        hiddenChip.setOnKeyListener(new View.OnKeyListener() {
            @Override
            public boolean onKey(View v, int code, KeyEvent ev) {
                if (code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    if (ev.getAction() == KeyEvent.ACTION_UP) {
                        v.playSoundEffect(SoundEffectConstants.CLICK);
                        v.performClick();
                    }
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_DOWN && ev.getAction() == KeyEvent.ACTION_DOWN) {
                    v.playSoundEffect(SoundEffectConstants.NAVIGATION_DOWN);
                    ListAdapter a = grid.getAdapter();
                    grid.focusPosition(grid.getSelectedItemPosition(), a == null ? 0 : a.getCount());
                    return true;
                }
                return false;
            }
        });
        FocusFx.applyPill(style, hiddenChip, Style.CHIP_FOCUS_SCALE);
        LinearLayout.LayoutParams hcp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hcp.setMargins(0, style.dp(2), 0, style.dp(2));
        captionRow.addView(hiddenChip, hcp);

        root.addView(captionRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        grid = new HomeGrid(c, style);
        grid.setHost(new HomeGrid.Host() {
            @Override
            public boolean onUpFromFirstRow() {
                if (hiddenChip.getVisibility() == View.VISIBLE) {
                    hiddenChip.playSoundEffect(SoundEffectConstants.NAVIGATION_UP);
                    hiddenChip.requestFocus();
                    return true;
                }
                return false;
            }
        });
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

    public void setEditMode(boolean on) {
        if (lastEditMode != null && lastEditMode.booleanValue() == on) return;
        lastEditMode = Boolean.valueOf(on);
        captionView.setText(on ? Texts.of(Texts.HINT) : "");
        captionView.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    public void setHiddenCount(int n) {
        if (n == lastHiddenCount) return;
        lastHiddenCount = n;
        if (n <= 0) {
            hiddenChip.setVisibility(View.GONE);
        } else {
            hiddenChip.setVisibility(View.VISIBLE);
            String label = Texts.of(Texts.HIDDEN_CAPTION) + " " + n;
            hiddenChip.setText(label);
            hiddenChip.setContentDescription(label);
        }
    }

    /** Обновляет локализованные подписи плиток и панелей после смены языка системы. */
    public void refreshLocale(boolean editMode, int hiddenCount) {
        header.refreshLocale();
        for (int i = 0; i < tiles.length; i++) {
            tiles[i].setContentDescription(Sources.label(Sources.TILES[i]));
            tiles[i].invalidate();
        }
        lastEditMode = null;
        lastHiddenCount = -1;
        setEditMode(editMode);
        setHiddenCount(hiddenCount);
    }

    /** Гарантирует видимый фокус на карточках или верхнем ряду после обновления сетки. */
    public void ensureFocus(final int appCount) {
        if (hasUsefulFocus()) return;
        pendingAppCount = appCount;
        root.removeCallbacks(ensureFocusTask);
        root.post(ensureFocusTask);
    }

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

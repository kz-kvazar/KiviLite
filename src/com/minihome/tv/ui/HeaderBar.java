package com.minihome.tv.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;

/**
 * Шапка экрана: курсы, погода, сеть, часы и дата. Отдельный вид, потому что это
 * только отображение — экран не обязан знать, как собраны эти элементы.
 */
public final class HeaderBar {

    private final LinearLayout bar;
    private final TextView clockView;
    private final TextView dateView;
    private final TextView weatherView;
    private final WeatherIcon weatherIcon;
    private final NetIcon netView;
    private final TextView[] rateViews = new TextView[4];

    public HeaderBar(Context c, Style style) {
        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(style.dp(40), 0, style.dp(40), 0);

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
        bar.addView(ratesBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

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
        bar.addView(weatherRow, wrp);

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
        bar.addView(netChip, np);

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
        bar.addView(timeCol);
    }

    public LinearLayout view() {
        return bar;
    }

    public void setWeather(int code, String text) {
        weatherIcon.setCode(code);
        weatherView.setText(text);
    }

    public void setRates(String usd, String eur, String btc, String eth) {
        rateViews[0].setText(usd == null ? "" : usd);
        rateViews[1].setText(eur == null ? "" : eur);
        rateViews[2].setText(btc == null ? "" : btc);
        rateViews[3].setText(eth == null ? "" : eth);
    }

    public void setClock(String time, String date) {
        clockView.setText(time);
        dateView.setText(date);
    }

    public void setNetKind(int kind) {
        netView.set(kind);
    }
}

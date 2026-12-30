package com.minihome.tv.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;

/**
 * Шапка экрана в стиле MD3 Top App Bar: сгруппированные тональные капсулы
 * (курсы слева, погода и сеть справа) и чистая типографика часов и даты.
 * Порядок элементов сохранён: курсы -> погода -> сеть -> часы/дата.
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
        bar.setPadding(style.dp(36), style.dp(14), style.dp(36), style.dp(4));

        // Слева: единая MD3-капсула курсов валют, выровненная строго по левому краю 36 dp.
        LinearLayout leftSlot = new LinearLayout(c);
        leftSlot.setOrientation(LinearLayout.HORIZONTAL);
        leftSlot.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        LinearLayout ratesPill = new LinearLayout(c);
        ratesPill.setOrientation(LinearLayout.HORIZONTAL);
        ratesPill.setGravity(Gravity.CENTER_VERTICAL);
        ratesPill.setBackgroundDrawable(style.pillSurface());
        ratesPill.setPadding(style.dp(16), style.dp(9), style.dp(18), style.dp(9));

        for (int i = 0; i < 4; i++) {
            LinearLayout rateBox = new LinearLayout(c);
            rateBox.setOrientation(LinearLayout.HORIZONTAL);
            rateBox.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rbp.setMargins(i == 0 ? 0 : style.dp(18), 0, 0, 0);
            rateBox.setLayoutParams(rbp);

            CoinIcon icon = new CoinIcon(c, i);
            rateBox.addView(icon, new LinearLayout.LayoutParams(style.dp(22), style.dp(22)));

            TextView rv = new TextView(c);
            rv.setTextColor(Style.TEXT_MAIN);
            rv.setTextSize(15f);
            rv.setTypeface(style.fontMedium());
            rv.setIncludeFontPadding(false);
            LinearLayout.LayoutParams rvp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rvp.setMargins(style.dp(6), 0, 0, 0);
            rateBox.addView(rv, rvp);
            rateViews[i] = rv;
            ratesPill.addView(rateBox);
        }
        leftSlot.addView(ratesPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44)));
        bar.addView(leftSlot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // Погода: синхронизированная по высоте MD3-капсула (значок + температура, без города).
        LinearLayout weatherPill = new LinearLayout(c);
        weatherPill.setOrientation(LinearLayout.HORIZONTAL);
        weatherPill.setGravity(Gravity.CENTER_VERTICAL);
        weatherPill.setBackgroundDrawable(style.pillSurface());
        weatherPill.setPadding(style.dp(14), 0, style.dp(16), 0);

        weatherIcon = new WeatherIcon(c);
        weatherPill.addView(weatherIcon, new LinearLayout.LayoutParams(style.dp(32), style.dp(32)));

        weatherView = new TextView(c);
        weatherView.setTextColor(Style.TEXT_MAIN);
        weatherView.setTextSize(23f);
        weatherView.setTypeface(style.fontMedium());
        weatherView.setIncludeFontPadding(false);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(style.dp(8), 0, 0, 0);
        weatherPill.addView(weatherView, wlp);

        LinearLayout.LayoutParams wrp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        wrp.setMargins(0, 0, style.dp(10), 0);
        bar.addView(weatherPill, wrp);

        // Сеть: MD3-капсула той же высоты 44 dp.
        LinearLayout netChip = new LinearLayout(c);
        netChip.setGravity(Gravity.CENTER);
        netChip.setBackgroundDrawable(style.pillSurface());
        netChip.setPadding(style.dp(12), 0, style.dp(12), 0);
        netView = new NetIcon(c);
        netChip.addView(netView, new LinearLayout.LayoutParams(style.dp(34), style.dp(28)));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        np.setMargins(0, 0, style.dp(20), 0);
        bar.addView(netChip, np);

        // Часы и дата справа: чистая MD3 Display/Label иерархия.
        LinearLayout timeCol = new LinearLayout(c);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        timeCol.setGravity(Gravity.RIGHT);

        clockView = new TextView(c);
        clockView.setTextColor(Style.TEXT_MAIN);
        clockView.setTextSize(48f);
        clockView.setTypeface(style.fontMedium());
        clockView.setIncludeFontPadding(false);
        clockView.setShadowLayer(style.dp(3f), 0, style.dp(1f), Style.SHADOW);
        clockView.setGravity(Gravity.RIGHT);
        timeCol.addView(clockView);

        dateView = new TextView(c);
        dateView.setTextColor(Style.HEADER_TEXT);
        dateView.setTextSize(16f);
        dateView.setTypeface(style.fontRegular());
        dateView.setIncludeFontPadding(false);
        dateView.setShadowLayer(style.dp(2f), 0, style.dp(1f), Style.SHADOW);
        dateView.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams dpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dpLp.setMargins(0, style.dp(2), 0, 0);
        timeCol.addView(dateView, dpLp);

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

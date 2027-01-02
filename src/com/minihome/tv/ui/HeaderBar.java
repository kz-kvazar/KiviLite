package com.minihome.tv.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.net.NetStatus;

/**
 * Шапка экрана в стиле MD3 Top App Bar: сгруппированные тональные капсулы
 * (курсы слева, погода и сеть справа) и чистая типографика часов и даты.
 * Порядок элементов сохранён: курсы -> погода -> сеть -> часы/дата.
 */
public final class HeaderBar {

    private final LinearLayout bar;
    private final LinearLayout ratesPill;
    private final LinearLayout weatherPill;
    private final LinearLayout netChip;
    private final TextView clockView;
    private final TextView dateView;
    private final TextView weatherView;
    private final WeatherIcon weatherIcon;
    private final NetIcon netView;
    private final TextView[] rateViews = new TextView[4];
    private final String[] lastRates = new String[4];
    private String lastTime, lastDate, lastWeatherText;
    private int lastWeatherCode = Integer.MIN_VALUE;
    private int lastNetKind = -1;

    public HeaderBar(Context c, Style style) {
        bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(style.dp(36), style.dp(14), style.dp(36), style.dp(4));

        // Слева: единая MD3-капсула курсов валют, выровненная строго по левому краю 36 dp.
        LinearLayout leftSlot = new LinearLayout(c);
        leftSlot.setOrientation(LinearLayout.HORIZONTAL);
        leftSlot.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        ratesPill = new LinearLayout(c);
        ratesPill.setOrientation(LinearLayout.HORIZONTAL);
        ratesPill.setGravity(Gravity.CENTER_VERTICAL);
        ratesPill.setBackground(style.pillSurface());
        ratesPill.setContentDescription(Texts.of(Texts.DESC_RATES));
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
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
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
        weatherPill = new LinearLayout(c);
        weatherPill.setOrientation(LinearLayout.HORIZONTAL);
        weatherPill.setGravity(Gravity.CENTER_VERTICAL);
        weatherPill.setBackground(style.pillSurface());
        weatherPill.setContentDescription(Texts.of(Texts.DESC_WEATHER));
        weatherPill.setPadding(style.dp(14), 0, style.dp(16), 0);
        weatherPill.setVisibility(View.GONE);

        weatherIcon = new WeatherIcon(c);
        weatherIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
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
        netChip = new LinearLayout(c);
        netChip.setGravity(Gravity.CENTER);
        netChip.setBackground(style.pillSurface());
        netChip.setPadding(style.dp(12), 0, style.dp(12), 0);
        netView = new NetIcon(c);
        netView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        netChip.addView(netView, new LinearLayout.LayoutParams(style.dp(34), style.dp(28)));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, style.dp(44));
        np.setMargins(0, 0, style.dp(20), 0);
        bar.addView(netChip, np);

        // Часы и дата справа: чистая MD3 Display/Label иерархия.
        // Важно: не задавать setFontFeatureSettings("tnum") — на Android 6.0.1 (Minikin) это ломает
        // измерение/отрисовку минут после двоеточия; у Roboto цифры и так табличной ширины.
        LinearLayout timeCol = new LinearLayout(c);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        timeCol.setGravity(Gravity.RIGHT);

        clockView = new TextView(c);
        clockView.setTextColor(Style.TEXT_MAIN);
        clockView.setTextSize(48f);
        clockView.setTypeface(style.fontMedium());
        clockView.setIncludeFontPadding(false);
        clockView.setSingleLine(true);
        clockView.setShadowLayer(style.dp(3f), 0, style.dp(1f), Style.SHADOW);
        clockView.setGravity(Gravity.RIGHT);
        timeCol.addView(clockView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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
        String t = text == null ? "" : text;
        boolean has = code >= 0 || !t.isEmpty();
        int vis = has ? View.VISIBLE : View.GONE;
        if (weatherPill.getVisibility() != vis) {
            weatherPill.setVisibility(vis);
        }
        weatherIcon.setCode(code);
        if (code != lastWeatherCode || !t.equals(lastWeatherText)) {
            lastWeatherCode = code;
            lastWeatherText = t;
            weatherView.setText(t);
            weatherPill.setContentDescription(t.isEmpty()
                    ? Texts.of(Texts.DESC_WEATHER)
                    : Texts.of(Texts.DESC_WEATHER) + " " + t);
        }
    }

    /** Обновляет локализованные описания TalkBack после смены системного языка. */
    public void refreshLocale() {
        ratesPill.setContentDescription(Texts.of(Texts.DESC_RATES));
        String wt = lastWeatherText == null ? "" : lastWeatherText;
        weatherPill.setContentDescription(wt.isEmpty()
                ? Texts.of(Texts.DESC_WEATHER)
                : Texts.of(Texts.DESC_WEATHER) + " " + wt);
        if (lastNetKind >= 0) {
            String[] desc = lastNetKind == NetStatus.ETHERNET ? Texts.DESC_NET_ETH
                    : (lastNetKind == NetStatus.WIFI ? Texts.DESC_NET_WIFI : Texts.DESC_NET_NONE);
            netChip.setContentDescription(Texts.of(desc));
        }
    }

    public void setRates(String usd, String eur, String btc, String eth) {
        setRate(0, usd);
        setRate(1, eur);
        setRate(2, btc);
        setRate(3, eth);
    }

    private void setRate(int idx, String val) {
        String s = val == null ? "" : val;
        if (!s.equals(lastRates[idx])) {
            lastRates[idx] = s;
            rateViews[idx].setText(s);
        }
    }

    public void setClock(String time, String date) {
        if (time != null && !time.equals(lastTime)) {
            lastTime = time;
            clockView.setText(time);
        }
        if (date != null && !date.equals(lastDate)) {
            lastDate = date;
            dateView.setText(date);
        }
    }

    public void setNetKind(int kind) {
        netView.set(kind);
        if (lastNetKind != kind) {
            lastNetKind = kind;
            String[] desc = kind == NetStatus.ETHERNET ? Texts.DESC_NET_ETH
                    : (kind == NetStatus.WIFI ? Texts.DESC_NET_WIFI : Texts.DESC_NET_NONE);
            netChip.setContentDescription(Texts.of(desc));
        }
    }
}

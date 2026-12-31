package com.minihome.tv.rates;

import com.minihome.tv.net.HttpClient;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Курсы из двух открытых сервисов: open.er-api.com (USD/EUR в гривне) и
 * coingecko (BTC и ETH одним запросом). Разбор ответов — через встроенный org.json.
 */
public final class HttpRatesSource implements RatesSource {

    private final HttpClient http;

    public HttpRatesSource(HttpClient http) {
        this.http = http;
    }

    @Override
    public Rates fetch() {
        String usd = null, eur = null, btc = null, eth = null;
        try {
            JSONObject root = new JSONObject(http.get("https://open.er-api.com/v6/latest/USD"));
            JSONObject rates = root.optJSONObject("rates");
            if (rates != null && rates.has("UAH")) {
                double uah = rates.getDouble("UAH");
                usd = money(uah);
                if (rates.has("EUR")) {
                    double eurInUsd = rates.getDouble("EUR");
                    if (eurInUsd > 0d) eur = money(uah / eurInUsd);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            JSONObject cg = new JSONObject(http.get(
                    "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd"));
            JSONObject b = cg.optJSONObject("bitcoin");
            JSONObject e2 = cg.optJSONObject("ethereum");
            if (b != null && b.has("usd")) btc = money0(b.getDouble("usd"));
            if (e2 != null && e2.has("usd")) eth = money0(e2.getDouble("usd"));
        } catch (Throwable ignored) {
        }
        Rates r = new Rates(usd, eur, btc, eth, System.currentTimeMillis());
        return r.isEmpty() ? null : r;
    }

    private static String money0(double v) {
        return String.format(Locale.US, "%,.0f", v).replace(',', ' ');
    }

    private static String money(double v) {
        return String.format(Locale.US, "%.2f", v);
    }
}

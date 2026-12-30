package com.minihome.tv.rates;

import com.minihome.tv.net.Http;

import java.util.Locale;

/**
 * Курсы из двух открытых сервисов: open.er-api.com (USD/EUR в гривне) и
 * coingecko (BTC и ETH одним запросом). Сервисы опрашиваются независимо:
 * сбой одного не теряет данные второго.
 */
public final class HttpRatesSource implements RatesSource {

    @Override
    public Rates fetch() {
        String usd = null, eur = null, btc = null, eth = null;
        try {
            String er = Http.get("https://open.er-api.com/v6/latest/USD");
            String uah = Http.num(er, "UAH");
            String eurInUsd = Http.num(er, "EUR");
            if (uah != null) usd = money(uah);
            if (uah != null && eurInUsd != null) {
                double e = Double.parseDouble(eurInUsd);
                if (e > 0) eur = money(String.valueOf(Double.parseDouble(uah) / e));
            }
        } catch (Throwable ignored) {
        }
        try {
            String cg = Http.get("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd");
            String b = Http.numIn(cg, "bitcoin", "usd");
            String e2 = Http.numIn(cg, "ethereum", "usd");
            if (b != null) btc = money0(b);
            if (e2 != null) eth = money0(e2);
        } catch (Throwable ignored) {
        }
        Rates r = new Rates(usd, eur, btc, eth, System.currentTimeMillis());
        return r.isEmpty() ? null : r;
    }

    private static String money0(String raw) {
        try {
            return String.format(Locale.US, "%,.0f", Double.parseDouble(raw)).replace(',', ' ');
        } catch (Throwable t) {
            return raw;
        }
    }

    private static String money(String raw) {
        try {
            return String.format(Locale.US, "%.2f", Double.parseDouble(raw));
        } catch (Throwable t) {
            return raw;
        }
    }
}

package com.minihome.tv.rates;

import com.minihome.tv.net.Http;

/**
 * Курсы из двух открытых сервисов: open.er-api.com — доллар и евро в гривне,
 * coingecko — биткоин и эфириум в долларах.
 */
public final class HttpRatesSource implements RatesSource {

    @Override
    public Rates fetch() throws Exception {
        String usd = null, eur = null, btc = null, eth = null;
        String er = Http.get("https://open.er-api.com/v6/latest/USD");
        String uah = Http.num(er, "UAH");                 // доллар в гривне
        String eurInUsd = Http.num(er, "EUR");
        if (uah != null) usd = money(uah);
        if (uah != null && eurInUsd != null) {
            double e = Double.parseDouble(eurInUsd);
            if (e > 0) eur = money(String.valueOf(Double.parseDouble(uah) / e));   // евро в гривне
        }
        String cg = Http.get("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=usd");
        String b = Http.num(cg, "usd");                   // биткоин в долларах
        if (b != null) btc = money0(b);
        String cg2 = Http.get("https://api.coingecko.com/api/v3/simple/price?ids=ethereum&vs_currencies=usd");
        String e2 = Http.num(cg2, "usd");                 // эфириум в долларах
        if (e2 != null) eth = money0(e2);
        Rates r = new Rates(usd, eur, btc, eth, System.currentTimeMillis());
        return r.isEmpty() ? null : r;
    }

    /** Крипта — целыми числами, с разделителем разрядов. */
    private static String money0(String raw) {
        try {
            return String.format(java.util.Locale.US, "%,.0f", Double.parseDouble(raw)).replace(',', ' ');
        } catch (Throwable t) {
            return raw;
        }
    }

    private static String money(String raw) {
        try {
            return String.format(java.util.Locale.US, "%.2f", Double.parseDouble(raw));
        } catch (Throwable t) {
            return raw;
        }
    }
}

package com.minihome.tv.rates;

/**
 * Курсы в шапке: строки уже в том виде, в каком их показываем
 * (доллар и евро с копейками, крипта целыми числами).
 */
public final class Rates {

    public final String usd;
    public final String eur;
    public final String btc;
    public final String eth;
    public final long ts;

    public Rates(String usd, String eur, String btc, String eth, long ts) {
        this.usd = usd;
        this.eur = eur;
        this.btc = btc;
        this.eth = eth;
        this.ts = ts;
    }

    public boolean isEmpty() {
        return usd == null && eur == null && btc == null && eth == null;
    }
}

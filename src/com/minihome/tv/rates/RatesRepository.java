package com.minihome.tv.rates;

import android.content.Context;
import android.content.SharedPreferences;

import com.minihome.tv.data.CachedRepository;
import com.minihome.tv.net.NetStatus;

/**
 * Курсы с кэшем на 3,5 часа: показываем последнее известное значение,
 * в сеть идём только по сроку годности или по принудительному запросу.
 * Потоки и хранение — в CachedRepository, здесь только курсы.
 */
public final class RatesRepository extends CachedRepository<Rates> {

    /** Узкий слушатель экрана: только курсы. */
    public interface Listener {
        void onRates(Rates rates);
    }

    private static final String PREFS = "rates";
    private static final long TTL_MS = 12600000L;      // 3,5 часа

    private final RatesSource source;

    public RatesRepository(Context ctx, RatesSource source, NetStatus net) {
        super(ctx, PREFS, TTL_MS, net);
        this.source = source;
    }

    public void setListener(final Listener l) {
        if (l == null) {
            setSink(null);
            return;
        }
        setSink(new Sink<Rates>() {
            public void onValue(Rates r) {
                l.onRates(r);
            }
        });
    }

    @Override
    protected Rates load(SharedPreferences prefs) {
        if (!prefs.contains("ts")) return null;
        return new Rates(prefs.getString("uah", null), prefs.getString("eur", null),
                prefs.getString("btc", null), prefs.getString("eth", null),
                prefs.getLong("ts", 0L));
    }

    @Override
    protected void store(SharedPreferences prefs, Rates r) {
        prefs.edit().putString("uah", r.usd).putString("eur", r.eur)
                .putString("btc", r.btc).putString("eth", r.eth).putLong("ts", r.ts).apply();
    }

    @Override
    protected Rates fetch(Rates previous) throws Exception {
        Rates r = source.fetch();
        if (r == null) return null;
        if (previous == null) return r;
        // При сбое одного из двух сервисов сохраняем последнее известное значение второго.
        return new Rates(
                r.usd != null ? r.usd : previous.usd,
                r.eur != null ? r.eur : previous.eur,
                r.btc != null ? r.btc : previous.btc,
                r.eth != null ? r.eth : previous.eth,
                r.ts);
    }

    @Override
    protected long stamp(Rates r) {
        return r.ts;
    }
}

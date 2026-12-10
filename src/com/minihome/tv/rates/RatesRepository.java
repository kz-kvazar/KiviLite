package com.minihome.tv.rates;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.minihome.tv.net.NetStatus;

/**
 * Курсы с кэшем: обновление раз в 3,5 часа, показываем последнее известное значение.
 * Экран не знает ни про потоки, ни про срок годности данных.
 */
public final class RatesRepository {

    public interface Listener {
        void onRates(Rates rates);
    }

    private static final String PREFS = "rates";
    private static final long TTL_MS = 12600000L;      // 3,5 часа

    private final SharedPreferences prefs;
    private final RatesSource source;
    private final NetStatus net;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Listener listener;
    private Rates current;
    private boolean busy;

    public RatesRepository(Context ctx, RatesSource source, NetStatus net) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.source = source;
        this.net = net;
        this.current = read();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public Rates current() {
        return current;
    }

    public void refresh(boolean force) {
        emit(current);
        long age = System.currentTimeMillis() - (current == null ? 0L : current.ts);
        if ((!force && age < TTL_MS) || busy || !net.online()) return;
        busy = true;
        new Thread(new Runnable() {
            public void run() {
                try {
                    final Rates r = source.fetch();
                    if (r == null) return;
                    write(r);
                    current = r;
                    ui.post(new Runnable() {
                        public void run() {
                            emit(r);
                        }
                    });
                } catch (Throwable ignored) {
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    private void emit(Rates r) {
        if (listener != null) listener.onRates(r);
    }

    private Rates read() {
        if (!prefs.contains("ts")) return null;
        return new Rates(prefs.getString("uah", null), prefs.getString("eur", null),
                prefs.getString("btc", null), prefs.getString("eth", null),
                prefs.getLong("ts", 0L));
    }

    private void write(Rates r) {
        prefs.edit().putString("uah", r.usd).putString("eur", r.eur)
                .putString("btc", r.btc).putString("eth", r.eth).putLong("ts", r.ts).commit();
    }
}

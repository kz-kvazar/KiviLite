package com.minihome.tv.weather;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.minihome.tv.net.NetStatus;

/**
 * Погода с кэшем: сразу отдаёт последнее значение, в сеть идёт только когда
 * данные старше часа или обновление попросили принудительно.
 * Экран получает результат через слушателя, сам про потоки не думает.
 */
public final class WeatherRepository {

    public interface Listener {
        void onWeather(Weather weather);
    }

    private static final String PREFS = "weather";
    private static final long TTL_MS = 3600000L;

    private final SharedPreferences prefs;
    private final WeatherSource source;
    private final NetStatus net;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Listener listener;
    private Weather current;
    private boolean busy;

    public WeatherRepository(Context ctx, WeatherSource source, NetStatus net) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.source = source;
        this.net = net;
        this.current = read();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public Weather current() {
        return current;
    }

    /**
     * Показать последнее значение и, если оно устарело, сходить за новым.
     * Сеть — только при наличии подключения.
     */
    public void refresh(boolean force) {
        emit(current);
        long age = System.currentTimeMillis() - (current == null ? 0L : current.ts);
        if ((!force && age < TTL_MS) || busy || !net.online()) return;
        busy = true;
        final Weather previous = current;
        new Thread(new Runnable() {
            public void run() {
                try {
                    final Weather w = source.fetch(previous);
                    if (w == null) return;
                    write(w);
                    current = w;
                    ui.post(new Runnable() {
                        public void run() {
                            emit(w);
                        }
                    });
                } catch (Throwable ignored) {
                    // Нет сети или сервис молчит — остаётся прошлое значение.
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    private void emit(Weather w) {
        if (listener != null) listener.onWeather(w);
    }

    private Weather read() {
        if (!prefs.contains("ts")) return null;
        return new Weather(prefs.getString("city", ""), prefs.getString("lat", null),
                prefs.getString("lon", null), prefs.getInt("temp", Weather.NO_TEMP),
                prefs.getInt("code", -1), prefs.getLong("ts", 0L));
    }

    private void write(Weather w) {
        prefs.edit().putString("lat", w.lat).putString("lon", w.lon).putString("city", w.city)
                .putInt("temp", w.temp).putInt("code", w.code).putLong("ts", w.ts).commit();
    }
}

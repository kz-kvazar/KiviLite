package com.minihome.tv.weather;

import android.content.Context;
import android.content.SharedPreferences;

import com.minihome.tv.data.CachedRepository;
import com.minihome.tv.net.NetStatus;

/**
 * Погода с кэшем на час: сразу отдаёт последнее значение, в сеть идёт только
 * когда данные устарели или обновление попросили принудительно.
 * Потоки, срок годности и хранение — в CachedRepository, здесь только погодная часть.
 */
public final class WeatherRepository extends CachedRepository<Weather> {

    /** Узкий слушатель экрана: только погода, ничего лишнего. */
    public interface Listener {
        void onWeather(Weather weather);
    }

    private static final String PREFS = "weather";
    private static final long TTL_MS = 3600000L;

    private final WeatherSource source;

    public WeatherRepository(Context ctx, WeatherSource source, NetStatus net) {
        super(ctx, PREFS, TTL_MS, net);
        this.source = source;
    }

    public void setListener(final Listener l) {
        if (l == null) {
            setSink(null);
            return;
        }
        setSink(new Sink<Weather>() {
            public void onValue(Weather w) {
                l.onWeather(w);
            }
        });
    }

    @Override
    protected Weather load(SharedPreferences prefs) {
        if (!prefs.contains("ts")) return null;
        return new Weather(prefs.getString("city", ""), prefs.getString("lat", null),
                prefs.getString("lon", null), prefs.getInt("temp", Weather.NO_TEMP),
                prefs.getInt("code", -1), prefs.getLong("ts", 0L));
    }

    @Override
    protected void store(SharedPreferences prefs, Weather w) {
        prefs.edit().putString("lat", w.lat).putString("lon", w.lon).putString("city", w.city)
                .putInt("temp", w.temp).putInt("code", w.code).putLong("ts", w.ts).apply();
    }

    @Override
    protected Weather fetch(Weather previous) throws Exception {
        return source.fetch(previous);
    }

    @Override
    protected long stamp(Weather w) {
        return w.ts;
    }
}

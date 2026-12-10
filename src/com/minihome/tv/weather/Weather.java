package com.minihome.tv.weather;

/**
 * Погода в шапке: температура, код состояния open-meteo и координаты,
 * для которых получены данные. Модель без поведения.
 */
public final class Weather {

    /** Значение «данных ещё нет»: температура не показывается. */
    public static final int NO_TEMP = 999;

    public final String city;
    public final String lat;
    public final String lon;
    public final int temp;
    public final int code;
    public final long ts;

    public Weather(String city, String lat, String lon, int temp, int code, long ts) {
        this.city = city;
        this.lat = lat;
        this.lon = lon;
        this.temp = temp;
        this.code = code;
        this.ts = ts;
    }

    public boolean hasData() {
        return temp != NO_TEMP;
    }
}

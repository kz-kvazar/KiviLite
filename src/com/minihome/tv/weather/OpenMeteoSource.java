package com.minihome.tv.weather;

import com.minihome.tv.net.HttpClient;

import org.json.JSONObject;

/**
 * Погода с open-meteo: координаты один раз берём у ipwho.is и запоминаем.
 * Разбор ответов — через встроенный org.json.JSONObject, транспорт внедряется извне (принцип D).
 */
public final class OpenMeteoSource implements WeatherSource {

    private final HttpClient http;

    public OpenMeteoSource(HttpClient http) {
        this.http = http;
    }

    @Override
    public Weather fetch(Weather previous) throws Exception {
        String lat = previous == null ? null : previous.lat;
        String lon = previous == null ? null : previous.lon;
        String city = previous == null ? null : previous.city;
        if (lat == null || lon == null) {
            JSONObject geo = new JSONObject(http.get("https://ipwho.is/"));
            if (!geo.has("latitude") || !geo.has("longitude")) return null;
            lat = String.valueOf(geo.getDouble("latitude"));
            lon = String.valueOf(geo.getDouble("longitude"));
            city = geo.optString("city", "");
        }
        String raw = http.get("https://api.open-meteo.com/v1/forecast?latitude=" + lat
                + "&longitude=" + lon + "&current=temperature_2m,weather_code");
        JSONObject root = new JSONObject(raw);
        JSONObject cur = root.optJSONObject("current");
        if (cur == null || !cur.has("temperature_2m")) return null;
        int temp = (int) Math.round(cur.getDouble("temperature_2m"));
        int code = cur.optInt("weather_code", -1);
        return new Weather(city == null ? "" : city, lat, lon, temp, code, System.currentTimeMillis());
    }
}

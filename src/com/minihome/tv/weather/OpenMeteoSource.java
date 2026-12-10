package com.minihome.tv.weather;

import com.minihome.tv.net.Http;

/**
 * Погода с open-meteo: координаты один раз берём у ipwho.is и запоминаем.
 * Один короткий запрос на обновление, без служб и опроса в фоне.
 */
public final class OpenMeteoSource implements WeatherSource {

    @Override
    public Weather fetch(Weather previous) throws Exception {
        String lat = previous == null ? null : previous.lat;
        String lon = previous == null ? null : previous.lon;
        String city = previous == null ? null : previous.city;
        if (lat == null || lon == null) {
            String geo = Http.get("https://ipwho.is/");
            lat = Http.num(geo, "latitude");
            lon = Http.num(geo, "longitude");
            city = Http.str(geo, "city");
            if (lat == null || lon == null) return null;
        }
        String w = Http.get("https://api.open-meteo.com/v1/forecast?latitude=" + lat
                + "&longitude=" + lon + "&current=temperature_2m,weather_code");
        String t = Http.num(w, "temperature_2m");
        if (t == null) return null;
        int temp = (int) Math.round(Double.parseDouble(t));
        String cs = Http.num(w, "weather_code");
        int code = cs == null ? -1 : (int) Double.parseDouble(cs);
        return new Weather(city == null ? "" : city, lat, lon, temp, code, System.currentTimeMillis());
    }
}

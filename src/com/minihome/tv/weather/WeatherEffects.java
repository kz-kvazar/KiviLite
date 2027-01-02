package com.minihome.tv.weather;

import java.util.Calendar;

/**
 * Классификация WMO-кодов погоды open-meteo и календарных сезонных эффектов.
 * Единый источник правды для фона ({@code WeatherBackground}) и значка ({@code WeatherIcon}).
 */
public final class WeatherEffects {

    public static final int PLAIN = 0;
    public static final int SUN = 1;
    public static final int RAIN = 2;
    public static final int SNOW = 3;

    /** Снег на экране идёт ВСЕГДА с 24 декабря по 14 января, какой бы ни была погода. */
    private static final int SNOW_FROM_MONTH = Calendar.DECEMBER;
    private static final int SNOW_FROM_DAY = 24;
    private static final int SNOW_TO_MONTH = Calendar.JANUARY;
    private static final int SNOW_TO_DAY = 14;

    public static boolean isSun(int code) {
        return code >= 0 && code <= 2;
    }

    public static boolean isRain(int code) {
        return (code >= 51 && code <= 67) || (code >= 80 && code <= 82);
    }

    public static boolean isSnow(int code) {
        return (code >= 71 && code <= 77) || code == 85 || code == 86;
    }

    public static boolean isStorm(int code) {
        return code >= 95;
    }

    public static int forCode(int code) {
        if (inSnowSeason()) return SNOW;
        if (isSun(code)) return SUN;
        if (isRain(code) || isStorm(code)) return RAIN;
        if (isSnow(code)) return SNOW;
        return PLAIN;
    }

    /** Идёт ли снег по календарю: с 24 декабря по 14 января. */
    public static boolean inSnowSeason() {
        Calendar c = Calendar.getInstance();
        int m = c.get(Calendar.MONTH);
        int d = c.get(Calendar.DAY_OF_MONTH);
        return (m == SNOW_FROM_MONTH && d >= SNOW_FROM_DAY)
                || (m == SNOW_TO_MONTH && d <= SNOW_TO_DAY);
    }

    /** Новогодний фейерверк идёт весь день 1 января (00:00–23:59). */
    public static boolean isNewYearDay() {
        Calendar c = Calendar.getInstance();
        return c.get(Calendar.MONTH) == Calendar.JANUARY
                && c.get(Calendar.DAY_OF_MONTH) == 1;
    }

    private WeatherEffects() {
    }
}

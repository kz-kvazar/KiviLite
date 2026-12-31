package com.minihome.tv.weather;

/**
 * Какое движение рисует фон по коду погоды open-meteo.
 * Туман приравнен к пасмурному, гроза — к дождю. Солнце — 0..2, пасмурно — 3,
 * туман — 45 и 48, дождь — 51..67 и 80..82, снег — 71..77 и 85..86.
 */
public final class WeatherEffects {

    public static final int PLAIN = 0;
    public static final int SUN = 1;
    public static final int RAIN = 2;
    public static final int SNOW = 3;

    /** Снег на экране идёт ВСЕГДА с 24 декабря по 14 января, какой бы ни была погода. */
    private static final int SNOW_FROM_MONTH = 11, SNOW_FROM_DAY = 24;   // месяцы с нуля
    private static final int SNOW_TO_MONTH = 0, SNOW_TO_DAY = 14;

    public static int forCode(int code) {
        if (inSnowSeason()) return SNOW;
        if (code >= 0 && code <= 2) return SUN;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95) return RAIN;
        if ((code >= 71 && code <= 77) || (code >= 85 && code <= 86)) return SNOW;
        return PLAIN;
    }

    /** Идёт ли снег по календарю: с 24 декабря по 14 января. */
    public static boolean inSnowSeason() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int m = c.get(java.util.Calendar.MONTH), d = c.get(java.util.Calendar.DAY_OF_MONTH);
        return (m == SNOW_FROM_MONTH && d >= SNOW_FROM_DAY) || (m == SNOW_TO_MONTH && d <= SNOW_TO_DAY);
    }

    /** Новогодний фейерверк идёт весь день 1 января (00:00–23:59). */
    public static boolean isNewYearDay() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.MONTH) == java.util.Calendar.JANUARY
                && c.get(java.util.Calendar.DAY_OF_MONTH) == 1;
    }

    private WeatherEffects() {
    }
}

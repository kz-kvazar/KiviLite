package com.minihome.tv.net;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Транспорт для внешних данных: короткий GET с жёсткими таймаутами и разбор
 * маленьких JSON-ответов. Шаблоны регулярных выражений собираются один раз на ключ.
 */
public final class Http {

    private static final java.util.HashMap<String, java.util.regex.Pattern> CACHE =
            new java.util.HashMap<String, java.util.regex.Pattern>();

    /** Короткий запрос: ответ маленький, соединение сразу закрываем. */
    public static String get(String url) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setRequestProperty("User-Agent", "MiniHome/1.0");
        try {
            java.io.InputStream in = c.getInputStream();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static String num(String json, String key) {
        if (json == null) return null;
        java.util.regex.Matcher m = number(key).matcher(json);
        return m.find() ? m.group(1) : null;
    }

    public static String str(String json, String key) {
        if (json == null) return null;
        java.util.regex.Matcher m = text(key).matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static java.util.regex.Pattern number(String key) {
        java.util.regex.Pattern p = CACHE.get(key);
        if (p == null) {
            p = java.util.regex.Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
            CACHE.put(key, p);
        }
        return p;
    }

    private static java.util.regex.Pattern text(String key) {
        java.util.regex.Pattern p = CACHE.get("s:" + key);
        if (p == null) {
            p = java.util.regex.Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"");
            CACHE.put("s:" + key, p);
        }
        return p;
    }

    private Http() {
    }
}

package com.minihome.tv.net;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Транспорт для внешних данных: короткий GET с жёсткими таймаутами и разбор
 * маленьких JSON-ответов. Шаблоны регулярных выражений кэшируются один раз на ключ.
 */
public final class Http {

    private static final ConcurrentHashMap<String, Pattern> CACHE =
            new ConcurrentHashMap<String, Pattern>();

    public static String get(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setRequestProperty("User-Agent", "MiniHome/1.0");
        try {
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream(1024);
                byte[] buf = new byte[1024];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return new String(bo.toByteArray(), "UTF-8");
            }
        } finally {
            c.disconnect();
        }
    }

    public static String num(String json, String key) {
        if (json == null) return null;
        Matcher m = number(key).matcher(json);
        return m.find() ? m.group(1) : null;
    }

    /** Найти числовое поле key внутри секции section (например, "bitcoin" -> "usd"). */
    public static String numIn(String json, String section, String key) {
        if (json == null) return null;
        int idx = json.indexOf("\"" + section + "\"");
        return idx < 0 ? null : num(json.substring(idx), key);
    }

    public static String str(String json, String key) {
        if (json == null) return null;
        Matcher m = text(key).matcher(json);
        return m.find() ? m.group(1) : null;
    }

    private static Pattern number(String key) {
        Pattern p = CACHE.get(key);
        if (p == null) {
            Pattern fresh = Pattern.compile("\"" + key + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
            Pattern prev = CACHE.putIfAbsent(key, fresh);
            p = prev != null ? prev : fresh;
        }
        return p;
    }

    private static Pattern text(String key) {
        String ck = "s:" + key;
        Pattern p = CACHE.get(ck);
        if (p == null) {
            Pattern fresh = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"");
            Pattern prev = CACHE.putIfAbsent(ck, fresh);
            p = prev != null ? prev : fresh;
        }
        return p;
    }

    private Http() {
    }
}

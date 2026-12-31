package com.minihome.tv.net;

import android.net.TrafficStats;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Лёгкий HTTPS GET-транспорт с жёсткими таймаутами (5 с) и тегированием сокетов TrafficStats.
 * Только сеть; разбор JSON выполняется потребителями через встроенный org.json (принцип S).
 */
public final class Http implements HttpClient {

    private static final int TRAFFIC_TAG = 0x4B4C0001;

    @Override
    public String get(String url) throws Exception {
        TrafficStats.setThreadStatsTag(TRAFFIC_TAG);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setRequestProperty("User-Agent", "MiniHome/2.0");
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream(4096);
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                return new String(bo.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            if (c != null) c.disconnect();
            TrafficStats.clearThreadStatsTag();
        }
    }
}

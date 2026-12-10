package com.minihome.tv.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

/**
 * Реализация состояния сети для Android TV. Кабель проверяем первым:
 * при включённом Wi-Fi вставленный шнур раньше не менял значок.
 */
public final class AndroidNetStatus implements NetStatus {

    private final Context ctx;

    public AndroidNetStatus(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    @Override
    public int kind() {
        if (ethUp()) return ETHERNET;
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo wi = cm == null ? null : cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            if (wi != null && wi.isConnected()) return WIFI;
        } catch (Throwable ignored) {
        }
        return NONE;
    }

    @Override
    public boolean online() {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Кабель: сначала несущая (шнур воткнут, адрес ещё не пришёл),
     * потом адрес на интерфейсе eth*.
     */
    private boolean ethUp() {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.FileReader("/sys/class/net/eth0/carrier"));
            String c = r.readLine();
            r.close();
            if (c != null && "1".equals(c.trim())) return true;
        } catch (Throwable ignored) {
        }
        try {
            java.util.Enumeration<java.net.NetworkInterface> e =
                    java.net.NetworkInterface.getNetworkInterfaces();
            while (e.hasMoreElements()) {
                java.net.NetworkInterface ni = e.nextElement();
                if (!ni.getName().startsWith("eth")) continue;
                java.util.Enumeration<java.net.InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    if (as.nextElement() instanceof java.net.Inet4Address) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}

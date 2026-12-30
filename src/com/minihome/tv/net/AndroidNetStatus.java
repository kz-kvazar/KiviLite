package com.minihome.tv.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import java.io.BufferedReader;
import java.io.FileReader;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * Состояние сети для Android TV: кабель проверяем первым, затем Wi-Fi.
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

    private static boolean ethUp() {
        try (BufferedReader r = new BufferedReader(new FileReader("/sys/class/net/eth0/carrier"))) {
            String c = r.readLine();
            if (c != null && "1".equals(c.trim())) return true;
        } catch (Throwable ignored) {
        }
        try {
            Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
            while (e != null && e.hasMoreElements()) {
                NetworkInterface ni = e.nextElement();
                if (!ni.getName().startsWith("eth")) continue;
                Enumeration<InetAddress> as = ni.getInetAddresses();
                while (as.hasMoreElements()) {
                    if (as.nextElement() instanceof Inet4Address) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}

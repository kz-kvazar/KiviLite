package com.minihome.tv.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.FileInputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * Состояние сети для Android TV (API 21+): кабель проверяем первым, затем Wi-Fi.
 * Использует современные NetworkCapabilities и ConnectivityManager.NetworkCallback
 * без устаревших NetworkInfo / CONNECTIVITY_ACTION.
 */
public final class AndroidNetStatus implements NetStatus {

    private final ConnectivityManager cm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ConnectivityManager.NetworkCallback callback;
    private volatile Listener listener;

    private final Runnable notifyTask = new Runnable() {
        public void run() {
            Listener l = listener;
            if (l != null) l.onNetChanged();
        }
    };

    public AndroidNetStatus(Context ctx) {
        ConnectivityManager mgr = null;
        try {
            mgr = (ConnectivityManager) ctx.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        } catch (Throwable ignored) {
        }
        this.cm = mgr;
    }

    @Override
    public int kind() {
        if (ethUp()) return ETHERNET;
        if (cm == null) return NONE;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return ETHERNET;
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return WIFI;
                }
            }
            Network[] nets = cm.getAllNetworks();
            if (nets != null) {
                boolean hasWifi = false;
                for (int i = 0; i < nets.length; i++) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(nets[i]);
                    if (nc == null || !nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return ETHERNET;
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) hasWifi = true;
                }
                if (hasWifi) return WIFI;
            }
        } catch (Throwable ignored) {
        }
        return NONE;
    }

    @Override
    public boolean online() {
        if (ethUp()) return true;
        if (cm == null) return false;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true;
                }
            }
            Network[] nets = cm.getAllNetworks();
            if (nets != null) {
                for (int i = 0; i < nets.length; i++) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(nets[i]);
                    if (nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public void startListening(Listener l) {
        stopListening();
        listener = l;
        if (cm == null || l == null) return;
        try {
            NetworkRequest req = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            callback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    postNotify();
                }

                @Override
                public void onLost(Network network) {
                    postNotify();
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                    postNotify();
                }
            };
            cm.registerNetworkCallback(req, callback);
        } catch (Throwable ignored) {
            callback = null;
        }
    }

    @Override
    public void stopListening() {
        listener = null;
        main.removeCallbacks(notifyTask);
        ConnectivityManager.NetworkCallback cb = callback;
        callback = null;
        if (cb != null && cm != null) {
            try { cm.unregisterNetworkCallback(cb); } catch (Throwable ignored) {}
        }
    }

    private void postNotify() {
        main.removeCallbacks(notifyTask);
        main.post(notifyTask);
    }

    private static boolean ethUp() {
        try (FileInputStream in = new FileInputStream("/sys/class/net/eth0/carrier")) {
            if (in.read() == '1') return true;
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

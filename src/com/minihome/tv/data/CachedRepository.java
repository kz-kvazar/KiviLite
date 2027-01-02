package com.minihome.tv.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.minihome.tv.net.NetStatus;

import com.minihome.tv.core.Threads;

import java.util.concurrent.ExecutorService;

/**
 * Общая основа для кешируемых данных из сети (погода, курсы).
 * Хранит последнее значение в SharedPreferences, обновляет через общий пул потоков
 * не чаще срока годности и возвращает результат на главный поток UI.
 */
public abstract class CachedRepository<T> {

    public interface Sink<T> {
        void onValue(T value);
    }

    private static final ExecutorService IO = Threads.pool(2, 30L, Thread.MIN_PRIORITY + 1, "repo-io");

    private final SharedPreferences prefs;
    private final long ttlMs;
    private final NetStatus net;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean loading;
    private volatile T current;
    private volatile Sink<T> sink;

    protected CachedRepository(Context ctx, String prefsName, long ttlMs, NetStatus net) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(prefsName, Context.MODE_PRIVATE);
        this.ttlMs = ttlMs;
        this.net = net;
        this.current = load(prefs);
    }

    protected void setSink(Sink<T> sink) {
        this.sink = sink;
    }

    public final T current() {
        return current;
    }

    public final void refresh(boolean force) {
        if (loading) return;
        T cur = current;
        long age = System.currentTimeMillis() - (cur == null ? 0L : stamp(cur));
        // age >= 0 защищает от «вечно свежего» кэша при переводе часов ТВ назад (до NTP-синхронизации).
        if (!force && cur != null && age >= 0L && age < ttlMs) return;
        if (!net.online()) return;
        loading = true;
        final T prev = cur;
        IO.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final T fresh = fetch(prev);
                    if (fresh != null) {
                        store(prefs, fresh);
                        current = fresh;
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                Sink<T> s = sink;
                                if (s != null) s.onValue(fresh);
                            }
                        });
                    }
                } catch (Throwable ignored) {
                } finally {
                    loading = false;
                }
            }
        });
    }

    protected abstract T load(SharedPreferences prefs);

    protected abstract void store(SharedPreferences prefs, T value);

    protected abstract T fetch(T previous) throws Exception;

    protected abstract long stamp(T value);
}

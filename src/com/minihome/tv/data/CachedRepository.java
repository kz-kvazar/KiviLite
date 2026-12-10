package com.minihome.tv.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.minihome.tv.net.NetStatus;

/**
 * Общая основа хранилищ с кэшем: последнее известное значение отдаётся сразу,
 * в сеть идём только если данные устарели, обновление попросили принудительно
 * или подключения нет. Наследник описывает только своё: как прочитать кэш,
 * как его записать, как сходить за свежим значением и где у значения метка времени.
 *
 * Потоки и срок годности живут здесь — наследники про них не думают.
 */
public abstract class CachedRepository<T> {

    /** Куда отдавать значение — экран подписывается своим узким слушателем. */
    public interface Sink<T> {
        void onValue(T value);
    }

    private final SharedPreferences prefs;
    private final NetStatus net;
    private final long ttlMs;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private Sink<T> sink;
    private volatile T current;
    private volatile boolean busy;

    protected CachedRepository(Context ctx, String prefsName, long ttlMs, NetStatus net) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(prefsName, Context.MODE_PRIVATE);
        this.ttlMs = ttlMs;
        this.net = net;
        this.current = load(prefs);
    }

    public void setSink(Sink<T> s) {
        sink = s;
    }

    public T current() {
        return current;
    }

    /**
     * Показать последнее значение и, если оно устарело, сходить за новым.
     * Сеть — только при наличии подключения; повторный запрос не запускается,
     * пока идёт предыдущий.
     */
    public void refresh(boolean force) {
        T shown = current;
        deliver(shown);
        long age = System.currentTimeMillis() - (shown == null ? 0L : stamp(shown));
        if ((!force && age < ttlMs) || busy || !net.online()) return;
        busy = true;
        final T previous = shown;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    final T value = fetch(previous);
                    if (value == null) return;
                    store(prefs, value);
                    current = value;
                    ui.post(new Runnable() {
                        public void run() {
                            deliver(value);
                        }
                    });
                } catch (Throwable ignored) {
                    // Нет сети или сервис молчит — остаётся прошлое значение.
                } finally {
                    busy = false;
                }
            }
        }, "cached-fetch");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private void deliver(T v) {
        Sink<T> s = sink;
        if (s != null) s.onValue(v);
    }

    /** Прочитать значение из кэша (null — кэша ещё нет). */
    protected abstract T load(SharedPreferences p);

    /** Записать значение в кэш. */
    protected abstract void store(SharedPreferences p, T v);

    /** Сходить за свежим значением; previous — прошлое значение или null. */
    protected abstract T fetch(T previous) throws Exception;

    /** Метка времени значения — по ней считается срок годности. */
    protected abstract long stamp(T v);
}

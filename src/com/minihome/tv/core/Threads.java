package com.minihome.tv.core;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Компактные фоновые пулы с автоматическим завершением простаивающих потоков
 * ({@code allowCoreThreadTimeOut(true)}), чтобы в покое лаунчер держал 0 фоновых потоков.
 */
public final class Threads {

    private Threads() {
    }

    public static ExecutorService pool(int maxThreads, long keepAliveSec, final int priority, final String prefix) {
        final AtomicInteger seq = new AtomicInteger();
        ThreadPoolExecutor exec = new ThreadPoolExecutor(
                maxThreads, maxThreads, keepAliveSec, TimeUnit.SECONDS,
                new LinkedBlockingQueue<Runnable>(),
                new ThreadFactory() {
                    @Override
                    public Thread newThread(Runnable r) {
                        String name = maxThreads > 1 ? prefix + "-" + seq.incrementAndGet() : prefix;
                        Thread t = new Thread(r, name);
                        t.setDaemon(true);
                        if (priority != Thread.NORM_PRIORITY) t.setPriority(priority);
                        return t;
                    }
                });
        exec.allowCoreThreadTimeOut(true);
        return exec;
    }
}

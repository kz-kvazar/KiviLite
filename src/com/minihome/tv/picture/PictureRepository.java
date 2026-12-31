package com.minihome.tv.picture;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Модель панели изображения (MVC Model / SRP): кэш в SharedPreferences, чтение и запись
 * параметров через MStar ContentProvider и Reflection к TvManager / PictureManager / TvPictureManager.
 * Все обращения к базе и вендорскому API сериализованы на одном фоновом потоке
 * (без блокировки UI-потока и без гонок).
 */
public final class PictureRepository {

    public interface Callback {
        void onValuesLoaded(int[] values);
    }

    public static final int COUNT = 6;

    private static final String PREFS = "picpanel";
    private static final int[] DEFAULTS = {80, 50, 50, 50, 50, 50};
    private static final String[] COLUMN = {
            "u8Backlight", "u8Brightness", "u8Contrast",
            "u8Saturation", "u8Sharpness", "u8Hue"
    };
    /** Дополнительный вызов вендорского API, чтобы телевизор применил значение сразу. */
    private static final String[] NUDGE = {
            null, "setPictureModeBrightness", "setPictureModeContrast",
            "setPictureModeColor", "setPictureModeSharpness", "setPictureModeTint"
    };
    private static final String AUTHORITY = "content://mstar.tv.usersetting/picmode_setting";

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "picpanel-io");
            t.setDaemon(true);
            return t;
        }
    });

    private final Context app;
    private final SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final int[] values = new int[COUNT];
    private final Object lock = new Object();
    private int dirtyMask;
    private boolean flushScheduled;

    private Object pm;
    private int srcType = 1;
    private int modeType = 0;
    private volatile boolean touched;
    private volatile boolean loading;

    private final Runnable flushTask = new Runnable() {
        public void run() {
            try { Thread.sleep(80L); } catch (InterruptedException ignored) {}
            while (true) {
                int mask;
                int[] snap = new int[COUNT];
                synchronized (lock) {
                    mask = dirtyMask;
                    if (mask == 0) {
                        flushScheduled = false;
                        return;
                    }
                    dirtyMask = 0;
                    System.arraycopy(values, 0, snap, 0, COUNT);
                }
                for (int i = 0; i < COUNT; i++) {
                    if ((mask & (1 << i)) != 0) applyHardware(i, snap[i]);
                }
            }
        }
    };

    public PictureRepository(Context ctx) {
        this.app = ctx.getApplicationContext();
        this.prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        loadCached();
    }

    public int[] snapshotValues() {
        synchronized (lock) {
            return Arrays.copyOf(values, COUNT);
        }
    }

    /** Изменяет значение немедленно в кэше и сворачивает частые нажатия в один фоновой вызов. */
    public int step(final int idx, int delta) {
        final int v;
        boolean needSchedule = false;
        synchronized (lock) {
            v = Math.max(0, Math.min(100, values[idx] + delta));
            if (v == values[idx]) return v;
            touched = true;
            values[idx] = v;
            dirtyMask |= (1 << idx);
            if (!flushScheduled) {
                flushScheduled = true;
                needSchedule = true;
            }
        }
        saveCached();
        if (needSchedule) EXEC.execute(flushTask);
        return v;
    }

    /** Асинхронно читает актуальные значения из MStar-базы и передаёт их в UI. */
    public void refreshAsync(final Callback cb) {
        if (loading) return;
        loading = true;
        EXEC.execute(new Runnable() {
            public void run() {
                final StringBuilder report = new StringBuilder(256);
                final int[] fresh;
                try {
                    findManager(report);
                    fresh = readValues(report);
                } catch (Throwable t) {
                    report.append("ошибка чтения: ").append(t).append('\n');
                    writeLog(report.toString());
                    loading = false;
                    return;
                }
                writeLog(report.toString());
                ui.post(new Runnable() {
                    public void run() {
                        if (!touched) {
                            System.arraycopy(fresh, 0, values, 0, COUNT);
                            if (cb != null) cb.onValuesLoaded(Arrays.copyOf(values, COUNT));
                        }
                        saveCached();
                        loading = false;
                    }
                });
            }
        });
    }

    private void loadCached() {
        try {
            for (int i = 0; i < COUNT; i++) values[i] = prefs.getInt(COLUMN[i], DEFAULTS[i]);
            srcType = prefs.getInt("srcType", srcType);
            modeType = prefs.getInt("modeType", modeType);
        } catch (Throwable ignored) {
            System.arraycopy(DEFAULTS, 0, values, 0, COUNT);
        }
    }

    private void saveCached() {
        try {
            SharedPreferences.Editor ed = prefs.edit();
            for (int i = 0; i < COUNT; i++) ed.putInt(COLUMN[i], values[i]);
            ed.putInt("srcType", srcType);
            ed.putInt("modeType", modeType);
            ed.apply();
        } catch (Throwable ignored) {
        }
    }

    private void findManager(StringBuilder log) {
        try {
            Class<?> tm = Class.forName("com.mstar.android.tvapi.common.TvManager");
            Object tv = tm.getMethod("getInstance").invoke(null);
            pm = tm.getMethod("getPictureManager").invoke(tv);
            log.append("менеджер: ").append(pm == null ? "нет" : "есть").append('\n');
        } catch (Throwable t) {
            pm = null;
            log.append("менеджер: ошибка ").append(t).append('\n');
        }
    }

    private int[] readValues(StringBuilder log) {
        resolveContext(log);
        int[] out = Arrays.copyOf(values, COUNT);
        Cursor c = null;
        try {
            c = app.getContentResolver().query(Uri.parse(AUTHORITY), null,
                    "InputSrcType=? AND PictureModeType=?",
                    new String[]{String.valueOf(srcType), String.valueOf(modeType)}, null);
            if (c == null || !c.moveToFirst()) {
                if (c != null) c.close();
                c = app.getContentResolver().query(Uri.parse(AUTHORITY), null, null, null, null);
                if (c != null && c.moveToFirst()) {
                    srcType = c.getInt(c.getColumnIndex("InputSrcType"));
                    modeType = c.getInt(c.getColumnIndex("PictureModeType"));
                    log.append("первая строка: источник=").append(srcType)
                            .append(" режим=").append(modeType).append('\n');
                }
            }
            if (c != null && c.getCount() > 0 && c.getPosition() >= 0) {
                for (int i = 0; i < COUNT; i++) {
                    int ci = c.getColumnIndex(COLUMN[i]);
                    if (ci >= 0) out[i] = c.getInt(ci);
                }
                log.append("прочитано: подсветка=").append(out[0]).append(" яркость=").append(out[1])
                        .append(" контрастность=").append(out[2]).append(" насыщенность=").append(out[3])
                        .append(" резкость=").append(out[4]).append(" оттенок=").append(out[5]).append('\n');
            }
        } catch (Throwable t) {
            log.append("чтение базы: ошибка ").append(t).append('\n');
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
        return out;
    }

    private void resolveContext(StringBuilder log) {
        try {
            Class<?> tm = Class.forName("com.mstar.android.tvapi.common.TvManager");
            Object tv = tm.getMethod("getInstance").invoke(null);
            Object src = tm.getMethod("getCurrentInputSource").invoke(tv);
            if (src instanceof Enum<?>) srcType = ((Enum<?>) src).ordinal();
        } catch (Throwable ignored) {
        }
        try {
            Class<?> c = Class.forName("com.mstar.android.tv.TvPictureManager");
            Object m = c.getMethod("getInstance").invoke(null);
            Object mode = c.getMethod("getPictureMode").invoke(m);
            if (mode instanceof Integer) modeType = (Integer) mode;
        } catch (Throwable ignored) {
        }
        log.append("источник=").append(srcType).append(" режим=").append(modeType).append('\n');
    }

    private void applyHardware(int idx, int val) {
        try {
            ContentValues cv = new ContentValues();
            cv.put(COLUMN[idx], val);
            app.getContentResolver().update(Uri.parse(AUTHORITY), cv,
                    "InputSrcType=? AND PictureModeType=?",
                    new String[]{String.valueOf(srcType), String.valueOf(modeType)});
        } catch (Throwable t) {
            writeLog("запись " + COLUMN[idx] + ": ошибка " + t + "\n");
        }
        nudge(idx, val);
    }

    private void nudge(int idx, int val) {
        if (pm == null) return;
        try {
            if (idx == 0) {
                Class<?> c = Class.forName("com.mstar.android.tv.TvPictureManager");
                Object m = c.getMethod("getInstance").invoke(null);
                c.getMethod("setBacklight", int.class).invoke(m, val);
            } else {
                pm.getClass().getMethod(NUDGE[idx], short.class).invoke(pm, (short) val);
            }
        } catch (Throwable ignored) {
        }
    }

    private void writeLog(String text) {
        File f = new File(app.getFilesDir(), "picpanel.txt");
        try (FileOutputStream out = new FileOutputStream(f, false)) {
            out.write(text.getBytes("UTF-8"));
        } catch (Throwable ignored) {
        }
    }
}

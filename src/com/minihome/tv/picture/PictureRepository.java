package com.minihome.tv.picture;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.minihome.tv.core.Threads;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;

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

    private static final ExecutorService EXEC = Threads.pool(1, 30L, Thread.NORM_PRIORITY, "picpanel-io");

    private final Context app;
    private final SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final int[] values = new int[COUNT];
    private final Object lock = new Object();
    private int dirtyMask;
    private boolean flushScheduled;

    private Object pm;
    private Object tvPm;
    private final Method[] nudgeMethods = new Method[COUNT];
    private volatile int srcType = 1;
    private volatile int modeType = 0;
    private volatile boolean touched;
    private volatile boolean loading;

    private final Runnable flushTask = new Runnable() {
        @Override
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
                saveCached();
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
        if (needSchedule) EXEC.execute(flushTask);
        return v;
    }

    /** Асинхронно читает актуальные значения из MStar-базы и передаёт их в UI. */
    public void refreshAsync(final Callback cb) {
        if (loading) return;
        loading = true;
        EXEC.execute(new Runnable() {
            @Override
            public void run() {
                final int[] fresh;
                try {
                    findManager();
                    fresh = readValues();
                } catch (Throwable ignored) {
                    loading = false;
                    return;
                }
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        int[] snapshot = null;
                        synchronized (lock) {
                            if (!touched) {
                                System.arraycopy(fresh, 0, values, 0, COUNT);
                                snapshot = Arrays.copyOf(values, COUNT);
                            }
                        }
                        if (snapshot != null && cb != null) cb.onValuesLoaded(snapshot);
                        saveCached();
                        loading = false;
                    }
                });
            }
        });
    }

    private void loadCached() {
        synchronized (lock) {
            try {
                for (int i = 0; i < COUNT; i++) values[i] = prefs.getInt(COLUMN[i], DEFAULTS[i]);
                srcType = prefs.getInt("srcType", srcType);
                modeType = prefs.getInt("modeType", modeType);
            } catch (Throwable ignored) {
                System.arraycopy(DEFAULTS, 0, values, 0, COUNT);
            }
        }
    }

    private void saveCached() {
        int[] snap = snapshotValues();
        try {
            SharedPreferences.Editor ed = prefs.edit();
            for (int i = 0; i < COUNT; i++) ed.putInt(COLUMN[i], snap[i]);
            ed.putInt("srcType", srcType);
            ed.putInt("modeType", modeType);
            ed.apply();
        } catch (Throwable ignored) {
        }
    }

    private void findManager() {
        try {
            Class<?> tm = Class.forName("com.mstar.android.tvapi.common.TvManager");
            Object tv = tm.getMethod("getInstance").invoke(null);
            pm = tm.getMethod("getPictureManager").invoke(tv);
        } catch (Throwable ignored) {
            pm = null;
        }
    }

    private int[] readValues() {
        resolveContext();
        int[] out = snapshotValues();
        Cursor c = null;
        try {
            c = app.getContentResolver().query(Uri.parse(AUTHORITY), null,
                    "InputSrcType=? AND PictureModeType=?",
                    new String[]{String.valueOf(srcType), String.valueOf(modeType)}, null);
            if (c == null || !c.moveToFirst()) {
                if (c != null) c.close();
                c = app.getContentResolver().query(Uri.parse(AUTHORITY), null, null, null, null);
                if (c != null && c.moveToFirst()) {
                    int sCol = c.getColumnIndex("InputSrcType");
                    int mCol = c.getColumnIndex("PictureModeType");
                    if (sCol >= 0) srcType = c.getInt(sCol);
                    if (mCol >= 0) modeType = c.getInt(mCol);
                }
            }
            if (c != null && c.getCount() > 0 && c.getPosition() >= 0) {
                for (int i = 0; i < COUNT; i++) {
                    int ci = c.getColumnIndex(COLUMN[i]);
                    if (ci >= 0) out[i] = c.getInt(ci);
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
        return out;
    }

    private void resolveContext() {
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
    }

    private void applyHardware(int idx, int val) {
        try {
            ContentValues cv = new ContentValues();
            cv.put(COLUMN[idx], val);
            app.getContentResolver().update(Uri.parse(AUTHORITY), cv,
                    "InputSrcType=? AND PictureModeType=?",
                    new String[]{String.valueOf(srcType), String.valueOf(modeType)});
        } catch (Throwable ignored) {
        }
        nudge(idx, val);
    }

    private void nudge(int idx, int val) {
        try {
            if (idx == 0) {
                // Подсветка идёт через TvPictureManager и не зависит от PictureManager (pm).
                if (tvPm == null) {
                    Class<?> c = Class.forName("com.mstar.android.tv.TvPictureManager");
                    tvPm = c.getMethod("getInstance").invoke(null);
                    nudgeMethods[0] = c.getMethod("setBacklight", int.class);
                }
                if (tvPm != null && nudgeMethods[0] != null) {
                    nudgeMethods[0].invoke(tvPm, val);
                }
            } else if (pm != null) {
                Method m = nudgeMethods[idx];
                if (m == null) {
                    m = pm.getClass().getMethod(NUDGE[idx], short.class);
                    nudgeMethods[idx] = m;
                }
                m.invoke(pm, (short) val);
            }
        } catch (Throwable ignored) {
        }
    }
}

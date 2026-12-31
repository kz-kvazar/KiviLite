package com.minihome.tv.data;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.minihome.tv.model.AppEntry;

import java.util.Collection;
import java.util.HashMap;

/**
 * Кэш значков приложений поверх PackageManager.
 * Слишком крупные растровые иконки (256–512 px) уменьшает до целевого размера ячейки,
 * экономя RAM и текстурный атлас GPU Mali-450.
 */
public final class AppIconCache implements IconCache {

    private final PackageManager pm;
    private final Resources res;
    private final int maxPx;
    private final HashMap<String, Drawable> icons = new HashMap<String, Drawable>(32);

    public AppIconCache(Context ctx, int targetPx) {
        Context app = ctx.getApplicationContext();
        this.pm = app.getPackageManager();
        this.res = app.getResources();
        this.maxPx = targetPx > 0 ? targetPx : 0;
    }

    @Override
    public Drawable iconOf(AppEntry entry) {
        Drawable d = icons.get(entry.pkg);
        if (d == null) {
            d = shrinkIfHuge(entry.info.loadIcon(pm));
            icons.put(entry.pkg, d);
        }
        return d;
    }

    private Drawable shrinkIfHuge(Drawable d) {
        if (maxPx <= 0 || !(d instanceof BitmapDrawable)) return d;
        Bitmap src = ((BitmapDrawable) d).getBitmap();
        if (src == null || src.isRecycled()) return d;
        int w = src.getWidth(), h = src.getHeight();
        int threshold = maxPx + (maxPx >> 2);
        if (w <= threshold && h <= threshold) return d;
        int nw, nh;
        if (w >= h) {
            nw = maxPx;
            nh = Math.max(1, Math.round(h * (maxPx / (float) w)));
        } else {
            nh = maxPx;
            nw = Math.max(1, Math.round(w * (maxPx / (float) h)));
        }
        try {
            Bitmap scaled = Bitmap.createScaledBitmap(src, nw, nh, true);
            return new BitmapDrawable(res, scaled);
        } catch (Throwable ignored) {
            return d;
        }
    }

    @Override
    public void retain(Collection<String> present) {
        icons.keySet().retainAll(present);
    }

    @Override
    public void invalidate(String pkg) {
        if (pkg == null) icons.clear();
        else icons.remove(pkg);
    }

    @Override
    public void clear() {
        icons.clear();
    }
}

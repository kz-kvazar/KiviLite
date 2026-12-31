package com.minihome.tv.data;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

import com.minihome.tv.model.AppEntry;

import java.util.Collection;
import java.util.HashMap;

/**
 * Кэш значков приложений поверх PackageManager.
 */
public final class AppIconCache implements IconCache {

    private final PackageManager pm;
    private final HashMap<String, Drawable> icons = new HashMap<String, Drawable>();

    public AppIconCache(Context ctx) {
        this.pm = ctx.getApplicationContext().getPackageManager();
    }

    @Override
    public Drawable iconOf(AppEntry entry) {
        Drawable d = icons.get(entry.pkg);
        if (d == null) {
            d = entry.info.loadIcon(pm);
            icons.put(entry.pkg, d);
        }
        return d;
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

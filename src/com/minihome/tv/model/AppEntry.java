package com.minihome.tv.model;

import android.content.pm.ResolveInfo;

/**
 * Одно приложение на главном экране: пакет, подпись, запись системы для запуска и значка,
 * а также признак Android TV активности ({@code CATEGORY_LEANBACK_LAUNCHER}).
 * Модель только хранит данные — ни сети, ни настроек, ни отрисовки.
 */
public final class AppEntry {

    public final String pkg;
    public final String label;
    public final ResolveInfo info;
    public final boolean leanback;

    public AppEntry(String pkg, String label, ResolveInfo info) {
        this(pkg, label, info, false);
    }

    public AppEntry(String pkg, String label, ResolveInfo info, boolean leanback) {
        this.pkg = pkg;
        this.label = label;
        this.info = info;
        this.leanback = leanback;
    }

    @Override
    public String toString() {
        return pkg;
    }
}

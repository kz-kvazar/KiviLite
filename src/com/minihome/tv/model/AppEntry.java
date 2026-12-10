package com.minihome.tv.model;

import android.content.pm.ResolveInfo;

/**
 * Одно приложение на главном экране: пакет, подпись и запись системы для запуска и значка.
 * Модель только хранит данные — ни сети, ни настроек, ни отрисовки.
 */
public final class AppEntry {

    public final String pkg;
    public final String label;
    public final ResolveInfo info;

    public AppEntry(String pkg, String label, ResolveInfo info) {
        this.pkg = pkg;
        this.label = label;
        this.info = info;
    }

    @Override
    public String toString() {
        return pkg;
    }
}

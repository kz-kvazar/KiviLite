package com.minihome.tv.data;

import android.graphics.drawable.Drawable;

import com.minihome.tv.model.AppEntry;

import java.util.Collection;

/**
 * Узкий контракт загрузки и кэширования значков приложений.
 * Отделяет слой View (AppGridAdapter) от PackageManager (принципы S, D, MVC).
 */
public interface IconCache {

    Drawable iconOf(AppEntry entry);

    void retain(Collection<String> present);

    void clear();
}

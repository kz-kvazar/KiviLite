package com.minihome.tv.core;

import com.minihome.tv.model.AppEntry;

/**
 * Контракт запуска приложений и плиток источников ТВ.
 * Главный экран не знает про Intent-ы и вендорское переключение входа (S, D).
 */
public interface AppLauncher {

    /** Открыть приложение; null — успех, иначе текст ошибки. */
    String openApp(AppEntry app);

    /** Открыть плитку источника по индексу в Sources.TILES; null — успех, иначе текст ошибки. */
    String openTile(int index);
}

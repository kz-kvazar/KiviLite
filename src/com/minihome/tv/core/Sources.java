package com.minihome.tv.core;

/**
 * Источники верхнего ряда и служебный список пакетов.
 * Конфигурация на одном месте: добавить плитку — дописать строку в TILES.
 */
public final class Sources {

    /** Плитки: пакет, класс, цвет, подписи (русский, украинский, английский). */
    public static final String[][] TILES = {
        {"com.mstar.tv.tvplayer.ui", "com.mstar.tv.tvplayer.ui.RootActivity", "5AA9FF", "ТВ", "ТБ", "TV"},
        {"tv.fun.settings", "tv.fun.settings.inputsource.InputSourceActivity", "35C9AE", "HDMI", "HDMI", "HDMI"},
        {"tv.fun.settings", "tv.fun.settings.general.GeneralSettingsActivity", "F0B95A", "Настройки", "Налаштування", "Settings"},
        {"com.android.tv.settings", "com.android.tv.settings.MainSettings", "8CD96A", "Android", "Android", "Android"},
        {"tv.fun.settings", "tv.fun.settings.picaudio.PicAudioSettingsActivity", "E8785A", "Картинка", "Зображення", "Picture"},
        {"tv.fun.filemanager", "tv.fun.filemanager.FunFileManagerActivity", "B39BEA", "Файлы", "Файли", "Files"}
    };

    /** Телевизор открываем всегда на цифровом источнике, а не на последнем входе. */
    public static final String TV_PACKAGE = "com.mstar.tv.tvplayer.ui";

    /** Пакеты, которые в сетке приложений не показываются: они уже есть в верхнем ряду. */
    public static final String[] SKIP = {
        "com.minihome.tv", "com.kivi.launcher_v2", "tv.fun.settings",
        "tv.fun.filemanager", "com.android.tv.settings", "com.mstar.tv.tvplayer.ui",
        "com.android.providers.downloads.ui", "com.funshion.poweroffdialog"
    };

    public static String label(String[] tile) {
        return tile[3 + Texts.lang()];
    }

    private Sources() {
    }
}

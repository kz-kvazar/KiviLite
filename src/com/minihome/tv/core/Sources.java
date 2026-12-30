package com.minihome.tv.core;

/**
 * Источники верхнего ряда и служебный список пакетов.
 * Конфигурация на одном месте: добавить плитку — дописать строку в TILES.
 */
public final class Sources {

    /** Плитки: пакет, класс, цвет, подписи (русский, украинский, английский). */
    public static final String[][] TILES = {
        {"com.mstar.tv.tvplayer.ui", "com.mstar.tv.tvplayer.ui.RootActivity", "7AB8FF", "ТВ", "ТБ", "TV"},
        {"tv.fun.settings", "tv.fun.settings.inputsource.InputSourceActivity", "5AD6C0", "HDMI", "HDMI", "HDMI"},
        {"tv.fun.settings", "tv.fun.settings.general.GeneralSettingsActivity", "F5C66E", "Настройки", "Налаштування", "Settings"},
        {"com.android.tv.settings", "com.android.tv.settings.MainSettings", "94DC78", "Android", "Android", "Android"},
        {"tv.fun.settings", "tv.fun.settings.picaudio.PicAudioSettingsActivity", "F08E74", "Картинка", "Зображення", "Picture"},
        {"tv.fun.filemanager", "tv.fun.filemanager.FunFileManagerActivity", "C2AEF5", "Файлы", "Файли", "Files"}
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

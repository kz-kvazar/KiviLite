package com.minihome.tv.core;

import java.util.Locale;

/**
 * Язык интерфейса и все подписи. Язык берётся из настроек телевизора:
 * русский, украинский, английский. Ничего, кроме текста, здесь нет.
 */
public final class Texts {

    public static final String[] APPS = {"Приложения", "Застосунки", "Apps"};
    public static final String[] EDIT = {"Изменить", "Змінити", "Edit"};
    public static final String[] DONE = {"Готово", "Готово", "Done"};
    public static final String[] HINT = {
        "Выберите приложение: удалить, скрыть или вернуть на экран",
        "Виберіть програму: видалити, сховати або повернути на екран",
        "Pick an app: uninstall, hide or restore"};
    public static final String[] HIDDEN_SUFFIX = {" (скрыто)", " (приховано)", " (hidden)"};
    public static final String[] HIDDEN_CAPTION = {"Скрытые:", "Приховані:", "Hidden:"};
    public static final String[] HIDDEN_TITLE = {"Скрытые приложения", "Приховані програми", "Hidden apps"};
    public static final String[] CANCEL = {"Отмена", "Скасувати", "Cancel"};
    public static final String[] OPEN_ERROR = {
        "Не удалось открыть: ", "Не вдалося відкрити: ", "Could not open: "};

    /** Меню приложения: [0] удалить, [1] скрыть или вернуть, [2] отмена. */
    public static String[] appMenu(boolean hidden) {
        int li = lang();
        if (hidden) {
            return li == 1
                    ? new String[]{"Повернути на головний екран", "Видалити програму", "Скасувати"}
                    : li == 2
                    ? new String[]{"Restore to home screen", "Uninstall app", "Cancel"}
                    : new String[]{"Вернуть на главный экран", "Удалить приложение", "Отмена"};
        }
        return li == 1
                ? new String[]{"Видалити програму", "Сховати з головного екрана", "Скасувати"}
                : li == 2
                ? new String[]{"Uninstall app", "Hide from home screen", "Cancel"}
                : new String[]{"Удалить приложение", "Скрыть с главного экрана", "Отмена"};
    }

    /**
     * Язык интерфейса из настроек телевизора: 0 — русский, 1 — украинский,
     * 2 — английский. Английский — язык по умолчанию: любой другой язык
     * системы (немецкий, польский, китайский…) показывается по-английски.
     */
    public static int lang() {
        Locale lc = Locale.getDefault();
        String l = lc == null ? "" : lc.getLanguage();
        if (l == null) l = "";
        l = l.toLowerCase(Locale.ROOT);
        if (l.startsWith("ru")) return 0;
        if (l.startsWith("uk")) return 1;
        return 2;
    }

    /** Локаль для даты и чисел: та же, что у интерфейса, иначе английская. */
    public static Locale locale() {
        int i = lang();
        if (i == 0) return new Locale("ru", "RU");
        if (i == 1) return new Locale("uk", "UA");
        return Locale.ENGLISH;
    }

    public static String of(String[] variants) {
        return variants[lang()];
    }

    private Texts() {
    }
}

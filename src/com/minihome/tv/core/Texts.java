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

    public static int lang() {
        String l = Locale.getDefault().getLanguage();
        if (l == null) return 0;
        l = l.toLowerCase();
        if (l.startsWith("uk")) return 1;
        if (l.startsWith("en")) return 2;
        return 0;
    }

    public static String of(String[] variants) {
        return variants[lang()];
    }

    private Texts() {
    }
}

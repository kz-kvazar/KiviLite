package com.minihome.tv.core;

import java.util.Locale;

/**
 * Единый словарь локализованных строк приложения (главный экран, панель изображения и описания TalkBack).
 * Язык определяется автоматически по системным настройкам ТВ:
 * русский -> 0, украинский -> 1, любой другой -> английский (2, по умолчанию).
 */
public final class Texts {

    public static final String[] HINT = {
            "Режим управления: ОК — скрыть или вернуть   •   НАЗАД — выйти",
            "Режим керування: ОК — сховати або повернути   •   НАЗАД — вийти",
            "Manage mode: OK — hide or restore   •   BACK — exit"
    };
    public static final String[] HIDDEN_CAPTION = {"Скрытые:", "Приховані:", "Hidden:"};
    public static final String[] HIDDEN_TITLE = {"Скрытые приложения", "Приховані програми", "Hidden apps"};
    public static final String[] HIDE = {"Скрыть с главного экрана", "Сховати з головного екрану", "Hide from home screen"};
    public static final String[] SHOW = {"Вернуть на главный экран", "Повернути на головний екран", "Show on home screen"};
    public static final String[] CANCEL = {"Отмена", "Скасувати", "Cancel"};
    public static final String[] HIDDEN_SUFFIX = {" (скрыто)", " (приховано)", " (hidden)"};
    public static final String[] OPEN_FAIL = {"Не открылось: ", "Не відкрилось: ", "Could not open: "};

    // Панель изображения (PicturePanelActivity / PicturePanelView)
    public static final String[] PIC_TITLE = {"Изображение", "Зображення", "Picture"};
    public static final String[] PIC_HINT = {
            "◀ ▶ изменить   •   НАЗАД закрыть",
            "◀ ▶ змінити   •   НАЗАД закрити",
            "◀ ▶ change   •   BACK close"
    };
    public static final String[] PIC_OPEN_ROW = {
            "Режим, аспект и звук телевизора  →",
            "Режим, аспект і звук телевізора  →",
            "TV mode, aspect and sound  →"
    };
    public static final String[] PIC_DISP_ROW = {
            "Экран и разрешение телевизора  →",
            "Екран і роздільність телевізора  →",
            "TV screen and resolution  →"
    };
    private static final String[][] PIC_LABELS = {
            {"Подсветка", "Яркость", "Контрастность", "Насыщенность", "Резкость", "Оттенок"},
            {"Підсвітка", "Яскравість", "Контрастність", "Насиченість", "Різкість", "Відтінок"},
            {"Backlight", "Brightness", "Contrast", "Saturation", "Sharpness", "Hue"}
    };

    // Описания для доступности (TalkBack)
    public static final String[] DESC_RATES = {"Курсы валют", "Курси валют", "Exchange rates"};
    public static final String[] DESC_WEATHER = {"Погода", "Погода", "Weather"};
    public static final String[] DESC_NET_ETH = {"Проводная сеть", "Дротова мережа", "Ethernet"};
    public static final String[] DESC_NET_WIFI = {"Wi-Fi", "Wi-Fi", "Wi-Fi"};
    public static final String[] DESC_NET_NONE = {"Нет сети", "Немає мережі", "Offline"};

    public static int lang() {
        String code = Locale.getDefault().getLanguage();
        if ("ru".equals(code)) return 0;
        if ("uk".equals(code)) return 1;
        return 2;
    }

    public static Locale locale() {
        int li = lang();
        if (li == 0) return new Locale("ru");
        if (li == 1) return new Locale("uk");
        return Locale.ENGLISH;
    }

    public static String of(String[] table) {
        return table[lang()];
    }

    public static String[] picLabels() {
        return PIC_LABELS[lang()];
    }

    public static String[] appMenu(boolean hidden) {
        int li = lang();
        return new String[]{hidden ? SHOW[li] : HIDE[li], CANCEL[li]};
    }

    private Texts() {
    }
}

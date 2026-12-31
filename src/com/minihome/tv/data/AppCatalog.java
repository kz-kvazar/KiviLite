package com.minihome.tv.data;

import com.minihome.tv.model.AppEntry;

import java.util.List;

/**
 * Каталог приложений, которые можно показать на главном экране.
 * Экран не знает, откуда берётся список: из системы, из файла или из сети.
 */
public interface AppCatalog {

    /** Все приложения, отсортированные по имени. Скрытые и служебные не отфильтровываются — это дело вызывающего. */
    List<AppEntry> list();

    /** Сбрасывает кэшированную подпись пакета (или все подписи при pkg == null, например при смене локали). */
    void invalidate(String pkg);
}

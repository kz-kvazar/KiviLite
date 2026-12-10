package com.minihome.tv.data;

import java.util.Set;

/**
 * Скрытые приложения главного экрана. Узкий интерфейс хранилища:
 * экран умеет только спросить, скрыть и вернуть — как именно это хранится, не его дело.
 */
public interface HiddenApps {

    Set<String> all();

    boolean isHidden(String pkg);

    int size();

    void hide(String pkg);

    void show(String pkg);

    /** Убирает из хранилища пакеты, которых больше нет в системе. Возвращает true, если что-то удалено. */
    boolean retainOnly(Set<String> present);
}

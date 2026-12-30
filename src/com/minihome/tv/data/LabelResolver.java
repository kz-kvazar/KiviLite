package com.minihome.tv.data;

/**
 * Узкий контракт получения читаемого названия приложения по пакету.
 * Диалоги и экраны не зависят от PackageManager напрямую (принципы I и D).
 */
public interface LabelResolver {

    String labelOf(String pkg);
}

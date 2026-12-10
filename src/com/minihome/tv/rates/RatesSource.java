package com.minihome.tv.rates;

/**
 * Откуда берутся курсы. Репозиторий зависит только от этого интерфейса.
 */
public interface RatesSource {

    /** Свежие курсы или null, если получить их не удалось. */
    Rates fetch() throws Exception;
}

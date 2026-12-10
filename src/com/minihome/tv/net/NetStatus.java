package com.minihome.tv.net;

/**
 * Состояние сети для значка в шапке и для решения «идти ли в интернет».
 * Узкий интерфейс: экрану больше ничего знать про сеть не нужно.
 */
public interface NetStatus {

    int NONE = 0;
    int WIFI = 1;
    int ETHERNET = 2;

    /** Вид активного подключения: ETHERNET, WIFI или NONE. */
    int kind();

    /** Есть ли вообще подключение к сети. */
    boolean online();
}

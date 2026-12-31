package com.minihome.tv.net;

/**
 * Состояние сети для значка в шапке и для решения «идти ли в интернет».
 * Узкий интерфейс: экрану не нужно знать про системные API сети (принципы I, D).
 */
public interface NetStatus {

    int NONE = 0;
    int WIFI = 1;
    int ETHERNET = 2;

    /** Подписчик на изменение состояния подключения (вызывается на главном потоке). */
    interface Listener {
        void onNetChanged();
    }

    /** Вид активного подключения: ETHERNET, WIFI или NONE. */
    int kind();

    /** Есть ли вообще подключение к сети. */
    boolean online();

    /** Подписывается на системные изменения сети. */
    void startListening(Listener listener);

    /** Снимает подписку на изменения сети. */
    void stopListening();
}

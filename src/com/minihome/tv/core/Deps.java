package com.minihome.tv.core;

import android.content.Context;

import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.InstalledAppCatalog;
import com.minihome.tv.data.PrefsHiddenApps;
import com.minihome.tv.net.AndroidNetStatus;
import com.minihome.tv.net.NetStatus;
import com.minihome.tv.rates.HttpRatesSource;
import com.minihome.tv.rates.RatesRepository;
import com.minihome.tv.weather.OpenMeteoSource;
import com.minihome.tv.weather.WeatherRepository;

/**
 * Точка сборки приложения: единственное место, где создаются конкретные реализации.
 * Экран и виды получают отсюда только интерфейсы и готовые репозитории, поэтому замена
 * источника погоды, курсов или хранилища скрытых приложений не трогает код экрана
 * (принцип инверсии зависимостей).
 */
public final class Deps {

    public final AppCatalog catalog;
    public final HiddenApps hidden;
    public final NetStatus net;
    public final WeatherRepository weather;
    public final RatesRepository rates;

    public Deps(Context context) {
        Context app = context.getApplicationContext();
        net = new AndroidNetStatus(app);
        catalog = new InstalledAppCatalog(app);
        hidden = new PrefsHiddenApps(app);
        weather = new WeatherRepository(app, new OpenMeteoSource(), net);
        rates = new RatesRepository(app, new HttpRatesSource(), net);
    }
}

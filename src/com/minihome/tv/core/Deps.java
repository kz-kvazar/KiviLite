package com.minihome.tv.core;

import android.content.Context;

import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.InstalledAppCatalog;
import com.minihome.tv.data.LabelResolver;
import com.minihome.tv.data.PrefsHiddenApps;
import com.minihome.tv.fx.GlassDrops;
import com.minihome.tv.fx.Precipitation;
import com.minihome.tv.fx.SunLayer;
import com.minihome.tv.fx.WeatherBackground;
import com.minihome.tv.fx.WeatherLayer;
import com.minihome.tv.net.AndroidNetStatus;
import com.minihome.tv.net.NetStatus;
import com.minihome.tv.rates.HttpRatesSource;
import com.minihome.tv.rates.RatesRepository;
import com.minihome.tv.weather.OpenMeteoSource;
import com.minihome.tv.weather.WeatherRepository;

/**
 * Точка сборки приложения (Composition Root): единственное место, где создаются
 * конкретные реализации. Экран и виды работают только через интерфейсы (принцип D).
 */
public final class Deps {

    public final Style style;
    public final AppCatalog catalog;
    public final LabelResolver labels;
    public final HiddenApps hidden;
    public final AppLauncher launcher;
    public final NetStatus net;
    public final WeatherBackground background;
    public final WeatherRepository weather;
    public final RatesRepository rates;

    public Deps(Context context) {
        Context app = context.getApplicationContext();
        style = new Style(context);
        net = new AndroidNetStatus(app);
        InstalledAppCatalog installed = new InstalledAppCatalog(app);
        catalog = installed;
        labels = installed;
        hidden = new PrefsHiddenApps(app);
        launcher = new TvAppLauncher(context);
        WeatherLayer[] layers = {
            null,
            new SunLayer(),
            Precipitation.rain(new GlassDrops()),
            Precipitation.snow()
        };
        background = new WeatherBackground(style.density(), layers);
        weather = new WeatherRepository(app, new OpenMeteoSource(), net);
        rates = new RatesRepository(app, new HttpRatesSource(), net);
    }
}

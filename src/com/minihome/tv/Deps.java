package com.minihome.tv;

import android.content.Context;

import com.minihome.tv.core.AppLauncher;
import com.minihome.tv.core.Sources;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.TvAppLauncher;
import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.AppIconCache;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.IconCache;
import com.minihome.tv.data.InstalledAppCatalog;
import com.minihome.tv.data.LabelResolver;
import com.minihome.tv.data.PrefsHiddenApps;
import com.minihome.tv.fx.FireworksLayer;
import com.minihome.tv.fx.GlassDrops;
import com.minihome.tv.fx.Precipitation;
import com.minihome.tv.fx.SunLayer;
import com.minihome.tv.fx.WeatherBackground;
import com.minihome.tv.fx.WeatherLayer;
import com.minihome.tv.net.AndroidNetStatus;
import com.minihome.tv.net.Http;
import com.minihome.tv.net.HttpClient;
import com.minihome.tv.net.NetStatus;
import com.minihome.tv.rates.HttpRatesSource;
import com.minihome.tv.rates.RatesRepository;
import com.minihome.tv.weather.OpenMeteoSource;
import com.minihome.tv.weather.WeatherEffects;
import com.minihome.tv.weather.WeatherRepository;

/**
 * Корень сборки зависимостей (Composition Root): единственное место, где
 * конкретные реализации связываются с интерфейсами (принцип D).
 * Размещён на верхнем уровне пакета, чтобы исключить циклы между core, data и fx.
 */
final class Deps {

    final Style style;
    final NetStatus net;
    final AppCatalog catalog;
    final LabelResolver labels;
    final IconCache icons;
    final HiddenApps hidden;
    final AppLauncher launcher;
    final WeatherRepository weather;
    final RatesRepository rates;
    final WeatherBackground background;

    Deps(Context context) {
        Context app = context.getApplicationContext();
        HttpClient http = new Http();
        style = new Style(context);
        net = new AndroidNetStatus(app);
        InstalledAppCatalog installed = new InstalledAppCatalog(app, Sources.SKIP);
        catalog = installed;
        labels = installed;
        icons = new AppIconCache(app, style.dp(78));
        hidden = new PrefsHiddenApps(app);
        launcher = new TvAppLauncher(app);
        weather = new WeatherRepository(app, new OpenMeteoSource(http), net);
        rates = new RatesRepository(app, new HttpRatesSource(http), net);

        WeatherLayer[] layers = new WeatherLayer[WeatherEffects.SNOW + 1];
        layers[WeatherEffects.SUN] = new SunLayer();
        layers[WeatherEffects.RAIN] = Precipitation.rain(new GlassDrops());
        layers[WeatherEffects.SNOW] = Precipitation.snow();
        background = new WeatherBackground(style.density(), Style.BG_TOP, Style.BG_BOTTOM,
                layers, new FireworksLayer());
    }
}

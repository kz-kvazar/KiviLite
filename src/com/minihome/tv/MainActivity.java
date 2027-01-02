package com.minihome.tv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Toast;

import com.minihome.tv.core.AppLauncher;
import com.minihome.tv.core.Sources;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.IconCache;
import com.minihome.tv.data.LabelResolver;
import com.minihome.tv.fx.WeatherBackground;
import com.minihome.tv.model.AppEntry;
import com.minihome.tv.net.NetStatus;
import com.minihome.tv.rates.Rates;
import com.minihome.tv.rates.RatesRepository;
import com.minihome.tv.ui.AppGridAdapter;
import com.minihome.tv.ui.AppMenu;
import com.minihome.tv.ui.HomeGrid;
import com.minihome.tv.ui.HomeScreen;
import com.minihome.tv.weather.Weather;
import com.minihome.tv.weather.WeatherEffects;
import com.minihome.tv.weather.WeatherRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Контроллер главного экрана (MVC Controller): связывает зависимости из {@link Deps},
 * обрабатывает события пользователя и жизненный цикл, не вмешиваясь во внутреннюю
 * вёрстку и анимацию View-слоёв.
 */
public final class MainActivity extends Activity implements
        HomeScreen.Host, AppGridAdapter.Host, AppMenu.Host,
        NetStatus.Listener, WeatherRepository.Listener, RatesRepository.Listener {

    /** Запрос из панели Kivi (кнопка «Обновить»): принудительно обновляет погоду и курсы. */
    public static final String ACTION_REFRESH = "com.minihome.tv.action.REFRESH";
    private static final String ACTION_WX_DEBUG = "com.minihome.tv.WX";
    private static final String ACTION_NET_REFRESH = "com.minihome.tv.NET_REFRESH";

    private AppCatalog catalog;
    private LabelResolver labels;
    private IconCache icons;
    private HiddenApps hidden;
    private AppLauncher launcher;
    private NetStatus net;
    private WeatherRepository weatherRepo;
    private RatesRepository ratesRepo;

    private HomeScreen screen;
    private HomeGrid grid;
    private AppGridAdapter adapter;
    private AppMenu menu;

    private final List<AppEntry> apps = new ArrayList<AppEntry>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Date clockDate = new Date();
    private SimpleDateFormat timeFormat;
    private SimpleDateFormat dateFormat;

    private boolean editMode;
    private boolean resumed;
    private boolean firstResume = true;
    private boolean pkgRegistered;
    private boolean timeRegistered;
    private boolean dbgRegistered;
    private String lastSignature;
    private long lastMenuAt;
    private long scheduledTickMs = -1L;
    private int forcedEffect = -1;
    private int forcedFireworks = -1;

    private final Runnable bgTick = new Runnable() {
        @Override
        public void run() {
            WeatherBackground bg = screen.background();
            bg.tickAnimation();
            long interval = bg.tickIntervalMs();
            scheduledTickMs = interval;
            handler.postDelayed(this, interval);
        }
    };

    private final Runnable fitRowsTask = new Runnable() {
        @Override
        public void run() {
            grid.fitRows();
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i != null && Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction())
                    && i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                return;
            }
            String pkg = null;
            if (i != null) {
                Uri data = i.getData();
                if (data != null) pkg = data.getSchemeSpecificPart();
            }
            if (pkg != null) {
                icons.invalidate(pkg);
                catalog.invalidate(pkg);
                adapter.invalidateIcons();
                lastSignature = null;
            }
            loadApps();
        }
    };

    /** Системные тики часов, смены часового пояса и языка — без фонового опроса по таймеру. */
    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String act = i == null ? null : i.getAction();
            if (Intent.ACTION_TIMEZONE_CHANGED.equals(act) || Intent.ACTION_LOCALE_CHANGED.equals(act)) {
                resetClockFormats();
            }
            if (Intent.ACTION_LOCALE_CHANGED.equals(act)) {
                applyLocaleChange();
            }
            updateClock();
            updateHolidayEffects();
            updateNet();
            weatherRepo.refresh(false);
            ratesRepo.refresh(false);
        }
    };

    /** Отладочный приёмник, защищённый правом DUMP (доступен только adb shell / root / system). */
    private final BroadcastReceiver debugReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i == null) return;
            String act = i.getAction();
            if (ACTION_WX_DEBUG.equals(act)) {
                if (i.hasExtra("e")) {
                    int e = i.getIntExtra("e", -1);
                    forcedEffect = e;
                    WeatherBackground bg = screen.background();
                    if (e >= 0) {
                        bg.setEffect(e);
                    } else {
                        Weather w = weatherRepo.current();
                        bg.setEffect(WeatherEffects.forCode(w != null && w.hasData() ? w.code : -1));
                    }
                    rescheduleBgTick(false);
                }
                if (i.hasExtra("fw")) {
                    forcedFireworks = i.getIntExtra("fw", -1);
                    updateHolidayEffects();
                }
            } else if (ACTION_NET_REFRESH.equals(act)) {
                updateNet();
                weatherRepo.refresh(true);
                ratesRepo.refresh(true);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = getWindow();
        w.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 21) {
            w.setNavigationBarColor(Color.TRANSPARENT);
            w.setStatusBarColor(Color.TRANSPARENT);
        }
        // Убираем системный фон окна: корневой View рисует WeatherBackground на весь экран (минус 1 overdraw-слой).
        w.setBackgroundDrawable(null);

        resetClockFormats();

        Deps deps = new Deps(this);
        Style style = deps.style;
        net = deps.net;
        catalog = deps.catalog;
        labels = deps.labels;
        icons = deps.icons;
        hidden = deps.hidden;
        launcher = deps.launcher;
        weatherRepo = deps.weather;
        ratesRepo = deps.rates;

        screen = new HomeScreen(this, style, deps.background, this);
        grid = screen.grid();
        setContentView(screen.root());

        adapter = new AppGridAdapter(this, style, grid, icons, apps, this);
        grid.setAdapter(adapter);
        grid.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int t, int r, int b,
                                       int ol, int ot, int or2, int ob) {
                if (b - t != ob - ot) {
                    grid.removeCallbacks(fitRowsTask);
                    grid.post(fitRowsTask);
                }
            }
        });
        menu = new AppMenu(this, labels, this);

        weatherRepo.setListener(this);
        ratesRepo.setListener(this);
        net.startListening(this);

        showWeather(weatherRepo.current());
        showRates(ratesRepo.current());
        loadApps();
        updateClock();
        updateHolidayEffects();
        updateNet();
        registerReceivers();
    }

    private void registerReceivers() {
        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pf.addDataScheme("package");
        registerReceiver(pkgReceiver, pf);
        pkgRegistered = true;

        IntentFilter df = new IntentFilter();
        df.addAction(ACTION_WX_DEBUG);
        df.addAction(ACTION_NET_REFRESH);
        registerReceiver(debugReceiver, df, android.Manifest.permission.DUMP, null);
        dbgRegistered = true;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Intent it = getIntent();
        boolean forceRefresh = it != null && ACTION_REFRESH.equals(it.getAction());
        if (forceRefresh) setIntent(new Intent());
        if (!timeRegistered) {
            IntentFilter tf = new IntentFilter();
            tf.addAction(Intent.ACTION_TIME_TICK);
            tf.addAction(Intent.ACTION_TIME_CHANGED);
            tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            tf.addAction(Intent.ACTION_LOCALE_CHANGED);
            registerReceiver(timeReceiver, tf);
            timeRegistered = true;
        }
        if (firstResume) {
            firstResume = false;
        } else {
            updateClock();
            updateHolidayEffects();
            updateNet();
            loadApps();
        }
        weatherRepo.refresh(forceRefresh);
        ratesRepo.refresh(forceRefresh);
        rescheduleBgTick(true);
        screen.ensureFocus(apps.size());
    }

    private void rescheduleBgTick(boolean force) {
        if (!resumed || screen == null) return;
        long interval = screen.background().tickIntervalMs();
        if (!force && interval == scheduledTickMs) return;
        scheduledTickMs = interval;
        handler.removeCallbacks(bgTick);
        handler.postDelayed(bgTick, interval);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) screen.ensureFocus(apps.size());
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        resetClockFormats();
        applyLocaleChange();
        updateClock();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        if (timeRegistered) {
            try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
            timeRegistered = false;
        }
        handler.removeCallbacks(bgTick);
        scheduledTickMs = -1L;
        adapter.cancelPendingLong();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (grid != null) grid.removeCallbacks(fitRowsTask);
        weatherRepo.setListener(null);
        ratesRepo.setListener(null);
        net.stopListening();
        if (timeRegistered) {
            try { unregisterReceiver(timeReceiver); } catch (Throwable ignored) {}
            timeRegistered = false;
        }
        if (pkgRegistered) {
            try { unregisterReceiver(pkgReceiver); } catch (Throwable ignored) {}
            pkgRegistered = false;
        }
        if (dbgRegistered) {
            try { unregisterReceiver(debugReceiver); } catch (Throwable ignored) {}
            dbgRegistered = false;
        }
        screen.background().release();
        icons.clear();
        super.onDestroy();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // При уходе в фон (просмотр видео/другое приложение) освобождаем ~1.5-2 МБ кадров фона;
        // при возвращении на экран WeatherBackground пересоздаст их автоматически.
        if (level >= TRIM_MEMORY_UI_HIDDEN && screen != null) {
            screen.background().release();
        }
        if (level == TRIM_MEMORY_RUNNING_LOW
                || level == TRIM_MEMORY_RUNNING_CRITICAL
                || level >= TRIM_MEMORY_BACKGROUND) {
            icons.clear();
        }
    }

    @Override
    public void onNetChanged() {
        updateNet();
        weatherRepo.refresh(false);
        ratesRepo.refresh(false);
    }

    @Override
    public void onTileClick(int index) {
        if (index < 0 || index >= Sources.TILES.length) return;
        String err = launcher.openTile(index);
        if (err != null) {
            Toast.makeText(this, Texts.of(Texts.OPEN_FAIL) + err, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onHiddenChip() {
        if (hidden.size() > 0) menu.showHiddenList(new ArrayList<String>(hidden.all()));
    }

    @Override
    public void onOpen(AppEntry app) {
        String err = launcher.openApp(app);
        if (err != null) {
            Toast.makeText(this, Texts.of(Texts.OPEN_FAIL) + err, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onMenu(AppEntry app) {
        long now = SystemClock.uptimeMillis();
        if (now - lastMenuAt < 700L) return;
        lastMenuAt = now;
        menu.showFor(app.pkg, app.label, hidden.isHidden(app.pkg));
    }

    @Override
    public boolean isHidden(String pkg) {
        return hidden.isHidden(pkg);
    }

    @Override
    public void onToggleHidden(String pkg, boolean wasHidden) {
        if (wasHidden) hidden.show(pkg);
        else hidden.hide(pkg);
        lastSignature = null;
        loadApps();
        screen.ensureFocus(apps.size());
    }

    @Override
    public void onWeather(Weather weather) {
        showWeather(weather);
    }

    @Override
    public void onRates(Rates rates) {
        showRates(rates);
    }

    private void resetClockFormats() {
        timeFormat = new SimpleDateFormat("HH:mm", Locale.US);
        dateFormat = new SimpleDateFormat("EEE, d MMM", Texts.locale());
    }

    private void applyLocaleChange() {
        catalog.invalidate(null);
        adapter.invalidateIcons();
        screen.refreshLocale(editMode, hidden.size());
        lastSignature = null;
        loadApps();
    }

    private void showWeather(Weather w) {
        if (w == null || !w.hasData()) {
            screen.setWeather(-1, "");
            if (forcedEffect < 0) {
                screen.background().setEffect(WeatherEffects.forCode(-1));
                rescheduleBgTick(false);
            }
            return;
        }
        String t = (w.temp > 0 ? "+" : "") + w.temp + "°";
        screen.setWeather(w.code, t);
        if (forcedEffect < 0) {
            screen.background().setEffect(WeatherEffects.forCode(w.code));
            rescheduleBgTick(false);
        }
    }

    private void showRates(Rates r) {
        if (r == null) screen.setRates("", "", "", "");
        else screen.setRates(r.usd, r.eur, r.btc, r.eth);
    }

    private void loadApps() {
        List<AppEntry> found = catalog.list();
        HashSet<String> present = new HashSet<String>(found.size());
        for (int i = 0; i < found.size(); i++) present.add(found.get(i).pkg);
        hidden.retainOnly(present);
        icons.retain(present);

        StringBuilder sig = new StringBuilder(found.size() * 24);
        sig.append(editMode ? 'E' : 'N').append('#').append(hidden.size()).append('#');
        List<AppEntry> visible = new ArrayList<AppEntry>(found.size());
        for (int i = 0; i < found.size(); i++) {
            AppEntry e = found.get(i);
            boolean isHid = hidden.isHidden(e.pkg);
            if (!editMode && isHid) continue;
            visible.add(e);
            sig.append(e.pkg).append(isHid ? '1' : '0').append(';');
        }

        String s = sig.toString();
        if (s.equals(lastSignature)) {
            screen.setHiddenCount(hidden.size());
            return;
        }
        lastSignature = s;
        apps.clear();
        apps.addAll(visible);
        screen.setHiddenCount(hidden.size());
        adapter.notifyDataSetChanged();
        grid.removeCallbacks(fitRowsTask);
        grid.post(fitRowsTask);
    }

    private void setEditMode(boolean on) {
        if (editMode == on) return;
        editMode = on;
        screen.setEditMode(on);
        adapter.setEditable(on, false);
        lastSignature = null;
        loadApps();
        screen.ensureFocus(apps.size());
    }

    private void updateClock() {
        clockDate.setTime(System.currentTimeMillis());
        screen.setClock(timeFormat.format(clockDate), dateFormat.format(clockDate));
    }

    /** Включает салют 1 января весь день (00:00–23:59) и обновляет сезонный снег на смене даты. */
    private void updateHolidayEffects() {
        boolean fw = forcedFireworks >= 0 ? (forcedFireworks > 0) : WeatherEffects.isNewYearDay();
        screen.background().setHolidayOverlayActive(fw);
        if (forcedEffect < 0) {
            Weather w = weatherRepo.current();
            int code = (w != null && w.hasData()) ? w.code : -1;
            screen.background().setEffect(WeatherEffects.forCode(code));
        }
        rescheduleBgTick(false);
    }

    private void updateNet() {
        screen.setNetKind(net.kind());
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent ev) {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_Y
                || keyCode == KeyEvent.KEYCODE_PROG_RED) {
            screen.root().playSoundEffect(SoundEffectConstants.CLICK);
            setEditMode(!editMode);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (editMode) {
                screen.root().playSoundEffect(SoundEffectConstants.CLICK);
                setEditMode(false);
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_HOME) {
            if (editMode) {
                screen.root().playSoundEffect(SoundEffectConstants.CLICK);
                setEditMode(false);
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (!screen.hasUsefulFocus()) {
                screen.ensureFocus(apps.size());
                return true;
            }
        }
        return super.onKeyDown(keyCode, ev);
    }

    @Override
    public void onBackPressed() {
        if (editMode) setEditMode(false);
    }
}

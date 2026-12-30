package com.minihome.tv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;

import com.minihome.tv.core.AppLauncher;
import com.minihome.tv.core.Deps;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.HiddenApps;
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
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Главный экран лаунчера: сборка частей и реакция на действия пользователя.
 * Вид строит HomeScreen, запуск и переключение ТВ выполняет AppLauncher,
 * список приложений — AppCatalog, скрытые — HiddenApps, фон — WeatherBackground.
 */
public class MainActivity extends Activity implements HomeScreen.Host, HomeGrid.Host, AppGridAdapter.Host {

    /** Запрос из панели Kivi: данные берём заново, не глядя на срок годности. */
    public static final String ACTION_REFRESH = "com.minihome.tv.action.REFRESH";

    private Style style;
    private HomeScreen screen;
    private HomeGrid grid;
    private AppGridAdapter adapter;
    private AppCatalog catalog;
    private HiddenApps hidden;
    private AppLauncher launcher;
    private NetStatus net;
    private AppMenu menu;
    private WeatherRepository weather;
    private RatesRepository rates;

    private final List<AppEntry> apps = new ArrayList<AppEntry>();
    private final Date clockDate = new Date();
    private final Handler handler = new Handler();

    private boolean editMode;
    private int lastGridPos;
    private boolean lastWasGrid = true;
    private long lastMenuAt;
    private String appsSignature;
    private String installedSignature;
    private String lastTimeText, lastDateText;
    private int lastNetCode = -1;
    private int forcedEffect = -1;

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.US);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMM, EEEE", Texts.locale());

    private static final long CLOCK_PERIOD = 15000L;

    private final Runnable clockTick = new Runnable() {
        public void run() {
            updateClock();
            updateRateAndWeather();
            handler.postDelayed(this, CLOCK_PERIOD);
        }
    };

    private final Runnable bgTick = new Runnable() {
        private int tick;

        public void run() {
            WeatherBackground bg = screen == null ? null : screen.background();
            if (bg == null) return;
            tick++;
            if (bg.hasMotion()) {
                bg.stepMotionFrame(0.033f, tick % 18 == 0, tick % 6 == 0);
                handler.postDelayed(this, 33);
            } else {
                if (tick % 4 == 0) bg.nextFrame();
                else bg.fadeStep();
                handler.postDelayed(this, 66);
            }
        }
    };

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            String act = i == null || i.getAction() == null ? "" : i.getAction();
            boolean replacing = i != null && i.getBooleanExtra(Intent.EXTRA_REPLACING, false);
            if (Intent.ACTION_PACKAGE_REMOVED.equals(act) && !replacing) reloadSoon(250);
            else if (Intent.ACTION_PACKAGE_FULLY_REMOVED.equals(act)) reloadSoon(0);
            else reloadSoon(500);
        }
    };

    private final Runnable reloadRunnable = new Runnable() {
        public void run() {
            if (isFinishing()) return;
            loadApps();
        }
    };

    private final BroadcastReceiver netReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i != null && "com.minihome.tv.WX".equals(i.getAction())) {
                int e = i.getIntExtra("e", WeatherEffects.SNOW);
                forcedEffect = e;
                if (screen != null && e >= 0) screen.background().setEffect(e);
                else if (weather != null) weather.refresh(false);
                return;
            }
            lastNetCode = -1;
            updateNetwork();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Deps deps = new Deps(this);
        style = deps.style;
        net = deps.net;
        hidden = deps.hidden;
        catalog = deps.catalog;
        launcher = deps.launcher;
        menu = new AppMenu(this, hidden, deps.labels, new AppMenu.Host() {
            public void onListChanged() {
                loadApps();
                grid.focusPosition(lastGridPos, apps.size());
            }
        });

        screen = new HomeScreen(this, style, deps.background, this, this);
        grid = screen.grid();
        setContentView(screen.root());

        adapter = new AppGridAdapter(this, style, grid, apps, hidden, this);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= apps.size()) return;
                AppEntry e = apps.get(position);
                if (editMode) appMenuOnce(e);
                else onOpen(e);
            }
        });
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                lastWasGrid = true;
                lastGridPos = position;
            }

            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        weather = deps.weather;
        weather.setListener(new WeatherRepository.Listener() {
            public void onWeather(Weather w) {
                showWeather(w);
            }
        });
        rates = deps.rates;
        rates.setListener(new RatesRepository.Listener() {
            public void onRates(Rates r) {
                screen.setRates(r.usd, r.eur, r.btc, r.eth);
            }
        });

        IntentFilter pkgFilter = new IntentFilter();
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pkgFilter.addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED);
        pkgFilter.addDataScheme("package");
        try {
            registerReceiver(pkgReceiver, pkgFilter);
        } catch (Throwable ignored) {
        }
        try {
            IntentFilter netFilter = new IntentFilter("android.net.conn.CONNECTIVITY_CHANGE");
            netFilter.addAction("com.minihome.tv.NET_REFRESH");
            netFilter.addAction("com.minihome.tv.WX");
            registerReceiver(netReceiver, netFilter);
        } catch (Throwable ignored) {
        }
        loadApps();
        updateClock();
        updateNetwork();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (weather != null) weather.setListener(null);
        if (rates != null) rates.setListener(null);
        try {
            unregisterReceiver(netReceiver);
        } catch (Throwable ignored) {
        }
        try {
            unregisterReceiver(pkgReceiver);
        } catch (Throwable ignored) {
        }
        handler.removeCallbacksAndMessages(null);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (adapter != null && level >= TRIM_MEMORY_RUNNING_LOW) adapter.clearCaches();
    }

    @Override
    protected void onNewIntent(Intent it) {
        super.onNewIntent(it);
        setIntent(it);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean force = ACTION_REFRESH.equals(getIntent() == null ? "" : getIntent().getAction());
        if (force) setIntent(new Intent());
        loadApps();
        updateClock();
        updateNetwork();
        weather.refresh(force);
        rates.refresh(force);
        ensureFocus();
        handler.removeCallbacks(clockTick);
        handler.postDelayed(clockTick, CLOCK_PERIOD);
        handler.removeCallbacks(bgTick);
        handler.postDelayed(bgTick, 250);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(bgTick);
        if (adapter != null) adapter.cancelPendingLong();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) ensureFocus();
    }

    // ============ HomeScreen.Host ============

    @Override
    public void onTileClick(int index) {
        String err = launcher.openTile(index);
        if (err != null) showError(err);
    }

    @Override
    public void onHiddenChip() {
        menu.showHiddenList();
    }

    @Override
    public boolean onUpFromFirstRow() {
        if (screen == null) return false;
        View chip = screen.hiddenChip();
        if (chip != null && chip.getVisibility() == View.VISIBLE) {
            chip.requestFocus();
            return true;
        }
        return false;
    }

    // ============ AppGridAdapter.Host ============

    @Override
    public void onOpen(AppEntry e) {
        String err = launcher.openApp(e);
        if (err != null) showError(err);
    }

    @Override
    public void onMenu(AppEntry e) {
        appMenuOnce(e);
    }

    @Override
    public void onLongMenu(AppEntry e) {
        appMenuOnce(e);
    }

    // ============ Часы, сеть, данные ============

    private void updateClock() {
        if (screen == null) return;
        clockDate.setTime(System.currentTimeMillis());
        String t = timeFormat.format(clockDate);
        String d = dateFormat.format(clockDate);
        if (!t.equals(lastTimeText) || !d.equals(lastDateText)) {
            lastTimeText = t;
            lastDateText = d;
            screen.setClock(t, d);
        }
    }

    private void updateNetwork() {
        if (screen == null) return;
        int kind = net.kind();
        if (kind == lastNetCode) return;
        lastNetCode = kind;
        screen.setNetKind(kind);
    }

    private void updateRateAndWeather() {
        if (weather != null) weather.refresh(false);
        if (rates != null) rates.refresh(false);
    }

    private void showWeather(Weather w) {
        if (screen == null) return;
        int code = w == null ? -1 : w.code;
        String text = w == null || !w.hasData() ? "" : (w.temp > 0 ? "+" : "") + w.temp + "\u00B0";
        screen.setWeather(code, text);
        if (forcedEffect < 0) screen.background().setEffect(WeatherEffects.forCode(code));
    }

    // ============ Список приложений ============

    private void loadApps() {
        List<AppEntry> all = catalog.list();
        StringBuilder pkgs = new StringBuilder(all.size() * 24);
        for (int i = 0; i < all.size(); i++) pkgs.append(all.get(i).pkg).append(',');
        String installed = pkgs.toString();

        // Кэш значков и список скрытых чистим только когда изменился состав пакетов.
        if (!installed.equals(installedSignature)) {
            installedSignature = installed;
            HashSet<String> present = new HashSet<String>(all.size());
            for (int i = 0; i < all.size(); i++) present.add(all.get(i).pkg);
            hidden.retainOnly(present);
            adapter.retainIcons(present);
        }

        StringBuilder sig = new StringBuilder(installed);
        sig.append('|').append(editMode ? 1 : 0).append('|');
        List<String> hid = new ArrayList<String>(hidden.all());
        Collections.sort(hid);
        for (int i = 0; i < hid.size(); i++) sig.append(hid.get(i)).append(',');
        screen.setHiddenCount(hidden.size());
        String listSig = sig.toString();
        if (listSig.equals(appsSignature)) return;
        appsSignature = listSig;

        apps.clear();
        for (int i = 0; i < all.size(); i++) {
            AppEntry e = all.get(i);
            if (!editMode && hidden.isHidden(e.pkg)) continue;
            apps.add(e);
        }
        adapter.notifyDataSetChanged();
        grid.post(new Runnable() {
            public void run() {
                grid.fitRows();
            }
        });
    }

    private void reloadSoon(int delay) {
        handler.removeCallbacks(reloadRunnable);
        handler.postDelayed(reloadRunnable, delay);
    }

    // ============ Меню приложения ============

    private void appMenuOnce(AppEntry e) {
        long now = System.currentTimeMillis();
        if (now - lastMenuAt < 900L) return;
        lastMenuAt = now;
        menu.showFor(e.pkg, e.label, hidden.isHidden(e.pkg));
    }

    // ============ Клавиши и фокус ============

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent ev) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            setEditMode(!editMode);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK && editMode) {
            setEditMode(false);
            return true;
        }
        return super.onKeyDown(keyCode, ev);
    }

    @Override
    public void onBackPressed() {
        if (editMode) {
            setEditMode(false);
            return;
        }
    }

    private void setEditMode(boolean on) {
        editMode = on;
        adapter.cancelPendingLong();
        adapter.setEditable(on);
        screen.setEditMode(on);
        loadApps();
        ensureFocus();
    }

    private void ensureFocus() {
        if (screen == null) return;
        screen.root().post(new Runnable() {
            public void run() {
                if (screen.hasUsefulFocus()) return;
                if (lastWasGrid && apps.size() > 0) {
                    grid.focusPosition(lastGridPos, apps.size());
                }
                if (screen.hasUsefulFocus()) return;
                View tile = screen.firstTile();
                if (tile != null) tile.requestFocus();
                if (!screen.hasUsefulFocus() && apps.size() > 0) grid.focusPosition(0, apps.size());
            }
        });
    }

    private void showError(String s) {
        Toast.makeText(this, Texts.OPEN_ERROR[Texts.lang()] + s, Toast.LENGTH_LONG).show();
    }
}

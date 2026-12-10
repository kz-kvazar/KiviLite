package com.minihome.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Toast;

import com.minihome.tv.core.Sources;
import com.minihome.tv.core.Style;
import com.minihome.tv.core.Texts;
import com.minihome.tv.data.AppCatalog;
import com.minihome.tv.data.HiddenApps;
import com.minihome.tv.data.InstalledAppCatalog;
import com.minihome.tv.data.PrefsHiddenApps;
import com.minihome.tv.model.AppEntry;
import com.minihome.tv.net.AndroidNetStatus;
import com.minihome.tv.net.NetStatus;
import com.minihome.tv.rates.HttpRatesSource;
import com.minihome.tv.rates.Rates;
import com.minihome.tv.rates.RatesRepository;
import com.minihome.tv.ui.AppGridAdapter;
import com.minihome.tv.ui.HomeGrid;
import com.minihome.tv.ui.HomeScreen;
import com.minihome.tv.weather.OpenMeteoSource;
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
 * Главный экран лаунчера. Здесь только сборка частей и реакция на действия:
 * вид строит HomeScreen, список приложений — AppCatalog, скрытые — HiddenApps,
 * погоду и курсы отдают репозитории, фон — WeatherBackground.
 * Ни одна часть не знает про остальные напрямую — только через свои интерфейсы.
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
    private NetStatus net;
    private WeatherRepository weather;
    private RatesRepository rates;

    /** Список для адаптера: меняется на месте, адаптер получает notifyDataSetChanged. */
    private final List<AppEntry> apps = new ArrayList<AppEntry>();
    private final Handler handler = new Handler();

    private boolean editMode;
    private int lastGridPos;
    private boolean lastWasGrid = true;
    private long lastMenuAt;
    private String appsSignature;
    /** Отпечаток набора установленных приложений: по нему чистим кэш значков. */
    private String installedSignature;
    private String lastTimeText, lastDateText;
    private int lastNetCode = -1;

    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMM, EEEE", java.util.Locale.getDefault());

    private static final long CLOCK_PERIOD = 15000L;
    private static final long WEATHER_REFRESH_PERIOD = 10L * 60L * 1000L;

    /** Часы и раз в десять минут проверка погоды и курсов (сами решают, нужен ли запрос). */
    private final Runnable clockTick = new Runnable() {
        public void run() {
            updateClock();
            updateRateAndWeather();
            handler.postDelayed(this, CLOCK_PERIOD);
        }
    };

    /**
     * Движение фона: осадки двигаются на каждом кадре, кадр сияния меняется раз в четыре тика.
     * Пятнадцать обновлений в секунду — этого достаточно и почти не стоит процессора.
     */
    private final Runnable bgTick = new Runnable() {
        private int tick;

        public void run() {
            com.minihome.tv.fx.WeatherBackground bg = screen == null ? null : screen.background();
            if (bg == null) return;
            tick++;
            bg.stepParticles(0.066f);
            if (tick % 4 == 0) bg.nextFrame();
            else bg.fadeStep();
            handler.postDelayed(this, 66);
        }
    };

    /** Установка, удаление, замена приложения: пересобираем сетку через короткую паузу. */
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

    /** Сеть и своя тестовая команда осадков. */
    private final BroadcastReceiver netReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (i != null && "com.minihome.tv.WX".equals(i.getAction())) {
                int e = i.getIntExtra("e", WeatherEffects.SNOW);
                if (screen != null) screen.background().setEffect(e);
                return;
            }
            lastNetCode = -1;
            updateNetwork();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        style = new Style(this);
        net = new AndroidNetStatus(this);
        hidden = new PrefsHiddenApps(this);
        catalog = new InstalledAppCatalog(this);

        screen = new HomeScreen(this, style, this, this);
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

        weather = new WeatherRepository(getApplicationContext(), new OpenMeteoSource(), net);
        weather.setListener(new WeatherRepository.Listener() {
            public void onWeather(Weather w) {
                showWeather(w);
            }
        });
        rates = new RatesRepository(getApplicationContext(), new HttpRatesSource(), net);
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

    /**
     * Система просит освободить память — отдаём кэши значков.
     * Они восстановятся сами, а держать в лаунчере десятки мегабайт картинок незачем.
     */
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

    /** Плитка верхнего ряда: первая всегда включает телевизор, дальше — обычный запуск. */
    @Override
    public void onTileClick(int index) {
        String[] tile = Sources.TILES[index];
        if (Sources.TV_PACKAGE.equals(tile[0])) switchToTv();
        launchTile(tile[0], tile[1]);
    }

    @Override
    public void onHiddenChip() {
        hiddenMenu();
    }

    @Override
    public boolean onUpFromFirstRow() {
        if (screen == null) return false;
        View chip = screen.hiddenChip();
        if (chip != null && chip.getVisibility() == View.VISIBLE) {
            chip.requestFocus();
            return true;
        }
        return false;   // выше сетки — плитки, фокус ищет сама система
    }

    // ============ AppGridAdapter.Host ============

    @Override
    public void onOpen(AppEntry e) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(new ComponentName(e.pkg, e.info.activityInfo.name));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (Exception ex) {
            showError(ex.toString());
        }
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
        Date now = new Date();
        String t = timeFormat.format(now);
        String d = dateFormat.format(now);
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

    /** Погода и курсы обновляются по своему сроку годности — здесь только повод проверить. */
    private void updateRateAndWeather() {
        if (weather != null) weather.refresh(false);
        if (rates != null) rates.refresh(false);
    }

    private void showWeather(Weather w) {
        if (screen == null) return;
        int code = w == null ? -1 : w.code;
        String text = w == null || !w.hasData() ? "" : (w.temp > 0 ? "+" : "") + w.temp + "\u00B0";
        screen.setWeather(code, text);
        screen.background().setEffect(WeatherEffects.forCode(code));
    }

    // ============ Список приложений ============

    private void loadApps() {
        List<AppEntry> all = catalog.list();
        HashSet<String> present = new HashSet<String>();
        StringBuilder pkgs = new StringBuilder();
        for (int i = 0; i < all.size(); i++) {
            String p = all.get(i).pkg;
            present.add(p);
            pkgs.append(p).append(',');
        }
        hidden.retainOnly(present);          // удалённые приложения больше не «скрытые»

        // Состав установленных приложений изменился — значки в кэше устарели.
        String installed = pkgs.toString();
        if (!installed.equals(installedSignature)) {
            installedSignature = installed;
            adapter.clearCaches();
        }
        adapter.retainIcons(present);

        // Содержимое сетки зависит ещё от режима и набора скрытых.
        StringBuilder sig = new StringBuilder(installed);
        sig.append('|').append(editMode ? 1 : 0).append('|');
        List<String> hid = new ArrayList<String>(hidden.all());
        java.util.Collections.sort(hid);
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

    /** Долгое нажатие может прийти и от сетки, и от карточки — показываем меню один раз. */
    private void appMenuOnce(AppEntry e) {
        long now = System.currentTimeMillis();
        if (now - lastMenuAt < 900L) return;
        lastMenuAt = now;
        appMenu(e);
    }

    private void appMenu(AppEntry e) {
        appMenuForPackage(e.pkg, e.label, hidden.isHidden(e.pkg));
    }

    /** Действия для приложения: удалить, скрыть, вернуть. */
    private void appMenuForPackage(final String pkg, String label, final boolean hid) {
        String[] items = Texts.appMenu(hid);
        new AlertDialog.Builder(this)
                .setTitle(label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        boolean restoreFirst = hid;
                        if (restoreFirst && which == 0) {
                            hidden.show(pkg);
                            loadApps();
                            grid.focusPosition(lastGridPos, apps.size());
                        } else if ((restoreFirst && which == 1) || (!restoreFirst && which == 0)) {
                            uninstall(pkg);
                        } else if (!restoreFirst && which == 1) {
                            hidden.hide(pkg);
                            loadApps();
                            grid.focusPosition(lastGridPos, apps.size());
                        }
                    }
                })
                .show();
    }

    private void hiddenMenu() {
        final List<String> pkgs = new ArrayList<String>(hidden.all());
        java.util.Collections.sort(pkgs);
        final String[] labels = new String[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) labels[i] = labelOf(pkgs.get(i));
        new AlertDialog.Builder(this)
                .setTitle(Texts.of(Texts.HIDDEN_TITLE))
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        appMenuForPackage(pkgs.get(which), labels[which], true);
                    }
                })
                .setNegativeButton(Texts.of(Texts.CANCEL), null)
                .show();
    }

    private String labelOf(String pkg) {
        try {
            android.content.pm.PackageManager pm = getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return pkg;
        }
    }

    private void uninstall(String pkg) {
        try {
            Intent del = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            del.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(del);
        } catch (Exception e) {
            showError(e.toString());
        }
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

    /** «Назад» не закрывает лаунчер: иначе система показывает приложение, из которого вышли. */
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

    /** Страховка: после возврата из приложения выделение иногда теряется и пульт молчит. */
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

    // ============ Запуск ============

    private void launchTile(String pkg, String cls) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.setComponent(new ComponentName(pkg, cls));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            showError(pkg + ": " + e);
        }
    }

    /**
     * Плитка «ТВ» должна открывать телевизор, а не последний вход: приложение само
     * возобновляет аналог, цифру или HDMI. Поэтому сначала переключаем источник
     * на цифровое ТВ через вендорский API, затем запускаем приложение.
     */
    private void switchToTv() {
        try {
            Class<?> cm = Class.forName("com.mstar.android.tv.TvCommonManager");
            Object mgr = cm.getMethod("getInstance").invoke(null);
            Class<?> src = Class.forName("com.mstar.android.tvapi.common.vo.EnumInputSource");
            Object dtv = src.getField("E_INPUT_SOURCE_DTV").get(null);
            cm.getMethod("setInputSource", src).invoke(mgr, dtv);
        } catch (Throwable ignored) {
        }
    }

    private void showError(String s) {
        Toast.makeText(this, Texts.OPEN_ERROR[Texts.lang()] + s, Toast.LENGTH_LONG).show();
    }
}

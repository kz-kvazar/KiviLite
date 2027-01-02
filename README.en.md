# KiviLite — a minimal Android TV launcher

[Русский](README.md) · [English](README.en.md) · [Українська](README.uk.md)

A lightweight replacement for the vendor shell on cheap Android TV boxes and TVs
(MStar / Kivi / Funshion, Android 5–7). Built and verified on an **KIVI 43UK32G**
(MStar, Android 6.0.1, API 23, 1920×1080, density 320).

**Version 2.0.21.** The launcher is stable and verified on real hardware. Latest changes: 2.0.21
(restored aurora background quality: switched `WeatherBackground` frames back from `RGB_565` to `ARGB_8888`
and restored `Paint.ANTI_ALIAS_FLAG`, keeping all other 2.0.20 changes; `classes.dex` `95,784 B`, APK `70,197 B`), 2.0.20
(full 55-file audit + APK/RAM/CPU shrink: APK `111,226 → 70,197 B` (−36.9%), `classes.dex` `95,808 B`,
WebP icon/banner, `aapt2 optimize`, `javac -g:none`, `RGB_565` aurora frames (−50% RAM/bandwidth),
`ALPHA_8` snow & firework flash sprites, removed `130 KB` `backdropPixels` in `GlassDrops`,
`allowCoreThreadTimeOut` via `core/Threads`, restored `ACTION_REFRESH`, fixed `+999°`, `Bitmap.recycle()` race,
`TileIcon` antennas, thread-safety in `CachedRepository`/`PictureRepository`, `StateListDrawable` panel rows,
`Collator` sorting, D-pad edge containment & TalkBack polish, strict `javac -Xlint -Werror`), 2.0.19
(performance & startup optimization: adaptive frame cadence `198 ms` for static layers / `33 ms` for motion,
`SunLayer` shader cache, `GlassDrops` backdrop pixel cache & `Math.sqrt`, `Precipitation` SoA & sprite batching,
app catalog cache & `78 dp` icon downscaling, zero window overdraw, removed `LAYER_TYPE_SOFTWARE` from header icons,
UI update deduplication; cold start `1,247 → 856 ms`, rain jank `5.79% → 2.46%`, 6× fewer redraws on sunny sky), 2.0.18
(all-day New Year's Day fireworks on Jan 1 `00:00–23:59` layered over the live background, `fx/FireworksLayer`, `Missed Vsync: 0`), 2.0.17
(fixed missing minutes on the clock — removed `tnum`, which broke `TextView` width measurement on Android 6.0.1), 2.0.16
(`CATEGORY_LEANBACK_LAUNCHER` app discovery, `ConnectivityManager.NetworkCallback` with zero
deprecations, system `ACTION_TIME_TICK`/`TIMEZONE`/`LOCALE_CHANGED` replacing 15 s polling,
`ACTION_PACKAGE_REPLACED` cache invalidation, `usesCleartextTraffic="false"`,
`KEYCODE_NUMPAD_ENTER` + `SoundEffectConstants`, `TrafficStats` socket tagging), 2.0.15
(Google MD3 for TV, Android Engineering, SOLID & MVC audit pass: picture panel split into MVC and
styled with `Style` MD3 tokens, 4×-supersampled PNG-32 `ic_launcher` and 320×180 `tv_banner`,
TV manifest features, `PicturePanelActivity` `exported="false"`, `DUMP`-guarded debug broadcasts,
tabular `tnum` clock digits, `contentDescription`, explicit `setNextFocus*`, `org.json` parsers,
`ExecutorService` pools, `release()`/`onTrimMemory()`, zero package cycles via root `Deps`,
`HttpClient`/`IconCache` interfaces, keystore password removed from `build-release.sh`), 2.0.14
(glass drops, dew and trails reduced by 30%; UI refreshed to Google Material Design 3 for TV:
20 dp tonal surfaces without loud coloured borders, MD3 TV Focus Ring, grouped header pills,
8 dp spacing grid, unified 36 dp vertical alignment and dark Material dialogs without touching
logic or live background), 2.0.13
(realistic 3-depth-plane rain with near bokeh streaks, 3D glass drops with contact shadow,
live backdrop colour caustics via `BackdropAware` and dual specular highlight, fine dew layer,
seamless `drawBitmapMesh` wet trails, stick-slip motion and drop coalescence), 2.0.12
(reduced turn of trickling drops, larger glass drops and streak trails, every glass drop
originates from a real falling drop; removed app uninstall from the home screen remote menu;
SOLID refactoring and code optimization), 2.0.11
(round-oval traces; drops without a trace fall through the whole screen), 2.0.10
(traces are murky soft spots with wide run-down bands), 2.0.9
(traces bound to drops: a drop vanishes at its landing point), 2.0.8
(prettier drops: glow, bright core, haloed head, varied length and opacity), 2.0.6
(rain streaks flipped to match the fall direction), 2.0.5 (rain redrawn as slanted
streaks instead of "cubes"; weather layers split along SOLID lines), 2.0.4 (review: icons draw without allocating, a shared icon base, dead strings removed), 2.0.3
(interface language follows the system: Russian, Ukrainian, English otherwise), 2.0.2
(a `Deps` composition root, menu and header moved out of the screen), 2.0.1 (code review and
optimisation), 2.0 (SOLID split, `MainActivity` 2,549 → 559 lines), 1.7 (the "Update" key),
1.6 (weather effects).
Full list — [CHANGELOG.md](CHANGELOG.md), summary at the end of this file.

The point: a launcher that **wastes neither RAM nor CPU**. No libraries, no XML
layouts, not a single bitmap — every icon and every background is drawn in code
on a `Canvas`.

| Metric | Value |
|---|---|
| APK size | **70,197 B** (minified release, incl. WebP icon & TV banner) |
| dex size | **95,784 B** after R8 |
| Source | **6,789** lines of Java (55 files), 0 XML layouts |
| External dependencies | **none** (only `android.jar`) |
| Memory on the TV | **PSS ≈ 12.0 MB** (private dirty ≈ 9 MB) |
| Idle CPU | **≈ 0%** (never shows up in `dumpsys cpuinfo`) |
| Vendor `com.kivi.launcher_v2` for comparison | ≈ 90 MB RSS |
| Free RAM after the swap | ≈ 253 MB (was ≈ 45 MB) |
| minSdk / targetSdk | 21 / 23 |
| License | MIT |

## Screenshots

**Home screen** — weather, rates (USD/UAH, EUR/UAH, BTC/USD, ETH/USD), clock and date,
quick-access tiles and the app grid:

![Home screen](docs/screenshots/home.png)

**Edit mode** — cards get a frame, OK opens the app menu instead of launching:

![Edit mode](docs/screenshots/edit-mode.png)

**App menu** — hide or bring back to the home screen (uninstalling from the home screen remote is disabled):

![App menu](docs/screenshots/app-menu.png)

**Signal source panel** — opened by the TV/HDMI tile:

![Source panel](docs/screenshots/source-panel.png)


## Features

**Home screen**
- Header: screen title, network indicator, weather, currency rates, clock and date.
- Background drawn in code: live aurora — 20 pre-rendered frames, 15 updates per second,
  cross-fade between frames, cached at 1/8 resolution, colour smoothing —
  the screen blits a ready bitmap instead of recomputing gradients every frame.
- Six shortcut tiles: **TV, HDMI, Settings, Android, Picture, Files**
  (package/activity of each lives in the `TILES` array).
- Focus highlight is "glass": blue fill, white rim, white label (label colour comes
  from a `ColorStateList`, otherwise it is unreadable on the highlight).

**App grid**
- 5 columns, alphabetical order, two-line labels.
- Hide and restore apps via `SharedPreferences` (`minihome/hidden`), a
  "Hidden: N" chip and a dedicated hidden-apps menu.
- Uninstalling apps from the home screen remote is disabled to prevent accidental removal.
- **Edit mode** — the button next to the section title: cards get a coloured frame and
  OK opens the app menu instead of launching; exit with "Done", BACK or MENU.
- Holding OK on a card (≈650 ms) opens the same menu.

**Network state**
- Three code-drawn icons: **RJ45** (wired), Wi-Fi arcs, crossed circle (offline).
  Refreshed once a minute.

**Weather and rates**
- Weather: condition icon + temperature, refreshed at most hourly; keeps the last
  known value when the network is down.
- Rates: USD/UAH, EUR/UAH, BTC/USD, ETH/USD — every 3.5 hours, rounded to cents.
  Currency icons are drawn in code as well (a stroked "B", a diamond for Ethereum).
- Weather effects live in the same background frame: rain, snow and sun are drawn as
  particles without anti-aliasing, so they cost no extra redraw. The snow season is
  date-based (24 December — 14 January); on other days the effect comes from the forecast.
- The **"Update"** key in the vendor TV panel forces a refresh of weather and rates,
  ignoring the usual TTLs (one hour and 3.5 hours), and never opens Android settings.

**Localisation**
- Russian, Ukrainian and English, chosen from the system locale.

**SOURCE key and picture panel**
- The remote's SOURCE key reaches Android as keycode 255 ("unknown key") and is handled by
  an accessibility service. In the current setup the launcher's own service
  (`SourceKeyService`) is **disabled**: the key is served by the vendor panel
  `com.wezom.kiviremoteserver`, which is what you see on screen.
- The "Update" (flame) key inside that panel is patched on the TV: instead of Android
  settings it sends the launcher the intent `com.minihome.tv.action.REFRESH`, so the
  launcher re-reads weather and rates without recreating its screen.
- The launcher's own picture panel (`PicturePanelActivity`) ships in the APK as a fallback
  but is not exposed: backlight, brightness, contrast, saturation, sharpness and hue go
  through the vendor API `com.mstar.android.tvapi.common.PictureManager` (by reflection).

## Install

```bash
# 1. Build it (see "Build") or grab the APK from Releases
# 2. Push it to the TV
adb connect 192.168.1.214:5555
adb install -r MiniHome.apk
adb shell am start -n com.minihome.tv/.MainActivity
```

Details, checks and rollback: [docs/INSTALL.md](docs/INSTALL.md).
Internals, metrics and pitfalls: [docs/FEATURES.md](docs/FEATURES.md).

## Making it the default launcher (and binding the remote's HOME key)

The order below is verified on this firmware. Setting `home_activity` alone is
**not enough** — the value is stored, but the HOME key keeps opening the old launcher.

```bash
A=192.168.1.214:5555

# 1. Make sure the launcher renders
adb -s $A shell am start -n com.minihome.tv/.MainActivity

# 2. Disable the vendor launcher — disable, do not uninstall
adb -s $A shell "su root pm disable --user 0 com.kivi.launcher_v2"
adb -s $A shell "su root pm disable --user 0 com.wezom.kivilauncher"   # if present

# 3. Point the home activity at KiviLite
adb -s $A shell "settings put global home_activity com.minihome.tv/.MainActivity"

# 4. Reboot
adb -s $A shell "su root reboot"
```

Verify after boot:

```bash
adb -s $A shell "dumpsys activity activities | grep -i category.HOME"   # should be KiviLite
adb -s $A shell "input keyevent 3"                                      # HOME opens KiviLite
```

One-command rollback (the launcher stays installed):

```bash
adb -s $A shell "su root pm enable --user 0 com.kivi.launcher_v2"   # + reboot
```

Three things that will bite you:

1. **No other enabled package may declare a HOME activity**, or it wins the HOME
   resolution (keep `tv.fun.guide` disabled).
2. **The boot animation never goes away** until `service.launcher.visible=1` is set:
   the ROM waits for that flag from *its* launcher, and a third-party one never sets it.
   Fix: `adb shell "su root setprop service.launcher.visible 1"` (or in a boot script).
3. Disable the vendor launcher instead of uninstalling it — rollback is one command.

## Remote control

| Key | Action |
|---|---|
| D-pad | Move between tiles and app cards |
| OK | Launch app / enter a mode |
| OK (hold ≈650 ms) | App menu: uninstall, hide, restore |
| MENU | Toggle edit mode |
| BACK | Leave edit mode |
| SOURCE | Vendor TV panel; its "Update" key refreshes the launcher's weather and rates |

## Build

You need JDK 8+ and the Android SDK (build-tools with `aapt2`, `d8`, `zipalign`,
`apksigner`). No Gradle — a single script does the job:

```powershell
# Edit the JDK / Android SDK / keystore paths at the top of build.ps1
powershell -ExecutionPolicy Bypass -File build.ps1
# → MiniHome.apk
```

Bring your own signing key:

```bash
keytool -genkeypair -keystore my.keystore -alias lite -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass <pass> -keypass <pass> -dname "CN=KiviLite"
```

## Project layout

```
AndroidManifest.xml                     HOME activity, SOURCE service, permissions
build.ps1                               build: aapt2 → javac → d8 → zipalign → apksigner
res/drawable-xhdpi/                     launcher icon (96×96) and Android TV banner (320×180), WebP
res/values/strings.xml                  app name and service description
res/xml/source_keys.xml                 accessibility service config (key filtering)
src/com/minihome/tv/Deps.java           root composition root (0 package cycles)
src/com/minihome/tv/MainActivity.java   home screen MVC controller
src/com/minihome/tv/core/               styling (Style), labels (Texts), sources (Sources), AppLauncher
src/com/minihome/tv/model/              plain data: AppEntry
src/com/minihome/tv/data/               AppCatalog, HiddenApps, IconCache, LabelResolver;
                                        InstalledAppCatalog, PrefsHiddenApps, AppIconCache, CachedRepository
src/com/minihome/tv/net/                HttpClient / Http (transport), NetStatus / AndroidNetStatus
src/com/minihome/tv/picture/            PictureRepository (MStar DB/API model), PicturePanelView (MD3 view)
src/com/minihome/tv/weather/            Weather, WeatherSource, OpenMeteoSource, WeatherEffects, WeatherRepository
src/com/minihome/tv/rates/              Rates, RatesSource, HttpRatesSource, RatesRepository
src/com/minihome/tv/fx/                  WeatherLayer — weather-layer contract; SunLayer — sun;
                                          Precipitation — snow and rain; WeatherBackground — aurora background
src/com/minihome/tv/ui/                  HomeScreen (layout), HeaderBar (header), HomeGrid (grid),
                                        AppGridAdapter (cards), AppMenu (menus), IconView (shared icon base),
                                        CoinIcon, TileIcon, WeatherIcon, NetIcon, FocusFx (focus highlight)
src/com/minihome/tv/PicturePanelActivity.java  picture panel (vendor API; not exposed)
src/com/minihome/tv/SourceKeyService.java      SOURCE key interception service (currently disabled)
src/com/minihome/tv/ApiProbeActivity.java      one-shot vendor API probe into /sdcard
docs/INSTALL.md                         install, HOME binding, rollback
docs/FEATURES.md                        features, metrics and pitfalls in depth
```

## Pitfalls found along the way (verified on hardware)

- **`GridView` never delivers a long press to the child card** — the card's
  `OnLongClickListener` is not called. The working combo is
  `GridView.setOnItemLongClickListener` plus a 650 ms timer in the card's `OnKeyListener`.
- **"Highlight is sometimes translucent, sometimes blue"** — `GridView` marks the item
  as `selected`, while the `StateListDrawable`/`ColorStateList` only handled `focused`.
- **Focusable children break `OnItemClickListener`** — attach the click listener to the
  item itself inside `getView()`.
- **`adb pull` needs a native path** (`C:/...`); a POSIX path like `/c/...` is rejected.
- Inspecting the UI without eyes: `uiautomator dump` (texts and bounds), `screencap`
  and pixel analysis of the frame (highlight colour, drawn icons).

## License

MIT — see [LICENSE](LICENSE).

Not affiliated with LG, Kivi, Funshion or MStar; those names appear only to describe
compatibility. All trademarks belong to their owners.

## What's new in version 2.0.2

- **`core/Deps` composition root.** The screen no longer instantiates implementations itself:
  `AndroidNetStatus`, `InstalledAppCatalog`, `PrefsHiddenApps`, `OpenMeteoSource` and
  `HttpRatesSource` are wired in one place, and only interfaces go out.
- **`ui/AppMenu`** — the context menu and the hidden-apps list moved out of `MainActivity`:
  the screen asks to show the menu and receives "list changed" or an error message.
- **`ui/HeaderBar`** — rates, weather, network, clock and date live in a separate view;
  `HomeScreen` shrank from 309 to 216 lines.
- Small things: unused imports removed, label sorting via `Locale.ROOT`, `setRates` without
  a wrapper array.
- Verified on the TV: card menu (delete/hide/cancel), "Приховані програми" list, restoring an
  app, hidden-item menu. Timings within noise: cold start 0.81–1.18 s, PSS 12.4–12.9 MB.

## What's new in version 2.0.1

- **Code review.** `WeatherRepository` and `RatesRepository` were near-copies: the shared part
  (cache, TTL, worker thread, `Handler`) moved to `data/CachedRepository<T>`; a subclass only
  implements `load/store/fetch/stamp`.
- **Dependency inversion fixed:** the screen no longer casts `AppCatalog` to
  `InstalledAppCatalog` to reach `PackageManager` — the adapter takes it from `Context`.
- **Less redundant work:** app labels are cached per package, and toggling edit mode no longer
  drops the icon cache.
- **`Http.CACHE` is thread-safe** (`ConcurrentHashMap`): weather and rates fetch in parallel.
- Verified on the TV: cold start 781 ms, PSS 13,144 KB (was 13,628 KB), release
  `versionCode=201`, APK 49,623 B.

## What's new in version 2.0

- **The launcher is split along SOLID principles.** `MainActivity.java` shrank from 2,549 to
  559 lines: the screen only wires parts together and reacts to input; everything else lives
  in its own class.
  - **S** — one job per class: `Style` is styling only, `Texts` labels only, `InstalledAppCatalog`
    the app list only, `WeatherRepository` weather only, `WeatherBackground` the background only,
    `HomeGrid` the grid only, `AppGridAdapter` the cards only.
  - **O** — a new data source (another weather or rate feed) is a new `WeatherSource` /
    `RatesSource` implementation, a new list flavour is a new `AppCatalog`; existing classes
    stay untouched.
  - **L** — `WeatherBackground` is a standalone `Drawable` now: it reads density from its
    `Context`, so it behaves the same anywhere it is attached.
  - **I** — narrow interfaces: `NetStatus`, `AppCatalog`, `HiddenApps`, `WeatherRepository`,
    `RatesRepository`, `HomeScreen.Host`, `HomeGrid.Host`, `AppGridAdapter.Host`.
  - **D** — code depends on interfaces, not implementations: `core/Deps` wires the network,
    catalog, hidden-store and repositories, so a source can be swapped without touching the screen.
- Behaviour is unchanged: grid, scrolling, icons, snow/rain, hidden menu, OK-key edit mode.
- Verified on the TV at 192.168.1.214: launch, two card rows, DOWN into the grid and UP to the
  tiles, edit mode with MENU, exit with BACK, app menu on a long OK, precipitation switching.
  APK 49,622 B, dex 70,268 B, `versionCode=202`, `versionName=2.0.2` (release build on the TV).

## What's new in version 1.7

- **The "Update" key** (flame icon in the vendor TV panel) no longer opens Android settings:
  it sends the launcher `com.minihome.tv.action.REFRESH`; the launcher refreshes weather and
  rates and stays on screen.
- **Dead code removed**: nine unused fields and methods; the debug dex went from 86,240 to
  82,792 bytes.
- **The minified release build was rebuilt and installed on the TV**: APK 45,525 B, dex
  65,204 B; the `ApiProbeActivity` probe is not part of the release.

### 1.6
- **Weather effects** are drawn inside the background frame: snow, rain, sun; the snow season
  is date-based, raindrops tilt along their motion and the tail matches the fall vector.
- **Outlines** on weather/network icons and the top row of text (2.5 dp) keep them readable
  on a light background; the cost is about 1 pp of one CPU core.

### 1.5
- **Larger focus**: tiles by 8 %, app cards by 6 %, applied instantly
  (`setScaleX/setScaleY`, no animation), growing downwards so neighbours do not shift.

### 1.4
- **Live aurora**: 20 pre-rendered frames, 15 switches per second; the load is proportional
  to the redraw rate, not to the number of bands.
- **Background cache at 1/8 resolution**, colour smoothing, bands extended past the bottom edge.

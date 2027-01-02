# История версий

## 2.0.21 — 2027-01-02

Восстановлено качество фонового северного сияния (без отката остальных изменений 2.0.20):

- **`fx/WeatherBackground`**:
  - `makeFrame()` возвращён с `Bitmap.Config.RGB_565` на **`Bitmap.Config.ARGB_8888`** — убран 16-битный бандинг на тёмных градиентах сияния при 8× растяжении на экран `1920×1080`.
  - В `drawPaint` возвращён `Paint.ANTI_ALIAS_FLAG` (`ANTI_ALIAS_FLAG | FILTER_BITMAP_FLAG | DITHER_FLAG`).
- **Сборка**: `versionCode=221`, `classes.dex` 95 784 Б, APK 70 197 Б, `javac -Xlint -Werror`, `apksigner verify` (v1 + v2) и `aapt2 dump badging` OK.

## 2.0.20 — 2027-01-02

Сквозная ревизия всех 54 Java-файлов (правки в 25 файлах), `AndroidManifest.xml`, R8 и сборки на ошибки, нелогичности, гонки, оптимизацию и соответствие требованиям Google по дизайну (MD3 for TV / D-pad / TalkBack) и кодингу (Google Java Style):

- **Ошибки, гонки и регрессии**:
  - Восстановлена обработка `ACTION_REFRESH` (`com.minihome.tv.action.REFRESH`) и `onNewIntent()` в `MainActivity` — кнопка «Обновить» на вендорской панели Kivi снова принудительно обновляет погоду и курсы (регрессия с 2.0.15).
  - Исправлен баг `+999°` в `MainActivity.showWeather()` при `!w.hasData()` (`Weather.NO_TEMP = 999`); без данных капсула погоды скрывается (`View.GONE`), при этом сезонный снег сохраняется через `WeatherEffects.forCode(-1)`.
  - Устранена гонка `Bitmap.recycle()` в `WeatherBackground` (`scheduleRecycle()` в том же FIFO `FRAME_EXEC`, проверка `isRecycled()` и отмены кадра); при ошибках создания спрайтов `FireworksLayer`, `GlassDrops`, `Precipitation` корректно освобождают уже созданные `Bitmap`.
  - В `CachedRepository` исправлен «вечно свежий» кэш при переводе часов ТВ назад (`age >= 0L`), поля `current`/`sink` стали `volatile`, счётчик потоков — `AtomicInteger`.
  - В `AndroidNetStatus` (API 23+) добавлена проверка `NET_CAPABILITY_INTERNET`, в `PrefsHiddenApps` — `getApplicationContext()` и защита от `null`, в `TvAppLauncher` — null/bounds-проверки.
  - В `TileIcon` (значок «Приложения») включён `Paint.Style.STROKE` на время рисования антенн робота — ранее при `FILL` линии антенн не рисовались.
  - В `Style.chipCard()` и `buildEditCard()` состояния `StateListDrawable` получают отдельные `newDrawable()`, чтобы не делить мутабельное состояние одного `Drawable`.
  - В `PictureRepository.nudge()` подсветка (`TvPictureManager.setBacklight`) больше не блокируется при `pm == null`; добавлены синхронизация `values`, `volatile srcType/modeType` и безопасные `getColumnIndex() >= 0`.
  - Устранено двойное открытие контекстного меню при удержании `OK` в `AppGridAdapter`; `MainActivity.pkgReceiver` игнорирует `ACTION_PACKAGE_REMOVED` с `EXTRA_REPLACING`.
- **Оптимизация (0 аллокаций в горячих путях)**:
  - `WeatherBackground.draw()` больше не создаёт `new Path()` в fallback (0 аллокаций в `draw()/onDraw()/step()` по всей кодовой базе).
  - `GlassDrops` кэширует цвет каустики неподвижных капель (`tRefrColor`/`tRefrGen`) на кадр сияния; `Precipitation` дедуплицирует `paint.setAlpha()`, распределяет группы `(index * GROUPS) / count` и исправляет `respawnOffset()` для снега (24 dp вместо 240 dp).
  - `PicturePanelView` переведена на `Style.panelRowCard()` (`StateListDrawable`) — 0 аллокаций `LayerDrawable`/`GradientDrawable` при переключении фокуса; `HomeScreen` переиспользует общие `tileOutline` и `tileFocus`; `HomeGrid` переиспользует `focusTask`/`focusChildTask`.
  - `MainActivity.rescheduleBgTick(force)` не сбрасывает бегущий таймер анимации на минутном тике, `onLayoutChange` постит `fitRowsTask` вместо синхронного `fitRows()` внутри layout pass; `onDestroy()` чистит коллбэки `Handler` и `grid`.
- **Дизайн Google TV / MD3 / A11y и Google Java Style**:
  - Самозамыкание D-pad-фокуса на крайних элементах: верхние плитки, `hiddenChip`, все строки `PicturePanelView` (влево/вправо/верх/низ).
  - TalkBack: декоративные/дочерние view помечены `IMPORTANT_FOR_ACCESSIBILITY_NO`, описания `HeaderBar` обновляются в `refreshLocale()`.
  - Локализованная сортировка приложений (`Collator` по `Texts.locale()`) в `InstalledAppCatalog` и `AppMenu.showHiddenList()`; проверка `isFinishing() || isDestroyed()` в `AppMenu` и `PicturePanelActivity`.
  - Единые константы вместо магических чисел (`NetStatus.NONE/ETHERNET/WIFI`, `WeatherEffects.isSun/isRain/isSnow/isStorm`, `PicturePanelActivity.KEY_SOURCE_TV`, `StandardCharsets.UTF_8`, `Calendar.DECEMBER/JANUARY`); удалены мёртвые `TYPE_PEONY`, `mvar`, `backdrop`, `Holder.lastScale` и неиспользуемое `WRITE_SECURE_SETTINGS` из `AndroidManifest.xml`.
  - Строгая проверка `javac -Xlint:deprecation,unchecked,fallthrough,empty,finally,overrides -Werror`: 0 предупреждений.
- **Уменьшение APK (−36.9%), RAM и CPU**:
  - **APK**: `111 226 → 70 197 Б` (−41 029 Б / −36.9%), `classes.dex`: `100 836 → 95 808 Б` (−5 028 Б / −5.0%):
    - `ic_launcher` (`9 321 → 2 942 Б`) и `tv_banner` (`34 006 → 4 806 Б`) переведены из PNG-32 в WebP (q=82, method=6, visPSNR 38.0 / 41.6 dB; −35 579 Б).
    - В `build-release.sh`: `javac -g:none`, `aapt2 optimize --shorten-resource-paths --collapse-resource-names --deduplicate-entry-values`, перепаковка ZIP с deflate 9 (STORED для `resources.arsc` и `.webp`, детерминированные заголовки) и `apksigner` v1+v2 без лишних v3/v4/idsig (провал ниже 4096-байтного порога APK Signing Block).
    - В `r8-rules.pro`: сужены `-keep` точек входа до `<init>()`, добавлены `-repackageclasses ''` и `-allowaccessmodification`.
    - Вынесена общая фабрика пулов `core/Threads.java`; из `PictureRepository` и `SourceKeyService` убрана запись отладочных файлов (`picpanel.txt`/`sourcekey.txt`) на флеш ТВ.
  - **RAM**:
    - `WeatherBackground.makeFrame()`: кадры сияния переведены с `ARGB_8888` на `RGB_565` (−50% RAM и GPU texture bandwidth на Mali-450: 2.59 → 1.30 МБ на 20 кадров; при статичных слоях в памяти держатся только 2 активных кадра вместо всех 20).
    - `MainActivity.onTrimMemory()`: при уходе в фон (`>= TRIM_MEMORY_UI_HIDDEN`) освобождаются кадры фона (`screen.background().release()`), а `icons.clear()` очищается только при реальном дефиците памяти (`RUNNING_LOW`/`RUNNING_CRITICAL`/`>= BACKGROUND`).
    - `Precipitation.makeFlake()`: спрайты снежинок переведены в `ALPHA_8` (−75% RAM) с окраской через `Style.tint()`.
    - `FireworksLayer`: 6 битмапов вспышек `flashGlow` (`64×64 ARGB_8888`, 98 КБ) заменены на один `ALPHA_8` `flashMask` (4 КБ, −96% RAM).
    - `GlassDrops`: удалён буфер `int[240*135] backdropPixels` (−130 КБ RAM) и копирование 32 400 пикселей на UI-потоке каждые 594 мс — каустика берёт ~15 точек через `cachedBackdrop.getPixel()` при смене `backdropGen`.
    - `AppIconCache`: ужесточён порог даунскейла иконок до строгого `w <= maxPx && h <= maxPx` (78 dp).
    - Все фоновые пулы (`CachedRepository`, `PictureRepository`, `WeatherBackground`) переведены на `Threads.pool()` с `allowCoreThreadTimeOut(true)` — 0 висящих потоков и их стеков в простое.
  - **CPU / GPU**:
    - `GlassDrops` и `Precipitation`: `Paint.FILTER_BITMAP_FLAG` задаётся в конструкторе вместо переключений в кадре, добавлен батчинг `lastAlpha`.
    - `PictureRepository`: кэширование `Method[] nudgeMethods` (без повторного `Class.forName`/`getMethod`), `saveCached()` перенесён с UI-потока в фоновый `flushTask` с 80 мс debounce.
    - `WeatherBackground`: при статичных слоях не запускает бегущий тик анимации.
- **Сборка**:
  - `versionCode=220`, `classes.dex` 95 808 Б, APK 70 197 Б (55 файлов, 6 789 строк, 0 циклов пакетов, 0 unused imports, 0 dead private members, 0 аллокаций в `draw()/step()`), `apksigner verify` (v1 + v2) и `aapt2 dump badging` OK.

## 2.0.19 — 2026-12-31

Оптимизация рендеринга, запуска, кэшей и перерисовок UI (без изменения логики, костяка системы и живого фона):

- **Адаптивная частота кадров и полный `release()` (`fx/WeatherLayer`, `fx/DropSurface`, `fx/WeatherBackground`, `fx/SunLayer`, `fx/Precipitation`, `fx/FireworksLayer`)**:
  - `WeatherLayer.isAnimated()` разделяет статичные слои (`SunLayer`) и анимированные (`Precipitation`, `FireworksLayer`): в ясную погоду и без осадков цикл переходит на спокойный ритм `198 мс` (~5 FPS вместо 30 FPS — в 6× меньше перерисовок) с мгновенным переключением обратно на `33 мс` при смене погоды или включении салюта.
  - `SunLayer` кэширует `LinearGradient` / `RadialGradient` при изменении размера экрана (0 аллокаций шейдеров в `draw()`).
  - `WeatherBackground`: предвычислены массивы остановок градиентов, пул фонового рендера `ExecutorService` (`FRAME_EXEC`), `release()` освобождает кадры сияния и спрайты всех слоёв и `holidayOverlay`.
- **Ускорение дождя, снега и капель на стекле (`fx/GlassDrops`, `fx/Precipitation`)**:
  - `GlassDrops`: кэширование пикселей уменьшенного кадра фона (`int[] backdropPixels`) вместо `Bitmap.getPixel()` (JNI) на каждую каустику; `Math.sqrt` вместо `Math.hypot` при слиянии; `microDrop` уменьшен 18×18 → 13×13; `release()` освобождает все служебные Bitmap.
  - `Precipitation`: переход на SoA-массивы и группировка частиц подряд по спрайтам (`(i * GROUPS) / count`) — линейный `draw()` без ветвлений и смены текстур; `release()` освобождает спрайты.
- **Ускорение запуска, сети и кэшей (`MainActivity`, `Deps`, `data/InstalledAppCatalog`, `data/AppIconCache`, `data/PrefsHiddenApps`, `data/CachedRepository`, `net/AndroidNetStatus`, `net/Http`)**:
  - Убран системный фон окна (`window.setBackgroundDrawable(null)`) — минус один полноэкранный overdraw-слой на каждом кадре.
  - `MainActivity`: убрана повторная инициализация на первом `onResume()` после `onCreate()`, переиспользуемые `Runnable` (`fitRowsTask`), устранён двойной `notifyDataSetChanged()` при входе в режим редактирования.
  - `InstalledAppCatalog`: кэш готового отсортированного списка (инвалидация только по `PACKAGE_ADDED/REMOVED/REPLACED`), без лишних IPC в `PackageManager`.
  - `AppIconCache`: даунскейл слишком крупных растровых иконок до `78 dp` — меньше RAM и нагрузка на текстурный атлас Mali-450.
  - `PrefsHiddenApps`: неблокирующий `apply()` вместо `commit()`.
  - `CachedRepository`: проверка свежести TTL до обращения к `net.online()`.
  - `AndroidNetStatus`: кэшированный `ConnectivityManager`, чтение `/sys/class/net/eth0/carrier` через `FileInputStream` (1 байт вместо 8 КБ `BufferedReader`).
  - `Http`: буфер 4 КБ и `StandardCharsets.UTF_8`.
- **Оптимизация UI-слоя (`ui/AppGridAdapter`, `ui/HeaderBar`, `ui/HomeScreen`, `ui/WeatherIcon`, `ui/NetIcon`, `ui/TileIcon`, `ui/FocusFx`, `core/Style`)**:
  - Убран `LAYER_TYPE_SOFTWARE` + `setShadowLayer` у `WeatherIcon` и `NetIcon` (устранены софт-буферы и GPU-аплоады); предвычислены `RAY_COS/RAY_SIN` для солнца, путь шестерёнки и `FontMetrics` HDMI кэшируются в `onSizeChanged()`.
  - Дедупликация обновлений в `HeaderBar`, `HomeScreen` и `AppGridAdapter` (без лишних `setText`/`setTextColor`/`setScale`/`setVisibility`).
  - `Style`: `LayerDrawable` для плиток и фокуса сокращены с 3 слоёв до 2 (рамка совмещена со слоем тонального блика).
  - `FocusFx`: общий `PILL_OUTLINE`, переиспользуемые `ViewOutlineProvider` и `OnFocusChangeListener` для ряда плиток.
- **Замеры на ТВ (`192.168.1.214:5555`, Android 6.0.1, Mali-450)**:
  - `versionCode=219`, `classes.dex` 98 256 Б, APK 111 226 Б (54 файла, 6 544 строки, 0 циклов пакетов, 0 deprecation), `apksigner verify` OK.
  - Холодный старт (`am start -S -W`): **1 247 мс → 856–968 мс** (−28…31 %).
  - Дождь (`e=2`): **Janky frames 5.79 % (7) → 2.46 % (3)**, `p90 15 мс`, `p95 16 мс`, `Missed Vsync: 0`, `Slow UI: 0`.
  - Ясно/солнце (`e=1`): **120 → 20 кадров / 4 с** (~5 FPS, в 6× меньше перерисовок), `0 % jank`, `p90/p95/p99 8 мс`.
  - Снег (`e=3`): **0 % jank**, `p90 10 мс`, `p95/p99 11 мс`, `Missed Vsync: 0`.
  - Память (Heap Size): **13 137 → 12 652 КБ** (−485 КБ).

## 2.0.18 — 2026-12-31

Новогодний фейерверк 1 января на весь день:

- **Слой салюта (`fx/FireworksLayer`)**: новый независимый `WeatherLayer` без сторонних библиотек — до 4 одновременных ракет со светящимся золотистым хвостом и 4 видами залпов (пион, двойное концентрическое кольцо, золотая ива, мерцающий стробоскоп) в 6 цветах с мягкой вспышкой на небе. Спрайты ореолов пререндерены лениво (0 байт Bitmap-памяти и 0% CPU в обычные дни), 0 аллокаций в `step()`/`draw()`.
- **Праздничный оверлей (`fx/WeatherBackground`, `weather/WeatherEffects`, `Deps`, `MainActivity`)**: `WeatherEffects.isNewYearDay()` включает салют **поверх текущей погоды/снега** ровно 1 января с `00:00` до `23:59`; переключение происходит автоматически по системному `ACTION_TIME_TICK` (без перезапуска лаунчера). Для проверки по ADB добавлен флаг `am broadcast -a com.minihome.tv.WX --ei fw 1|0|-1` (защищён `DUMP`).
- **Проверка на ТВ (`192.168.1.214:5555`)**: `versionCode=218`, `classes.dex` 95 216 Б, APK 107 131 Б (54 файла, 6 251 строка, 0 циклов пакетов, 0 deprecation), `apksigner verify` OK; `dumpsys gfxinfo` на Mali-450 при одновременном снеге и салюте: `p90 18 мс`, `p95 19 мс`, `p99 23 мс`, `Missed Vsync: 0`.

## 2.0.17 — 2026-12-31

Исправление отображения минут на часах на Android 6.0.1:

- **Часы (`ui/HeaderBar`, `picture/PicturePanelView`)**: удалён `setFontFeatureSettings("tnum")`, добавленный в 2.0.15 — в Android 6.0.1 (Minikin/HarfBuzz) этот OpenType-флаг ломал измерение ширины `TextView` после двоеточия (часы сжимались с 245 до 167 px и обрезали минуты). Добавлены `setSingleLine(true)` и явные `WRAP_CONTENT`-параметры; у Roboto цифры и без `tnum` имеют табличную ширину.
- **Проверка на ТВ (`192.168.1.214:5555`)**: `versionCode=217`, `classes.dex` 88 780 Б, APK 103 034 Б (53 файла, 5 775 строк, 0 deprecation), `apksigner verify` OK; на реальном кадре видны все 5 символов (`19:09`, пиксели `1611..1841` внутри `[1603..1848]`), системный `ACTION_TIME_TICK` сам перевёл время `19:09` → `19:10`.

## 2.0.16 — 2026-12-31

Внедрение оставшихся рекомендаций Google Android TV App Quality, Security и Performance:

- **Каталог приложений Android TV (`data/InstalledAppCatalog`, `model/AppEntry`, `core/TvAppLauncher`)**: добавлена поддержка `CATEGORY_LEANBACK_LAUNCHER` (в приоритете для ТВ-активностей) с дедупликацией по пакету и запуском через соответствующую категорию — «чистые» Android TV-приложения теперь гарантированно попадают в сетку.
- **Сеть без deprecation (`net/NetStatus`, `net/AndroidNetStatus`, `MainActivity`)**: полный переход с устаревших `NetworkInfo` / `CONNECTIVITY_ACTION` на `ConnectivityManager.NetworkCallback` и `NetworkCapabilities` (API 21+, нативно для Android 6.0.1); **0 предупреждений** `javac -Xlint:deprecation -Werror` по всему проекту.
- **Системные часы и смена локали (`MainActivity`, `ui/HomeScreen`, `AndroidManifest.xml`)**: убран 15-секундный таймер-опрос — часы обновляются по системному `ACTION_TIME_TICK` ровно в `:00` каждой минуты, а `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_LOCALE_CHANGED` и `onConfigurationChanged` перестраивают форматы и подписи на лету без перезапуска.
- **Обновление пакетов (`MainActivity`, `data/IconCache`, `data/AppIconCache`, `data/AppCatalog`, `ui/AppGridAdapter`)**: добавлена обработка `ACTION_PACKAGE_REPLACED` с точечной инвалидацией кэша значков, меток и карточек сетки.
- **Безопасность и телеметрия сети (`AndroidManifest.xml`, `net/Http`)**: явно запрещён незашифрованный трафик (`android:usesCleartextTraffic="false"`), добавлено тегирование сокетов `TrafficStats.setThreadStatsTag` / `clearThreadStatsTag`.
- **Пульты и системный отклик (`ui/HomeScreen`, `ui/AppGridAdapter`, `picture/PicturePanelView`, `PicturePanelActivity`, `MainActivity`)**: сквозная поддержка `KEYCODE_NUMPAD_ENTER` и стандартный звуковой отклик `playSoundEffect(SoundEffectConstants.*)` при ручных перехватах навигации и меню.
- **Сборка и проверка**: `versionCode=216`, `classes.dex` 88 792 Б, APK 103 034 Б (53 файла, 5 773 строки, 0 циклов пакетов, 0 deprecation), 18/18 маркеров R8, `apksigner verify` OK, установлен на ТВ `192.168.1.214:5555`.

## 2.0.15 — 2026-12-31

Приведение приложения к рекомендациям Google (MD3 for TV, Android TV Engineering), SOLID и строгому MVC — без изменения логики, костяка системы и живого фона.

- **MD3 for TV и Android TV UI**:
  - **Панель изображения (`picture/PicturePanelView`, `PicturePanelActivity`)**: полностью переведена на общие токены `core/Style` (MD3 Dark Surface Container `20 dp`, `14 dp` строки, единый `2.5 dp` Focus Ring, шрифты `sans-serif-medium`, подсказка `14 sp`, табличные цифры `tnum`).
  - **Иконка и TV-баннер (`res/drawable-xhdpi/ic_launcher.png`, `tv_banner.png`, `AndroidManifest.xml`)**: 4×-сглаженные PNG-32 ресурсы в фирменной палитре KiviLite (`96×96` и `320×180`), объявлены `android:icon`, `android:banner`, `uses-feature touchscreen=false` и `leanback=false`.
  - **Доступность, типографика и фокус (`ui/HeaderBar`, `ui/HomeScreen`, `ui/AppGridAdapter`)**: табличные цифры (`setFontFeatureSettings("tnum")`) для часов, описания `setContentDescription` для шапки, карточек и панели изображения, явные цепочки фокуса `setNextFocusLeft/Right/Up`.
- **Android Engineering и безопасность**:
  - **Манифест и бродкасты**: `PicturePanelActivity` переведена в `android:exported="false"`, отладочные `com.minihome.tv.WX` / `NET_REFRESH` защищены правом `android.permission.DUMP`.
  - **Ресурсы, память и потоки**: `org.json` вместо ручного regex-парсинга в `OpenMeteoSource` и `HttpRatesSource`; `try-with-resources` и `ExecutorService` в `CachedRepository`, `PictureRepository` (свёртка частых нажатий без блокировки UI-потока) и `SourceKeyService`; освобождение битмапов фона `WeatherBackground.release()` и кэша иконок в `onDestroy()` / `onTrimMemory()`; замена устаревших `View.setBackgroundDrawable` на `setBackground`; удаление утекавшей статической ссылки `PicturePanelActivity.instance`.
  - **Секреты вне git (`build-release.sh`, `.gitignore`)**: пароль keystore вынесен из скрипта сборки в переменную `KS_PASS` / локальный файл `.keystore.pass`.
- **SOLID и MVC**:
  - **0 циклов пакетов (чистый DAG)**: точка сборки `Deps` вынесена в корень `com.minihome.tv.Deps` (устранены циклы `core ↔ data` и `core ↔ fx`).
  - **SRP + MVC**: монолит `PicturePanelActivity` (~608 строк) разбит на `picture/PictureRepository` (Model), `picture/PicturePanelView` (View) и контроллер `PicturePanelActivity` (~140 строк); `AppMenu` и `AppGridAdapter` стали чистыми View (модель `HiddenApps` изменяет только `MainActivity`); `HomeScreen` инкапсулировал `hiddenChip` и внутренний фокус; `WeatherBackground` инкапсулировал `tickAnimation()` / `tickIntervalMs()`.
  - **DIP + ISP**: введены интерфейсы `net/HttpClient` и `data/IconCache` (`AppIconCache`), упрощён `AppGridAdapter.Host`, `InstalledAppCatalog` работает строго с `AppEntry`.
- **Сборка и проверка**: `versionCode=215`, `classes.dex` 84 492 Б, APK 103 034 Б (53 файла, 5 479 строк), 0 предупреждений по UI-deprecation, `aapt badging` и `apksigner verify` подтверждены, APK установлен на ТВ `192.168.1.214:5555`.

## 2.0.14 — 2026-12-30

Уменьшение капель на 30 % и обновление оформления по рекомендациям Google Material Design 3 for TV (без изменения логики, костяка системы и живого фона).

- **Капли на стекле меньше на 30 % (`fx/GlassDrops`)**:
  - Все 5 форм капель (стекающие и сидящие), слой мелкой росы, микро-брызги, ширина бесшовных потёков (`drawBitmapMesh`), шаг штампов и радиусы слияния пропорционально уменьшены на 30 % (`×0.70`), сохранив объём, тень, блик и живую цветную каустику.
- **Оформление по Google Material Design 3 for TV (`core/Style`, `core/Sources`, `ui/FocusFx`, `ui/HeaderBar`, `ui/HomeScreen`, `ui/HomeGrid`, `ui/AppGridAdapter`, `ui/AppMenu`)**:
  - **Тональные поверхности и форма**: MD3 Dark Surface Container (`20 dp` скругления), убраны яркие цветные `3 dp`-рамки верхнего ряда — заменены на мягкий тональный тинт акцента сверху и деликатную `1 dp`-кромку `outlineVariant`; акценты верхнего ряда переведены на пастельную палитру MD3 Dark 80-tone.
  - **Единый MD3 TV Focus Ring**: приподнятая светлая тональная поверхность + верхний световой градиент + чёткое `2.5 dp`-кольцо фокуса; аппаратная тень `elevation = 8 dp` включается только на активном элементе (0 в покое для экономии GPU Mali-450).
  - **MD3 Top App Bar (`ui/HeaderBar`)**: логическая группировка шапки в синхронизированные по высоте (`44 dp`) капсулы (курсы слева, погода и сеть справа), чистая типографика `sans-serif-medium` часов и даты, единая вертикальная ось выравнивания `36 dp` по всему экрану.
  - **Сетка и чип (`ui/HomeScreen`, `ui/HomeGrid`, `ui/AppGridAdapter`, `ui/AppMenu`)**: убран синий разделитель-линия, чип «Приховані: N» оформлен как MD3 Pill Chip, 8dp-сетка отступов и просторные внутренние поля карточек приложений (`78 dp` значок, `17 sp` подпись), диалоги переведены на тёмную тему `Theme_Material_Dialog_Alert`.
- **Сборка и проверка на ТВ**: `versionCode=214`, `classes.dex` 83 460 Б, APK 57 815 Б; живой дождь — 0 missed Vsync, 90-й перцентиль 19 мс, 95-й 20 мс, `FATAL` — 0.

## 2.0.13 — 2026-12-30

Фотореалистичный дождь и капли на стекле.

- **Дождь с тремя планами глубины резкости (`fx/Precipitation`)**:
  - Разделение летящих капель на 3 контрастных плана (дальний туманный, чёткий средний, ближние длинные размытые боке-струи перед стеклом) с индивидуальной воздушной турбулентностью угла и веретенообразным градиентом.
  - Каждая капля и каждая росинка на стекле рождается исключительно в точке касания реально летевшей капли; остальные капли пролетают весь экран.
- **Стеклянные 3D-капли, роса и бесшовные потёки (`fx/GlassDrops`, `fx/BackdropAware`, `fx/WeatherBackground`)**:
  - 5 органических асимметричных форм капель (3 стекающие, 2 сидящие) + лёгкий спрайт росы (`18×18`, до 40 капелек + микро-брызги при ударе).
  - Оптический объём: прозрачный центр, выраженная контактная тень, тёмный перевёрнутый верх, двойной зеркальный блик (дуга + искра) и живая цветная каустика в нижней трети капли (через узкий интерфейс `BackdropAware`, берущий цвет сияния выше капли без аллокаций).
  - Потёки переведены на аппаратную сплошную ленту `Canvas.drawBitmapMesh` (1 GPU-вызов на потёк, без «бус» и стыков) с плавным сужением/высыханием хвоста и редкими микро-капельками в следе.
  - Физика `stick-slip` (рывки/паузы поверхностного натяжения) и слияние: стекающие капли поглощают встречные капли и росу, ускоряясь.
- **Оптимизация рендера (`fx/WeatherBackground`, `MainActivity`)**:
  - Объединён шаг сияния и частиц (`stepMotionFrame`) со строго одним `invalidateSelf()` на кадр; добавлена поддержка фиксации тестового режима `WX` до `e=-1`.
- **Сборка и проверка на ТВ**: `versionCode=213`, `classes.dex` 82 904 Б, APK 57 812 Б; 0 missed Vsync, 90-й перцентиль 17 мс, 95-й 19 мс, `FATAL EXCEPTION` — 0.

## 2.0.12 — 2026-12-30

Дождь на стекле, запрет удаления программ с главного экрана, SOLID-рефакторинг и оптимизация.

- **Дождь и следы на стекле (`fx/DropSurface`, `fx/GlassDrops`, `fx/Precipitation`)**:
  - Уменьшен поворот стекающих по стеклу капель (боковой дрейф `±2.5 px/s` вместо `±18 px/s` — почти вертикальные плавные потёки).
  - Увеличен размер капель на стекле (спрайт `56×72` с безопасным овальным радиусом `0.44×` вместо `26×34`) и ширина мутных полупрозрачных полос-потёков (`0.76×` от ширины капли, до 26 штампов без `Math.sqrt`).
  - Каждая капля на стекле рождается ровно в точке касания головки реально летевшей капли с масштабом от её размера; летевшая капля при этом исчезает, а остальные пролетают весь экран.
- **Безопасность главного экрана (`ui/AppMenu`, `core/Texts`)**: полностью убрана возможность удалять приложения с пульта на главном экране (`ACTION_DELETE` и пункт «Удалить» удалены из меню для видимых и скрытых приложений).
- **SOLID-рефакторинг**:
  - Выделены `fx/DropSurface` + `fx/GlassDrops` (SRP/OCP/DIP), `core/AppLauncher` + `core/TvAppLauncher` (вынесен запуск и MStar DTV-переключение из `MainActivity`), `ui/RowScroller` (разорван цикл `HomeGrid ↔ AppGridAdapter`), `data/LabelResolver` (отвязан `AppMenu` от `PackageManager`), `WeatherBackground` принимает `WeatherLayer[]` из `Deps`.
- **Ревизия и оптимизация**:
  - Исправлен баг грозы в `WeatherIcon` (`sun && !storm` — молния раньше не рисовалась).
  - Убрана гонка потоков по `Paint` в `WeatherBackground` + переиспользуется один `Path` вместо 120 аллокаций.
  - Кэшируется `glassCard` в `Style` и общий `ViewOutlineProvider` в `FocusFx`/`AppGridAdapter` (холодный запуск ускорился до **456 мс**).
  - Объединён опрос CoinGecko (`ids=bitcoin,ethereum`) в 1 запрос; `RatesRepository` сохраняет предыдущие курсы при частичном сбое одного из двух сервисов.
  - Убрано 4-кратное дублирование `Paint`/`Path`/`RectF` в `IconView`; закрыты утечки слушателей в `MainActivity.onDestroy()` и дескриптора `/sys/class/net/eth0/carrier` в `AndroidNetStatus`; очистка кэша иконок выполняется только при смене состава пакетов.
- **Сборка и проверка на ТВ**: `versionCode=212`, `classes.dex` 75 436 Б, APK 53 719 Б; 0 missed Vsync, 90-й перцентиль 14 мс, `FATAL EXCEPTION` — 0.

## 2.0.11 — овалы вместо квадратов, пролёт до низа
- Следы снова круглые: спрайт пятна обрезался краем битмапа (радиус градиента
  0,95 ширины не влезал в 26×34) и читался квадратом. Радиус 0,44 ширины —
  овал целиком внутри битмапа, края мягкие.
- Капля, которая не оставила след, больше не исчезает в середине полёта: она
  пролетает весь экран до нижней кромки. Стекло «срабатывает» только для капли
  со следом (вероятность 0,07 на удар).
- Проверено на ТВ: пятна — овалы с растушёванным краем (крупный план), капли
  видны у самой нижней кромки; jank 0 %, 90-й перцентиль 12 мс, vsync 0, FATAL нет.
- Размер: APK 49 622 Б, dex **74 480 Б**, `versionCode=211`.


## 2.0.10 — следы: мутные пятна и широкие потёки
- Кольца и блики убраны совсем. След — мутное почти прозрачное однородное пятно
  с мягким краем (шрад спрайта строится один раз: плотная середина, никакой яркой
  сердцевины).
- При ударе о «стекло» капля расплющивается: пятно становится шире, подрастает
  и выравнивается до однородного за ~0,25 с.
- Потёк — не линия, а полоса: пятно сползает, штампуя позади себя влажную полосу
  чуть у́же самого пятна (штампы мягкого пятна, 10 точек пути). В конце жизни
  (4 с) всё вместе медленно высыхает за 1,2 с.
- Проверено на ТВ скриншотом тестового дождя: ярких колец нет, пятна мягкие,
  полосы широкие; плитки и текст читаются. Под дождём jank 0 %, 90-й перцентиль
  12 мс, vsync 0, FATAL нет.
- Размер: APK 49 620 Б, dex **74 456 Б**, `versionCode=210`.


## 2.0.9 — следы синхронизированы с каплями
- Капля теперь долетает до своей высоты «стекла» (0,18–0,90 высоты экрана) и
  исчезает именно там, а в точке падения рождается след — раньше следы
  появлялись сами по себе, отдельно от капель.
- След перерисован: вместо мокрого пятна — контур капли (кольцо); яркий блик
  внутри гаснет за полсекунды. Контур хаотично сползает вниз (дрейф по
  горизонтали до 18 точек/с, сползание 8–22 точки/с), оставляя тонкий влажный
  путь позади себя (до 12 точек через каждые 8 точек пути), затем всё вместе
  медленно высыхает в течение 1,2 с. Жизнь следа 4 с, до 20 следов одновременно.
- Проверено на ТВ скриншотом тестового дождя: кольца с дорожками у концов
  струй, ярких пятен нет; под дождём jank 1,08 %, 90-й перцентиль 13 мс,
  vsync 0, FATAL нет.
- Размер: APK 49 622 Б, dex **74 152 Б**, `versionCode=209`.


## 2.0.8 — следы капель на «стекле»
- Дождь теперь оставляет следы: капля «касается» экрана — остаётся мягкое мокрое
  пятно с бликом, оно медленно сползает вниз (4–10 точек/с) и за 3,2 с высыхает.
  Появление и высыхание — плавные, по полсекунды; шапка и самая кромка без следов.
- До 20 следов одновременно, кольцевой буфер без аллокаций в кадре; новый след
  выталкивает самый старый. Спрайт (вытянутое пятно с бликом) собирается один раз.
- Только у дождя: снег стекла не касается (`Style.leavesTraces()`).
- Проверено на ТВ скриншотом тестового дождя: следы видны, выглядят как конденсат,
  текст и плитки не мешают; под дождём jank 0 %, 90-й перцентиль 11 мс, vsync 0,
  FATAL нет.
- Размер: APK 49 622 Б, dex **73 508 Б**, `versionCode=208`.

## 2.0.7 — капли красивее
- Штрих дождя собран тремя проходами при сборке спрайта (в кадре по-прежнему одно
  копирование): мягкое голубое сияние вокруг струи, тонкое яркое ядро, головка
  с ореолом — по бокам струя тает, к низу горит белым.
- Капли больше не одинаковые: у каждой свой масштаб 0,82–1,18 от длины спрайта
  и своя прозрачность (короткие тусклее) — многослойность без лишней нагрузки.
- Спрайты чуть длиннее: 30/46/62 точки по группам прозрачности.
- Проверено на ТВ скриншотом тестового дождя: разброс читается, артефактов нет,
  под дождём jank 3,16 %, 90-й перцентиль 12 мс, пропущенных vsync 0.
- Размер: APK 49 621 Б, dex **72 260 Б**, `versionCode=207`.

## 2.0.6 — наклон дождя по направлению падения
- Штрих дождя рисовался из левого верхнего угла в правый нижний, а капля летит
  вниз и влево — струя стояла поперёк движения. Спрайт развёрнут: линия идёт
  из правого верхнего угла в левый нижний, капелька-головка — на нижнем левом
  конце; угол штриха и угол траектории задаются одним коэффициентом SLANT,
  поэтому не расходятся. Проверено на ТВ скриншотом тестового дождя.
- Размер: APK 49 621 Б, dex **71 852 Б**, `versionCode=206`.

## 2.0.5 — перерисовка дождя, SOLID в погоде
- **Дождь больше не «кубы».** Раньше капля собиралась из сегментов со скруглением
  и овалом-головкой, а при растяжении спрайта читалась как квадрат. Теперь это
  диагональный штрих под углом движения (наклон 0,22): градиент от прозрачного верха
  к яркому низу и капелька-головка на нижнем конце. Три размера — по группам
  прозрачности (дальний план тусклее и короче), спрайт рисуется в натуральную
  величину, без искажений.
- **SOLID-рефакторинг погодного слоя.** `WeatherBackground` (462 строки) занимался
  всем сразу: сиянием, солнцем и осадками. Теперь у него одна обязанность — фон
  с сиянием; погода вынесена за контракт `fx/WeatherLayer`:
  - `fx/SunLayer` — солнце (шейдеры на размер экрана собираются один раз);
  - `fx/Precipitation` — общая система частиц: движение, рассыпание, отрисовка;
    внешний вид и темп задаёт `Style`, снег и дождь — две его реализации
    (`Precipitation.snow()` / `Precipitation.rain()`), новый вид осадков —
    новый Style без правки старого кода (O), фон знает слой только через
    контракт (D), у каждого класса одна обязанность (S).
- **Мёртвого кода нет:** повторный аудит метода/поля по всем ссылкам — кандидатов,
  кроме переопределений платформы, не нашлось.
- **Проверено на ТВ:** тестовый дождь и снег (broadcast `WX e=2/e=3`) сняты
  скриншотами — штрихи со светлой головкой, снежинки-звёздочки, артефактов нет.
  Под дождём jank 1,08 % (90-й перцентиль 12 мс), пропущенных vsync 0, PSS ~13,2 МБ,
  старт 386–400 мс. Ошибок в журнале нет.
- **Размер:** APK 49 621 Б, dex **71 848 Б** (+1 044 Б к 2.0.4 — три новых класса),
  `versionCode=205`.

## 2.0.4 — ревизия: значки без мусора
- **Общая основа значков.** `ui/IconView` держит плотность экрана и `dp()`; `CoinIcon`,
  `NetIcon`, `TileIcon`, `WeatherIcon` больше не копируют эти строки каждая в себе.
- **Ни одной аллокации в `onDraw`.** Раньше каждый кадр значка создавал `RectF`, `Paint`
  или `Path` (в `TileIcon` — до десяти объектов), теперь фигуры переиспользуются:
  проверено разбором кода — в `onDraw` всех значков и полоски `PicturePanelActivity`
  не осталось `new`.
- **Убран мёртвый код:** три неиспользуемых массива строк (`APPS`, `EDIT`, `DONE` —
  подписи «Приложения/Изменить/Готово»), неиспользуемая константа `WEATHER_REFRESH_PERIOD`
  и неиспользуемый метод `clickPictureItem()` в службе перехвата SOURCE.
- **Исправлен устаревший комментарий** у `SCALE` в `WeatherBackground` (писал «6 вместо 8»,
  значение — 8) и лишний локальный псевдоним `Paint p` в `WeatherIcon`.
- **Замеры на ТВ (KIVI 43UK32G):** старт `am start -S -W` 785-816 мс (было 805);
  прокрутка сетки: 2,61 % janky (было 2,65), 90-й перцентиль 13 мс, пропущенных vsync 0
  (было 2); PSS 13 143 КБ. Итог: без регрессий, мелкие правки.
- **Размер:** APK 49 623 Б, dex **70 804 Б** (было 71 392 Б, −588 Б), `versionCode=204`.
- Проверено на ТВ: значки источников, шестерёнка, Android, флешка и полоски экрана
  «Зображення» рисуются как раньше, ошибок в журнале нет.

## 2.0.3 — язык интерфейса по системе
- **Найдено:** `Texts.lang()` возвращал русский для любого языка, кроме украинского:
  английский срабатывал только при `en*`, а немецкий, польский, китайский и прочие
  получали русский интерфейс. Требование — английский по умолчанию.
- **Исправлено:** `ru*` → русский, `uk*` → украинский, **любой другой язык → английский**.
  Сравнение через `toLowerCase(Locale.ROOT)`, чтобы турецкая локаль не ломала `I`.
- **Дата:** `Texts.locale()` отдаёт локаль интерфейса (`ru_RU`, `uk_UA`, `en`), формат даты
  больше не зависит от системной локали напрямую — при немецкой системе дата английская.
- **Экран «Изображение»** (`PicturePanelActivity`) переведён на три языка: заголовок,
  подсказка, шесть строк настроек и две строки переходов; раньше был только русский.
- **Проверено на ТВ сменой системного языка (root, `persist.sys.locale` + перезагрузка):**
  `de-DE` → «Picture», «Backlight…», «Pick an app: uninstall, hide or restore»,
  «11 December, Friday»; `ru-RU` → «Изображение», «Выберите приложение…», «11 декабря, пятница»;
  `uk-UA` → «Зображення», «Виберіть програму…», «11 грудня, пʼятниця». После проверки
  телевизор возвращён на `uk-UA`.
- Релиз: APK **49 622 Б**, dex **71 392 Б**, `versionCode=203`, подпись `CN=Lite Launcher`.

## 2.0.2 — SOLID: точка сборки, меню и шапка
- **D (инверсия зависимостей):** `MainActivity` создавал `AndroidNetStatus`, `InstalledAppCatalog`,
  `PrefsHiddenApps`, `OpenMeteoSource`, `HttpRatesSource` сам. Появился `core/Deps` — единственное
  место сборки; экран получает оттуда только интерфейсы и готовые репозитории.
- **S: `ui/AppMenu`** — контекстное меню приложения и список скрытых переехали из активности.
  Меню сообщает наружу `onListChanged()` / `onError(...)`, экран не строит диалоги сам
  (`MainActivity` 570 → 524 строки).
- **S: `ui/HeaderBar`** — курсы, погода, сеть, часы и дата собраны в отдельном виде;
  `HomeScreen` сократился с 309 до 216 строк, наружу остались прежние `setClock/setWeather/…`.
- **Чистка и мелочи:** удалены неиспользуемые импорты (`AlertDialog`, `DialogInterface`, `Uri`
  в `MainActivity`), сортировка подписей через `Locale.ROOT`, `setRates` без массива-обёртки.
- **Проверка на ТВ:** меню карточки (удалить / скрыть / отмена), список «Приховані програми»,
  меню скрытого приложения (вернуть / удалить), возврат приложения на экран, режим управления
  по `MENU`, `BACK` в лаунчер. Старт и PSS — в пределах шума (старт 0,81–1,18 с против
  0,81–0,95 с у 2.0.1; PSS 12,4–12,9 МБ против 12,2–12,7 МБ).
- Релиз: APK **49 622 Б**, dex **70 268 Б**, `versionCode=202`, подпись `CN=Lite Launcher`.

## 2.0.1 — ревизия и оптимизация
- **Дублирование убрано:** `WeatherRepository` и `RatesRepository` были почти копиями
  (кэш, срок годности, поток, обработчик, `emit`). Общая часть вынесена в
  `data/CachedRepository<T>`: наследник описывает только `load`, `store`, `fetch`, `stamp`.
  Оба репозитория стали тонкими обёртками, поведение и ключи `SharedPreferences` сохранены.
- **Нарушение D исправлено:** `MainActivity` приводил `AppCatalog` к `InstalledAppCatalog`,
  чтобы достать `PackageManager`. Теперь `AppGridAdapter` получает `Context` и берёт
  `PackageManager` сам; `InstalledAppCatalog.pm()` удалён — экран больше не знает реализацию.
- **Два кэша подписей вместо одного:** `loadLabel` вызывался при каждом `onResume`;
  добавлен кэш по пакету в `InstalledAppCatalog`, чистится от удалённых приложений.
- **Режим управления больше не сбрасывает значки:** `loadApps()` сравнивает отдельно набор
  пакетов (по нему чистятся кэши значков и подписей) и содержимое сетки (пакеты + режим +
  скрытые). Переключение режима перестало перезагружать все иконки.
- **`Http.CACHE` потокобезопасен:** `HashMap` → `ConcurrentHashMap`, погода и курсы ходят
  в сеть одновременно.
- **Мёртвый код удалён:** `AppGridAdapter.labels/labelCache()/retain()/isEditable()`,
  `HomeScreen.ctx/style/editMode/isEditMode()`, пустая проверка `hidden.contains(present)`,
  лишние импорты в `MainActivity` и `HomeGrid`.
- **Проверено на ТВ** 192.168.1.214 (релиз: `versionName=2.0.1`, `versionCode=201`,
  APK 49 623 Б, dex 70 048 Б, подпись `CN=Lite Launcher`): курсы и погода из кэша на месте,
  8 приложений с подписями, режим управления и подсказка, меню карточки
  (`Видалити програму / Сховати з головного екрана / Скасувати`), `DOWN` в сетку,
  `BACK` возвращает на лаунчер. Холодный запуск 781 мс, PSS 13 144 КБ (было 13 628 КБ).

## 2.0
- **Рефакторинг по SOLID.** `MainActivity.java` — 2 549 → 559 строк. Экран теперь только
  собирает части, обрабатывает клавиши и меню; логика разложена по пакетам:
  `core` (Style, Texts, Sources), `model` (AppEntry, Weather, Rates), `data` (AppCatalog,
  InstalledAppCatalog, HiddenApps, PrefsHiddenApps), `net` (Http, NetStatus, AndroidNetStatus),
  `weather` (WeatherSource, OpenMeteoSource, WeatherEffects, WeatherRepository),
  `rates` (RatesSource, HttpRatesSource, RatesRepository), `fx` (WeatherBackground),
  `ui` (HomeScreen, HomeGrid, AppGridAdapter, CoinIcon, TileIcon, WeatherIcon, NetIcon, FocusFx).
- **S**: у класса одна задача — оформление отдельно от разметки, список приложений отдельно
  от скрытых, погода и курсы отдельно от экрана, фон отдельно от активности.
- **O**: новый источник погоды/курсов — новая реализация `WeatherSource`/`RatesSource`,
  новый вид списка — новая реализация `AppCatalog`; существующие классы не правятся.
- **L**: `WeatherBackground` стал самостоятельным `Drawable` и сам считает плотность из
  `Context`, поэтому не зависит от полей активности.
- **I**: вместо одного большого интерфейса — узкие: `NetStatus`, `AppCatalog`, `HiddenApps`,
  `WeatherSource`, `RatesSource`, `HomeScreen.Host`, `HomeGrid.Host`, `AppGridAdapter.Host`.
- **D**: экран держит `NetStatus`, `AppCatalog`, `HiddenApps`, репозитории — от интерфейсов.
- **Переименование `notify` → `emit`** в репозиториях: имя `notify` перекрывалось
  семантикой `Object.notify()`.
- **Прокрутка рядами** перенесена в `HomeGrid.scrollByRow()` — формула 1.9.5 сохранена
  (`card.getTop() + pitch - paddingTop`, guard по числу элементов), клип по границам сетки —
  в `HomeGrid.dispatchDraw()`.
- **Проверено на ТВ** 192.168.1.214 (релизная сборка: `versionName=2.0.0`, `versionCode=200`, APK 49 621 Б, dex 69 988 Б):
  запуск, шапка с курсами/погодой/часами, ряд плиток, два ряда карточек, `DOWN` в сетку и
  `UP` обратно на плитки, режим управления по `MENU`, выход по `BACK`, меню приложения по
  долгому `ОК`, переключение осадков командой `com.minihome.tv.WX`, анимация снега
  (сравнение двух кадров по полосе фона), запуск `PicturePanelActivity` (236 мс) и возврат по `BACK`.
- Исходник монолита до переноса: `docs/legacy/MainActivity-1.9.3.java.bak` плюс `work/fix_v193.py`,
  `fix_v194.py`, `fix_v195.py` — из них собирается 1.9.5.

## 1.7
- **Кнопка «Обновить»** (значок пламени) в вендорской панели Kivi больше не открывает
  настройки Android TV: она шлёт лаунчеру запрос `com.minihome.tv.action.REFRESH`, и лаунчер
  тут же перечитывает погоду и курсы, не пересоздавая экран. Поведение проверено на ТВ.
- Приём запроса: `onNewIntent` + флаг `force` у `refreshWeather(boolean)` и
  `refreshRates(boolean)` — срок годности (час и 3,5 часа) обходится только по кнопке.
- **Мёртвый код убран**: `S_TITLE`, `CARD_FOCUS_EDGE`, `TEXT_OK`, `tileText()`, `mixColor()`,
  `tileTextSize()`, `ensureSourceKeyEnabled()`, `backMin/backMax`, `openPicturePopup()`,
  `dumpInstance()`, `dumpServiceManager()` — dex отладочной сборки 86 240 → 82 792 байта,
  поведение не изменилось.
- **Релизная сборка (R8) пересобрана и поставлена на ТВ**: APK 45 525 Б, dex 65 204 Б.
  Служебный `ApiProbeActivity` в релиз не входит, из правил ужатия убраны две мёртвые строки.
- Своя служба перехвата SOURCE выключена: кнопкой владеет вендорская панель — так выбрано
  владельцем, режим «с перехватом» остаётся запасным.

## 1.6
- **Погодные эффекты рисуются в кадре фона**: снег, дождь, солнце — частицами без
  сглаживания, отдельной перерисовки на них не тратится. Снежный сезон — по дате
  (24 декабря — 14 января), иначе эффект берётся из кода явления.
- **Капли наклонены по ходу движения**, хвост совпадает с вектором падения.
- **Обводка** значков погоды, сети и верхнего ряда шрифта (2,5 dp, `0xE6000000`) — читается
  на светлом фоне. Цена — около 1 п.п. CPU одного ядра: солнце 12,4 %, дождь 15,6 %.
- Надпись «почати оптимізацію» в вендорской панели заменена на «обновить» с переводом на все
  языки системы.

## 1.5
- **Выделение крупнее, мгновенно**: плитки на 8 % (`FOCUS_SCALE`), карточки приложений на 6 %
  (`GRID_FOCUS_SCALE`, зазор 28 px). Увеличение мгновенное (`setScaleX/setScaleY`), `animate()`
  не используется; рост — вниз (`setPivotY(0f)`), соседние элементы не сдвигаются.

## 1.4
- **Живая аврора**: 20 предренеренных кадров, смена 15 раз в секунду; переход прозрачности
  между кадрами — без моргания.
- Нагрузка прямо пропорциональна числу перерисовок в секунду, а не числу полос: 10,5 %
  одного ядра. Ради этого частота снижена с 40 до 15 раз в секунду.
- **Кэш фона в 1/8 разрешения** вместо 1/4, `DITHER_FLAG`, сглаживание цветов.
- Полосы продлены за нижнюю кромку, у каждой своя фаза и скорость, цвета — зелёный,
  бирюзовый, золотисто-оранжевый (557,7 и 630 нм), фиолетовый, голубой.

## 1.3
- Замеры и разбор нагрузки фона, справочник по живой авроре.

## 1.2
- Часы укрупнены до 54; список приложений при этом не сдвинулся.
- Плитки первого ряда перерисованы сплошными яркими фигурами; «Файлы» — флешка.
- Выделение — «стекло» и у приложений, и у плиток.
- Значки приложений 104, значки валют 26, надписи в плитках 20.
- Погода переехала к часам, город убран, значок погоды цветной.
- Фон — северное сияние с растворением книзу.
- Страховка фокуса: выделение возвращается само.
- Кнопка «Змінити» убрана, её работу выполняет долгое нажатие.

## 1.1
- Обновлённые README, скриншоты, чистка репозитория.

## 1.0
- Первый выпуск: шесть плиток, сетка приложений, скрытие приложений,
  погода и курсы в шапке, фон рисуется кодом.

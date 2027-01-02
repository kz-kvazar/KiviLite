# Правила R8 для релизной (ужатой) сборки MiniHome.
# Манифест ссылается на классы по именам, поэтому имена компонентов сохраняем,
# а всё неиспользуемое — вырезаем и переименовываем.

# Официальные оптимизации R8 (как в proguard-android-optimize.txt):
# плоский корневой пакет и разрешение инлайнинга/слияния между пакетами (меньше DEX, меньше классов в RAM).
-repackageclasses ''
-allowaccessmodification

# Точки входа: манифест ссылается на классы по именам — сохраняем только сами классы
# и их конструкторы по умолчанию; все внутренние поля и методы R8 может инлайнить и ужимать.
-keep public class com.minihome.tv.MainActivity { <init>(); }
-keep public class com.minihome.tv.PicturePanelActivity { <init>(); }
-keep public class com.minihome.tv.SourceKeyService { <init>(); }

# Вендорский API дёргается по строкам через Class.forName — статических ссылок нет,
# поэтому достаточно не ругаться на отсутствующие в android.jar классы.
-dontwarn com.mstar.**
-dontwarn com.hisilicon.**
-dontwarn android.**

# Служебные аннотации и имена вложенных классов не важны для работы.
-dontnote **

# Дожимаем размер: разрешаем менять модификаторы доступа, переносим классы в корень
# (имена короче) и даём больше проходов оптимизации. Свою рефлексию не используем,
# поэтому переименование безопасно.
-allowaccessmodification
-repackageclasses ''
-adaptclassstrings

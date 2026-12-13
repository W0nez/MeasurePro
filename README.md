# Measure Pro (Android, Kotlin, Jetpack Compose, MVVM)

Универсальный измерительный инструмент: рулетка (AR/ARCore), угломер, цифровой уровень, площадь, высота, история с экспортом TXT/CSV.

## Сборка

1. Установите Android Studio (Ladybug 2024.2 или новее) с Android SDK 35 и JDK 17.
2. `File → Open` — выберите папку `MeasurePro`. Дождитесь Gradle Sync (нужен интернет для загрузки зависимостей).
   Файла `gradlew`/`gradle-wrapper.jar` в архиве нет: Android Studio скачает Gradle 8.9 по `gradle-wrapper.properties`.
   (Из командной строки: `gradle wrapper --gradle-version 8.9`, затем `./gradlew assembleDebug`.)
3. `Build → Build Bundle(s) / APK(s) → Build APK(s)`. Отладочный APK: `app/build/outputs/apk/debug/app-debug.apk`
   (подписан отладочным ключом, устанавливается сразу).
4. Установка: `adb install app/build/outputs/apk/debug/app-debug.apk` или копированием на телефон.

## Требования к устройству
- Android 8.0+ (API 26). Нужна камера и желательно устройство с ARCore (список: developers.google.com/ar/devices).
  Без ARCore работают уровень, угломер по датчикам, ручные режимы «По углу»/«Вручную».
- Для эмулятора AR не рассчитан; проверяйте на реальном телефоне.

## Структура
- `data/` — единицы, настройки, история (SharedPreferences + JSON), экспорт TXT/CSV.
- `sensors/` — TiltSensor (GAME_ROTATION_VECTOR = гироскоп+акселерометр, запасной вариант — акселерометр).
- `ar/` — ARCore-сессия, OpenGL-фон камеры, hit-test по центру экрана, якоря точек.
- `domain/` — геометрия и формулы.
- `viewmodel/` — SettingsViewModel, HistoryViewModel, TiltViewModel.
- `ui/` — экраны Compose (главная, 5 инструментов, история, настройки).

## Ограничения
- Версии библиотек (AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.10.01, ARCore 1.45.0) можно поднять.
- Ориентация зафиксирована портретной. Строки интерфейса (русский) заданы в коде.
- Точность AR и датчиков зависит от устройства; приложение не заменяет поверенные приборы.

# Durak AutoBot — этап 1

Минимальный Android-проект на Kotlin без сторонних библиотек.

## Совместимость
- minSdk 30 (Android 11)
- targetSdk 35
- Java/Kotlin JVM target 17
- Подходит для Android 11/12 и устройств с 8 ГБ RAM.

## Сборка APK
1. Установите Android Studio (актуальную стабильную версию).
2. Установите Android SDK Platform 35 и Android SDK Build-Tools через SDK Manager.
3. Откройте эту папку в Android Studio.
4. Дождитесь Gradle Sync. При первом запуске потребуется интернет для загрузки Gradle и Android Gradle Plugin.
5. Выберите Build → Build Bundle(s) / APK(s) → Build APK(s).
6. APK появится в `app/build/outputs/apk/debug/app-debug.apk`.

## Что входит в этап 1
- стартовый экран;
- выбор режима «Подкидной» / «Переводной»;
- проверка реакции интерфейса;
- базовая структура Android-приложения.

## Чего пока нет
Нет распознавания карт, игрового движка, управления сторонней игрой, автоматизации и фарма валюты.
Подключение к сторонней игре возможно только разрешённым способом; защита приложения и сервер игры не обходятся.

## Требования к сборке
Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17, Android SDK Platform 35.

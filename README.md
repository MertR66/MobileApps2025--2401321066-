# Midas
Приложение за лични финанси, Мерт Рамадан (2401321066).

## Идея
Управление на приходи, разходи, спестовни цели и личен бюджет.

## Как работи
Данните се пазят локално в **Room** SQLite база с начални категории. Въвеждат се и се редактират транзакции със снимка (камера или галерия), цели, графики (`MPAndroidChart`) и CSV експорт чрез Share Intent.

## Архитектура и тестове
**MVVM + Repository** на Kotlin (`MainActivity`, `StatisticsFragment`, `MidasViewModel`, `MidasRepository`, `MidasDatabase`, `FinanceLogic`). Има 22 Unit теста (`FinanceLogicTest`, `MidasRepositoryTest`, `ConvertersTest`) и Espresso UI тест (`MainActivityEspressoTest`).

## Потребителски поток
Начало (баланс, транзакции), Цели, Статистики, Категории, Още (CSV).

## Стъпки за стартиране
Отворете в Android Studio и пуснете на API 24+. Тестове: `./gradlew testDebugUnitTest`.

## Тестови акаунти
Няма, работи локално.

## Скрийншотове
![](screenshots/1.png) ![](screenshots/2.png) ![](screenshots/3.png) ![](screenshots/4.png) ![](screenshots/5.png) ![](screenshots/6.png)

## APK
[app-release.apk](apk/app-release.apk)

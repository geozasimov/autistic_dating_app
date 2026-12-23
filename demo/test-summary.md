# Результат проверки

## Актуальная сборка 1.1

- В `app/build.gradle.kts` указаны `versionCode = 11` и `versionName = "1.1"`. Метаданные опубликованного `demo/AutiDate-1.1-debug.apk` подтверждают те же значения и пакет `com.example.nasvoeyvolne`.
- [GitHub Actions для коммита 3d88421](https://github.com/geozasimov/autistic_dating_app/actions/runs/48977976944) завершился успешно. Workflow выполняет `testDebugUnitTest assembleDebug`; в исходниках 10 тестовых методов Kotlin.
- `python -m unittest discover -s backend -p test_server.py -q`: 16 тестов, 0 ошибок.
- Ручной прогон на трёх телефонах остаётся в [чек-листе](../docs/acceptance.md).

## Когда появился чат

В [обновлении 0.4](https://github.com/geozasimov/autistic_dating_app/commit/3bcb8cbc0b2c4a6adb48b46ff30baf9dd668289b) появились взаимные симпатии и доступный после совпадения чат. Тогда же в Android-клиент и Python API добавили отправку и хранение сообщений. Проверка APK `NaSvoeyVolne-0.4-debug.apk` подтверждает `versionCode = 4` и `versionName = "0.4"`. В 0.7 появились история и настройки переписки, а в 1.1 — компактный экран и обмен фотографиями.

## Архив проверки 0.7

[Сборка b455963](https://github.com/geozasimov/autistic_dating_app/actions/runs/48888676485) прошла. Проверены 9 тестов Python, 3 теста Kotlin (интересы, пересечение страниц, смена даты) и assembleDebug. Контрольная сумма ZIP сверена с GitHub. Ручной прогон 0.7 на трёх телефонах в этом отчёте не подтверждён.

## Архив проверки 0.5

Дата: 10.12.2026. Среда: Windows 11, Python 3.12.10, Eclipse Temurin JDK 17.0.21.1, Gradle 8.11.1, Android SDK 35.

- `python -m unittest discover -s backend -p test_server.py -q`: 6 тестов, 0 ошибок. Проверены вход, взаимность, сохранение симпатий и сообщений в SQLite, доступ к чату, отметки о прочтении, загрузка фото, поля анкеты и миграция старой базы.
- `gradlew.bat clean assembleDebug`: BUILD SUCCESSFUL, APK версии 0.5 создан.
- Локальный `/health` и внешний `/health` через Cloudflare Quick Tunnel вернули `{"status":"ok"}`. Через внешний адрес проверен вход всех трёх участников, получение анкет и списка чатов. Туннель оставлен работающим для проверки на телефонах.
- Ручная проверка на трёх телефонах пока не проводилась.

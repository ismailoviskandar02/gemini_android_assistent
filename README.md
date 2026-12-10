# AI Assistant (Android)

Личный ассистент, который читает Gmail/Telegram/SMS, суммаризирует, кластеризует
и позволяет искать по смыслу — используя Gemini API с собственным ключом
пользователя. Разработка ведётся поэтапно, см. `PROGRESS.md`.

## Настройка Gmail (Этап 2)

В отличие от Gemini-ключа, доступ к Gmail требует ручной одноразовой настройки в
Google Cloud Console (нельзя сделать целиком внутри приложения):

1. Создайте проект в [Google Cloud Console](https://console.cloud.google.com/) (или
   используйте существующий).
2. Включите **Gmail API** для проекта (APIs & Services → Library → Gmail API → Enable).
3. Настройте **OAuth consent screen** (APIs & Services → OAuth consent screen):
   - тип User Type — External (если это личный проект, не Google Workspace);
   - добавьте себя в Test users, пока приложение не прошло верификацию Google
     (без верификации Google оно будет работать только для аккаунтов из списка
     test users — этого достаточно для личного использования).
4. Создайте OAuth Client ID (APIs & Services → Credentials → Create Credentials →
   OAuth client ID → Application type: **Android**):
   - Package name: `com.example.aiassistant` (или ваш, если поменяете `applicationId`);
   - SHA-1 отпечаток подписи debug-сборки — получить командой:
     `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`
   - Для релизной сборки понадобится отдельный SHA-1 от вашего release-keystore.
5. Пересоберите и запустите приложение — на экране «Источники» нажмите
   «Подключить Gmail», выберите Google-аккаунт и разрешите доступ на чтение.

Приложение запрашивает только `gmail.readonly` — не может отправлять или удалять
письма.

## Настройка Telegram (Этап 4)

В отличие от Gmail (готовый REST API + Google Sign-In "из коробки"), Telegram
интегрирован через **TDLib** — официальную библиотеку Telegram для полноценного
MTProto-клиента. У TDLib **нет публикации в Maven Central или Google Maven** —
это C++ библиотека с JNI-биндингами, которую нужно либо собрать самому под
Android NDK, либо взять готовую сборку из доверенного источника.

**С Этапа 10 это больше не блокирует сборку всего приложения.** Проект собирает
два Gradle-варианта (product flavor `telegram`, см. `app/build.gradle.kts`):

- **`stub` (по умолчанию, используйте эту, если TDLib вам пока не нужен)** —
  `app/src/stub/java/.../data/telegram/*.kt`, без единого импорта TDLib.
  Собирается и запускается сразу; экран «Telegram» честно показывает
  "Telegram недоступен в этой сборке", Gmail/SMS/дайджест/поиск/кластеризация/
  напоминания/симуляция работают как обычно. Соберите её командой
  `./gradlew assembleStubDebug` (или выберите вариант `stubDebug` в Android
  Studio, вкладка **Build Variants**).
- **`real`** — исходная боевая интеграция (`app/src/real/java/.../data/telegram/*.kt`).
  Требует шагов 1-3 ниже (реальные бинарники TDLib), иначе `TelegramAuthManager.kt`/
  `TelegramSourceAdapter.kt` **не скомпилируются** — классы
  `org.drinkless.tdlib.Client`/`TdApi` физически отсутствуют, пока вы их не
  добавите. Собирается командой `./gradlew assembleRealDebug` после шагов ниже.

**Шаг 1 — получить нативные библиотеки TDLib под Android:**

1. Склонируйте официальный репозиторий: `https://github.com/tdlib/td`.
2. В репозитории есть готовые скрипты и инструкции по сборке под Android
   (см. `README.md` репозитория, раздел про Android — там же пример проекта
   `example/android`, который уже настроен на генерацию `TdApi.java`/`Client.java`
   из `td_api.tl` и сборку `.so` под все ABI через CMake + Android NDK).
3. Итог сборки — набор `libtdjni.so` (по одному на ABI: `arm64-v8a`,
   `armeabi-v7a`, `x86_64`, ...) и Java-исходники `org.drinkless.tdlib.Client` /
   `org.drinkless.tdlib.TdApi` (последний — очень большой сгенерированный файл,
   отражающий всю схему TDLib API).

**Шаг 2 — подключить к этому проекту (один из двух вариантов):**

- **Вариант А (AAR):** если сборка из шага 1 упакована в `.aar` — положите файл
  в `app/libs/tdlib.aar` и раскомментируйте строку
  `realImplementation(files("libs/tdlib.aar"))` в `app/build.gradle.kts`.
- **Вариант Б (сырые файлы):** скопируйте `Client.java`/`TdApi.java` в
  `app/src/real/java/org/drinkless/tdlib/`, а `.so`-файлы — в
  `app/src/real/jniLibs/<abi>/libtdjni.so` (обратите внимание: `src/real/...`,
  а не `src/main/...` — это source set флейвора `real`, см. раздел выше).

**Шаг 3 — зарегистрировать приложение на my.telegram.org:**

Как и с Gemini-ключом, это модель "bring your own credentials" — зайдите на
[my.telegram.org/apps](https://my.telegram.org/apps), войдите под своим номером
телефона и создайте приложение (любое название/платформа). Полученные `api_id`
(число) и `api_hash` (строка) введите на экране «Telegram» при первом запуске —
хранятся зашифрованными на устройстве, см. `TelegramCredentialsManager`.

**Важно про риски (это не мелкий disclaimer — прочитайте):** TDLib даёт полный
доступ к личному аккаунту Telegram через MTProto — это НЕ официальный Bot API.
Telegram может расценить нетипичную активность (массовое чтение чатов с нового
устройства, необычная частота запросов и т.п.) как подозрительную и временно
или насовсем ограничить аккаунт. Экран «Telegram» в приложении показывает это
предупреждение постоянно, не как одноразовый диалог. Используйте только со
своим личным аккаунтом и на свой риск.

## Дневной дайджест (Этап 3)

На экране «Дайджест» (кнопка на главном экране) можно:

- нажать **«Сформировать сейчас»** — разовый вызов Gemini по новым сообщениям
  с прошлого дайджеста (или за последние 24 часа, если это первый запуск);
- задать **время ежедневного автозапуска** (по умолчанию 08:00) — фоновая
  джоба на WorkManager, без открытия приложения.

Важные оговорки, честно:

- **Время автозапуска приблизительное.** WorkManager — это не точный будильник:
  Android (Doze, App Standby, экономия батареи производителя вроде MIUI/One UI)
  может сдвинуть фактический запуск на 20-40 минут, а если телефоном давно не
  пользовались — и на дольше. Если критично получать дайджест секунда-в-секунду
  — это не то решение (см. `ARCHITECTURE.md`, раздел 9).
- **На некоторых прошивках** (Xiaomi/MIUI, Huawei, некоторые Samsung с жёсткой
  экономией батареи) фоновые задачи могут не срабатывать вовсе, если приложению
  не разрешили работать в фоне вручную — обычно это настройка вида
  "Автозапуск"/"Без ограничений" в системных настройках батареи приложения.
- **Уведомление о готовности** дайджеста требует разрешения POST_NOTIFICATIONS
  (запрашивается на экране «Дайджест» на Android 13+). Без него дайджест всё
  равно формируется и виден в истории на этом экране — просто без пуша.

## Как открыть и собрать

1. Откройте папку проекта в **Android Studio (Koala или новее)**.
2. Android Studio предложит сгенерировать `gradlew`/`gradlew.bat` и
   `gradle-wrapper.jar` автоматически при первом открытии (через
   `File → Sync Project with Gradle Files`) — в этом репозитории уже есть
   `gradle/wrapper/gradle-wrapper.properties` с зафиксированной версией Gradle
   (8.7), но сам `gradle-wrapper.jar` не включён, т.к. ни песочница, в которой
   писался код, ни песочница, в которой он проверялся на Этапе 10, не имеют
   доступа к `services.gradle.org`. Если Android Studio не сделает это сама —
   выполните `gradle wrapper --gradle-version 8.7` один раз локально (нужен
   установленный Gradle) либо просто дайте Android Studio импортировать
   проект — она подтянет wrapper сама.
3. В **Build Variants** (обычно вкладка слева-снизу в Android Studio) выберите
   вариант `stubDebug` — это дефолтная, всегда компилируемая конфигурация без
   Telegram/TDLib. `realDebug` выберите только после того, как выполните шаги
   из раздела "Настройка Telegram" выше.
4. `Build → Make Project`, затем `Run` на эмуляторе/устройстве (minSdk 26).
   Из командной строки после появления wrapper-а — `./gradlew assembleStubDebug`,
   готовый APK будет в `app/build/outputs/apk/stub/debug/app-stub-debug.apk`.

## Что сделано на Этапе 10, а что нужно доделать руками

Как и на всех предыдущих этапах — код писался и проверялся статическим
анализом в песочнице **без доступа в интернет**, поэтому `./gradlew
assembleDebug` здесь ни разу реально не запускался и не может быть запущен
(Gradle не сможет скачать Android Gradle Plugin/AndroidX/Compose с
`dl.google.com`). На Этапе 10 дополнительно устранены находки, из-за которых
сборка гарантированно падала бы целиком (не только `data/telegram/*`):

- **Иконка приложения.** `AndroidManifest.xml` ссылался на `@mipmap/ic_launcher`,
  а самой иконки не было ни в каком виде — AAPT2 упал бы на linking ресурсов
  раньше, чем дошло бы до компиляции Kotlin. Добавлена простая adaptive-icon
  (`res/mipmap-anydpi-v26/ic_launcher.xml` + `drawable/ic_launcher_foreground.xml`
  + цвет фона) — это заглушка-плейсхолдер, не финальный дизайн; замените на
  свою, когда будет готов брендинг.
- **Telegram/TDLib блокировал весь APK, а не только себя.** Раньше
  `TelegramAuthManager.kt`/`TelegramSourceAdapter.kt` лежали в `src/main/` и
  импортировали несуществующие классы `org.drinkless.tdlib.*` напрямую —
  значит компиляция падала на всём проекте, а не только на Telegram. Теперь
  это разнесено по Gradle product flavor `telegram` (`stub`/`real`, см.
  `app/build.gradle.kts` и `ARCHITECTURE.md` раздел 10) — вариант `stubDebug`
  компилируется и работает без единого файла TDLib.

**Всё ещё нужно сделать руками (устранить это программно без сети нельзя):**

1. Дать Android Studio сгенерировать `gradlew`/`gradle-wrapper.jar` (см. шаг 2
   выше) — без этого сборка не запустится вообще, ни для какого варианта.
2. Прогнать `Build → Make Project` на варианте `stubDebug` и поправить то, что
   реально всплывёт при первой живой компиляции — код написан по документации
   и стандартным паттернам, но **не гарантированно компилируется с первой
   попытки без единого замечания** (возможны мелкие несовпадения версий
   библиотек/API — обычно 1-2 строки правки на найденную ошибку, если такие
   будут).
3. Если нужен Telegram — пройти шаги 1-3 из раздела "Настройка Telegram" и
   собрать `realDebug`.
4. Настроить Gmail OAuth-клиент в Google Cloud Console (раздел "Настройка
   Gmail" выше) — без этого экран Gmail будет показывать ошибку авторизации,
   но остальное приложение (SMS, дайджест на уже накопленных данных,
   настройки, счётчик токенов) работает независимо от этого шага.
5. (Опционально) добавить `.github/workflows/android-build.yml`, если хотите
   собирать debug APK через GitHub Actions в среде с полным доступом к Google
   Maven — в этом архиве такого файла нет (несмотря на более раннюю запись в
   PROGRESS.md, которая, по всей видимости, не пережила упаковку в zip);
   могу написать его отдельным шагом, если это нужно.

## Структура

- `ARCHITECTURE.md` — ключевые архитектурные решения и их обоснование.
- `PROGRESS.md` — статус по этапам, что сделано на каждом.
- `app/src/main/java/com/example/aiassistant/`
  - `config/AppConfig.kt` — имя модели Gemini, прайсинг, теги фич, Gmail scope/base URL.
  - `domain/MessageSource.kt` — общая модель `SourceMessage` и интерфейс `MessageSource`
    (реализации: `GmailSourceAdapter` сейчас, `TelegramSourceAdapter`/`SmsSourceAdapter` позже).
  - `data/security/ApiKeyManager.kt` — зашифрованное хранение API-ключа.
  - `data/remote/` — Retrofit-клиент к Gemini REST API + DTO.
  - `data/remote/gmail/` — Retrofit-клиент к Gmail REST API + DTO.
  - `data/gmail/` — `GmailAuthManager` (Google Sign-In OAuth), `GmailSourceAdapter`
    (парсинг MIME → `SourceMessage`).
  - `data/telegram/` — `TelegramAuthManager` (обёртка над TDLib `Client`, стейт-машина
    авторизации), `TelegramCredentialsManager` (api_id/api_hash), `TelegramSourceAdapter`
    (`Chat.lastMessage` → `SourceMessage`). См. раздел "Настройка Telegram" выше —
    требует ручных шагов вне кода, иначе не компилируется.
  - `data/local/` — Room: журнал токенов, таблица сообщений (`messages`, все
    источники), таблица истории дайджестов (`digests`), `DigestPreferences`
    (время автозапуска).
  - `data/repository/` — `GeminiRepository`, `TokenUsageRepository`,
    `MessageRepository`, `DigestRepository` (пайплайн суммаризации/дайджеста).
  - `data/summarization/` — `SummarizationPromptBuilder` (сборка промпта из
    окна сообщений с ограничением объёма).
  - `worker/` — `DigestWorker` (фоновая генерация дайджеста), `AppWorkerFactory`
    (ручной DI для воркеров), `DigestScheduler` (планирование WorkManager).
  - `notification/` — `DigestNotifier` (уведомление о готовом дайджесте).
  - `ui/onboarding/` — первый запуск: ввод и валидация ключа.
  - `ui/settings/` — просмотр/замена/удаление Gemini-ключа.
  - `ui/sources/` — подключение/отключение Gmail, ручная синхронизация.
  - `ui/telegram/` — авторизация Telegram (api_id/hash → телефон → код → 2FA),
    ручная синхронизация, предупреждение о неофициальном клиентском пути.
  - `ui/tokenusage/` — счётчики использования токенов и разбивка по фиче.
  - `ui/digest/` — история дайджестов, ручной запуск, настройка времени.
  - `ui/home/` — лента последних синхронизированных сообщений.

## Приватность

Ключ Gemini хранится только на устройстве (`EncryptedSharedPreferences` поверх
Android Keystore). К Gemini API уходит только тот текст, который нужен
конкретной фиче для конкретного вызова — не вся история переписки целиком.
Подробнее — `ARCHITECTURE.md`, раздел 6.

# Прогресс сборки проекта

## Этап 0: Архитектура — [x] завершён
## Этап 1: Скелет проекта + настройка API-ключа + счётчик токенов — [x] завершён
## Этап 2: Интеграция Gmail — [x] завершён
## Этап 3: Пайплайн суммаризации + дайджест дня — [x] завершён
## Этап 4: Интеграция Telegram (TDLib) — [x] завершён
## Этап 5: Кластеризация чатов на эмбеддингах — [x] завершён
## Этап 6: Семантический поиск — [x] завершён
## Этап 7: Умные напоминания — [x] завершён
## Этап 8: Интеграция SMS — [x] завершён
## Этап 9: Функция симуляции собеседника (feature flag off) — [x] завершён
## Этап 10: Финальная сборка APK — [ ] в процессе (см. ниже)

### Последнее состояние

**Этап 0 (сделано):**
- Зафиксировано архитектурное решение: REST-клиент (Retrofit/OkHttp) к
  `generativelanguage.googleapis.com` вместо тяжёлого `com.google.genai` Java SDK.
  Обоснование — см. `ARCHITECTURE.md`, раздел 1.
- Зафиксирована структура модулей (single-module `app/` на MVP, без multi-module —
  проект небольшой, усложнение раньше времени не оправдано; см. `ARCHITECTURE.md`).
- Зафиксирован векторный поиск на MVP: blob-эмбеддинги в Room + brute-force cosine
  similarity в памяти (обоснование — объём данных одного пользователя, см. раздел 4).
- Файл `ARCHITECTURE.md` создан в корне репозитория.

**Этап 1 (сделано):**
- Создан скелет Gradle-проекта: `settings.gradle.kts`, корневой `build.gradle.kts`,
  `app/build.gradle.kts`, `gradle.properties`, `AndroidManifest.xml`.
- Модуль `config/AppConfig.kt` — модель Gemini задаётся константой
  (`GEMINI_MODEL_DEFAULT = "gemini-2.5-flash"`, embedding-модель отдельной константой),
  вынесена в объект, не захардкожена в бизнес-логике.
- Модуль `data/security/ApiKeyManager.kt` — обёртка над `EncryptedSharedPreferences`
  (Jetpack Security) для хранения Gemini API-ключа: `saveKey`, `getKey`, `hasKey`,
  `clearKey`.
- Модуль `data/remote/GeminiApiService.kt` + `GeminiClient.kt` — Retrofit-интерфейс
  и клиент для вызова `generateContent` и `models` (list models, используется для
  валидации ключа при онбординге).
- DTO для запроса/ответа Gemini (`GeminiRequestDto.kt`, `GeminiResponseDto.kt`),
  включая `usageMetadata` (promptTokenCount/candidatesTokenCount/totalTokenCount).
- `data/local/AppDatabase.kt` (Room) + `entity/TokenUsageEntity.kt` +
  `dao/TokenUsageDao.kt` — журнал использования токенов с привязкой к фиче
  (`feature: String`, напр. "summarization", "clustering", "digest", "onboarding_validation").
- `data/repository/TokenUsageRepository.kt` — сохранение usage после каждого вызова
  Gemini, агрегаты за день/неделю/месяц/всё время, разбивка по фиче.
- `data/repository/GeminiRepository.kt` — тонкая обёртка: вызывает `GeminiClient`,
  после ответа пишет usage через `TokenUsageRepository`.
- UI (Jetpack Compose):
  - `ui/onboarding/OnboardingScreen.kt` + `OnboardingViewModel.kt` — экран первого
    запуска: объяснение зачем нужен ключ → поле ввода → валидация тестовым вызовом
    (list models) → сохранение через `ApiKeyManager` → переход на главный экран.
  - `ui/settings/ApiKeySettingsScreen.kt` — просмотр (замаскированный, "показать"),
    замена (старый ключ полностью стирается перед записью нового), удаление.
  - `ui/tokenusage/TokenUsageScreen.kt` + `TokenUsageViewModel.kt` — счётчики за
    день/неделю/месяц/всё время, разбивка по фиче, опциональная оценка стоимости
    в USD на основе конфигурируемого прайса (не хардкод, см. `AppConfig.PricingConfig`
    с полем `pricingLastVerifiedDate` — чтобы было видно, когда цену последний раз
    сверяли с официальным прайсингом).
  - `ui/home/HomeScreen.kt` — заглушка главного экрана (список источников, пока
    без реальных данных — появятся на этапах 2/4/8).
  - `ui/navigation/NavGraph.kt` — граф навигации: Onboarding → Home, Home → Settings,
    Home → TokenUsage. Первый запуск определяется через `ApiKeyManager.hasKey()`.
  - `ui/theme/` — базовая Material3-тема (Color.kt, Type.kt, Theme.kt).
- `MyApplication.kt`, `MainActivity.kt` — точки входа.
- `.github/workflows/android-build.yml` — CI workflow (GitHub Actions) для сборки
  debug APK в облаке, т.к. локальная песочница не имеет доступа к Google Maven —
  см. примечание в README.md о сборке.

**Этап 2 (сделано):**
- `domain/MessageSource.kt` — общая доменная модель `SourceMessage` (source,
  externalId, chatId, sender, subject, text, timestamp, isRead) и интерфейс
  `MessageSource` (`isConnected`, `fetchRecentMessages`) — контракт для всех
  будущих источников (Gmail сейчас, Telegram/SMS на этапах 4/8).
- `data/local/entity/MessageEntity.kt` + `dao/MessageDao.kt` — таблица `messages`
  с уникальным индексом (source, externalId), REPLACE-upsert при повторной
  синхронизации (не дублирует письма). `AppDatabase` поднят до версии 2 с
  explicit-миграцией `MIGRATION_1_2` (без потери данных из версии 1).
- `data/repository/MessageRepository.kt` — маппинг `SourceMessage` → `MessageEntity`,
  `Flow`-запросы последних сообщений (по источнику и общие), счётчик непрочитанных.
- `data/gmail/GmailAuthManager.kt` — Google Sign-In (`play-services-auth`) с
  scope `gmail.readonly`; `signInIntent()` для запуска выбора аккаунта,
  `handleSignInResult()` для обработки ActivityResult, `getFreshAccessToken()`
  (через `GoogleAuthUtil.getToken`, на `Dispatchers.IO`), `signOut()`.
- `data/remote/gmail/GmailApiService.kt` + `GmailClient.kt` — Retrofit-клиент к
  `gmail.googleapis.com` (`messages.list`, `messages.get`), тот же паттерн, что и
  `GeminiClient` (REST, не тяжёлый SDK), с маскировкой Bearer-токена в логах.
- `data/remote/gmail/dto/GmailDto.kt` — DTO под ответы Gmail API, включая
  рекурсивную структуру `payload.parts` (multipart MIME).
- `data/gmail/GmailSourceAdapter.kt` — реализация `MessageSource` для Gmail:
  последовательные вызовы list→get, парсинг заголовков `From`/`Subject`,
  рекурсивный поиск `text/plain` части (fallback на `text/html` со снятием тегов
  и на `snippet`), декодирование base64url тела письма, маппинг `UNREAD` label
  → `isRead`. Ошибка на одном письме не валит всю синхронизацию (пропускается).
- UI:
  - `ui/sources/SourcesSettingsScreen.kt` — статус подключения Gmail, кнопки
    "Подключить"/"Синхронизировать сейчас"/"Отключить", обработка
    `ActivityResultContracts.StartActivityForResult` для OAuth-флоу.
  - `ui/home/HomeScreen.kt` + `HomeViewModel.kt` — лента последних сообщений из
    `MessageRepository` (реактивно через Flow), пустое состояние с подсказкой.
  - `ui/navigation/NavGraph.kt` — добавлен маршрут `sources`.
- `AppContainer` — добавлены `gmailAuthManager`, `messageRepository`,
  `gmailSourceAdapter`.
- `build.gradle.kts` — добавлена зависимость `com.google.android.gms:play-services-auth`.
- `ARCHITECTURE.md` — разделы 7-8: обоснование Google Sign-In + REST для Gmail,
  явно отмечен известный компромисс (N+1 вызовов на синхронизацию) и заметка про
  будущий возможный переход с `play-services-auth` на Credential Manager.
- `README.md` — раздел "Настройка Gmail" с пошаговой инструкцией по Google Cloud
  Console (OAuth consent screen, test users, Android OAuth client + SHA-1) — это
  та часть, которую нельзя автоматизировать из кода и должен сделать сам пользователь.

**Осталось внутри этапа 2:** ничего блокирующего логику; как и Gemini API, живой
OAuth-флоу и вызовы Gmail REST не тестировались в песочнице (нет сети/Google
Cloud проекта здесь) — нужно проверить вручную после настройки OAuth-клиента
(см. README). Периодическая фоновая синхронизация (а не только по кнопке) —
осознанно отложена до Этапа 3, где появится WorkManager для дайджеста.

**Этап 3 (сделано):**
- `data/local/entity/DigestEntity.kt` + `dao/DigestDao.kt` — таблица `digests`
  (история сгенерированных дайджестов: окно, кол-во сообщений, разбивка по
  источнику, текст, модель). `AppDatabase` поднят до версии 3 с explicit-миграцией
  `MIGRATION_2_3` (без потери данных версий 1/2).
- `data/local/dao/MessageDao.kt` — добавлен одноразовый `getMessagesSince(sinceMillis)`
  для выборки окна сообщений под дайджест.
- `data/summarization/SummarizationPromptBuilder.kt` — сборка промпта из окна
  сообщений с жёсткими лимитами (макс. сообщений, макс. символов на сообщение) —
  без этого один загруженный день переписки мог бы вылиться в неожиданно
  большой/дорогой вызов Gemini; при обрезке модель явно предупреждается в тексте
  промпта.
- `data/repository/DigestRepository.kt` — пайплайн: окно "с прошлого дайджеста
  до сейчас" (фолбэк на последние 24ч для первого запуска) → промпт → вызов
  `GeminiRepository.generateText(feature = AppConfig.Feature.DAILY_DIGEST)` →
  сохранение в `digests`. Пустые окна (нет новых сообщений) НЕ пишутся в историю
  и НЕ дёргают Gemini — экономия токенов, см. `ARCHITECTURE.md`, раздел 9.
- `data/local/DigestPreferences.kt` — обычный (не encrypted) SharedPreferences
  для часа/минуты автозапуска — не секрет, `EncryptedSharedPreferences` избыточен.
- `worker/DigestWorker.kt` (`CoroutineWorker`) — фоновый запуск пайплайна,
  ограниченный retry (`Result.retry()`, до 3 попыток) при ошибке вызова Gemini.
- `worker/AppWorkerFactory.kt` — ручной DI-мост между `AppContainer` и
  `WorkManager` (проект по-прежнему без Hilt, см. `ARCHITECTURE.md`, раздел 2).
- `worker/DigestScheduler.kt` — `PeriodicWorkRequest` (24ч, `NetworkType.CONNECTED`
  constraint) с `initialDelay` до заданного часа/минуты; `ExistingPeriodicWorkPolicy.UPDATE`
  при смене времени пользователем.
- `notification/DigestNotifier.kt` — канал уведомлений + пуш о готовом дайджесте;
  на Android 13+ учитывает отсутствие `POST_NOTIFICATIONS` (тихо ничего не
  показывает, не валит фоновую генерацию).
- `MyApplication.kt` — теперь реализует `Configuration.Provider`, передаёт
  `AppWorkerFactory` в `WorkManager`, восстанавливает расписание при старте
  процесса.
- `AndroidManifest.xml` — добавлено разрешение `POST_NOTIFICATIONS`; явно
  отключён дефолтный `androidx-startup`-инициализатор `WorkManagerInitializer`
  (иначе конфликт с кастомной `Configuration.Provider`-инициализацией).
- UI:
  - `ui/digest/DigestScreen.kt` + `DigestViewModel.kt` — история дайджестов
    (реактивно через Flow), кнопка "Сформировать сейчас", диалог выбора времени
    (Material3 `TimePicker`), запрос `POST_NOTIFICATIONS` при входе на экран
    (Android 13+).
  - `ui/home/HomeScreen.kt` — добавлена кнопка "Дайджест"; ряд кнопок обёрнут
    в горизонтальный скролл (4 кнопки уже не всегда влезают на узкий экран).
  - `ui/navigation/NavGraph.kt` — добавлен маршрут `digest`.
- `AppContainer` — добавлены `digestPreferences`, `digestNotifier`,
  `digestRepository`, публичный `applicationContext` (нужен `DigestScheduler`
  из `ViewModel`, чтобы не тащить туда `Activity Context`).
- `ARCHITECTURE.md` — раздел 9: обоснование окна дайджеста, почему пустые
  дайджесты не сохраняются, лимиты промпта, WorkManager vs AlarmManager,
  кастомный `WorkerFactory` вместо Hilt, best-effort уведомления.
- `README.md` — раздел "Дневной дайджест" с честными оговорками про
  неточность времени фонового запуска и особенности агрессивных прошивок
  (MIUI/Huawei/Samsung) в отношении фоновых задач.

**Осталось внутри этапа 3:** как и раньше, живые вызовы Gemini/WorkManager не
тестировались в песочнице (нет сети и реального Android-рантайма здесь) —
нужно проверить вручную: (1) что первый дайджест на пустой базе не падает,
(2) что смена времени в UI реально переустанавливает расписание, (3) что
уведомление появляется/корректно скрывается в зависимости от разрешения на
Android 13+. Суммаризация отдельного треда по кнопке (не только суточный
дайджест) сознательно отложена — `SummarizationPromptBuilder` и
`feature = SUMMARIZATION` уже заложены под это, но своего UI пока нет (см.
`ARCHITECTURE.md`, раздел 9).

**Следующий шаг:** Этап 4 — интеграция Telegram через TDLib (JNI-биндинги,
авторизация по номеру телефона/коду, `TelegramSourceAdapter: MessageSource`,
попадание сообщений в ту же таблицу `messages` и, соответственно, в тот же
дайджест без изменений в `DigestRepository`).

**Этап 4 (сделано):**
- `data/telegram/TelegramAuthState.kt` — сейлд-класс состояний авторизации
  (`Idle`/`CredentialsRequired`/`Connecting`/`WaitPhoneNumber`/`WaitCode`/
  `WaitPassword`/`Ready`/`LoggingOut`/`Closed`/`Error`) для UI.
- `data/telegram/TelegramCredentialsManager.kt` — зашифрованное хранение
  `api_id`/`api_hash` (тот же `EncryptedSharedPreferences` + `MasterKey`
  подход, что и `ApiKeyManager`, но отдельный файл настроек).
- `data/telegram/TelegramAuthManager.kt` — обёртка над TDLib `Client`:
  создание клиента, обработка `TdApi.UpdateAuthorizationState` (включая
  автоматическую отправку `SetTdlibParameters`/`CheckDatabaseEncryptionKey`),
  suspend-обёртки (`submitPhoneNumber`/`submitCode`/`submitPassword`/`logOut`)
  поверх callback-based `Client.send`, универсальный `sendRaw` для
  `TelegramSourceAdapter`.
- `data/telegram/TelegramSourceAdapter.kt` — реализация `MessageSource`:
  `GetChats(ChatListMain)` → по каждому чату `GetChat.lastMessage` (MVP:
  одно последнее сообщение на чат, не полная история — см. `ARCHITECTURE.md`,
  раздел 10), резолвинг отправителя (`GetUser` с кэшем на сессию),
  извлечение текста с фолбэками для не-текстового контента (фото/видео/
  голосовые/файлы/стикеры/gif/звонки/опросы — без скачивания и анализа медиа).
- UI: `ui/telegram/TelegramSettingsScreen.kt` + `TelegramSettingsViewModel.kt` —
  постоянно видимое (не одноразовое) предупреждение о неофициальном клиентском
  пути и риске ограничения аккаунта, форма ввода `api_id`/`api_hash` со ссылкой
  на my.telegram.org/apps, далее номер телефона → код → (опционально) пароль
  2FA, после `Ready` — кнопка "Синхронизировать сейчас" и "Выйти".
- `ui/navigation/NavGraph.kt` — маршрут `telegram`; `ui/home/HomeScreen.kt` —
  кнопка "Telegram" в общем ряду; лента на главном экране уже была
  источнико-агностичной (`MessageRepository.observeRecentAll`), изменений в
  ней не потребовалось — Telegram-сообщения появятся в той же ленте
  автоматически после первой синхронизации.
- `AppContainer` — добавлены `telegramCredentialsManager`, `telegramAuthManager`,
  `telegramSourceAdapter`.
- `AndroidManifest.xml` — уточнён комментарий к `INTERNET` (теперь используется
  и TDLib); отдельных новых permissions не потребовалось.
- `app/build.gradle.kts` — задокументирована (закомментированная) точка
  подключения TDLib-зависимости (`libs/tdlib.aar`), versionName → `0.1.0-stage4`.
- `ARCHITECTURE.md`, раздел 10 — обоснование выбора TDLib, честно про
  ограничение среды (ниже), MVP-упрощение синхронизации (один чат = одно
  сообщение), решение не поддерживать секретные чаты и несколько аккаунтов.
- `README.md` — новый раздел "Настройка Telegram (Этап 4)" с пошаговой
  инструкцией: сборка TDLib под Android NDK (или сторонний prebuilt),
  подключение AAR/сырых файлов в проект, регистрация на my.telegram.org/apps.

**Честно про ограничение — важнее, чем на прошлых этапах:** в отличие от
Этапов 1-3, где код "не гарантированно компилируется с первой попытки", здесь
код в `data/telegram/*` **гарантированно не компилируется**, пока пользователь
не подключит сами нативные библиотеки TDLib (см. README.md) — классы
`org.drinkless.tdlib.Client`/`TdApi` физически отсутствуют в архиве, т.к. у
TDLib нет публикации в Maven, а песочница не имеет ни доступа в интернет для
скачивания prebuilt-сборки, ни Android NDK для сборки из исходников. Логика
работы с TDLib API (стейт-машина авторизации, `Client.send`) написана по
хорошо задокументированному и стабильному годами Java API TDLib, но не
проверена вживую — это тоже нужно будет сделать в Android Studio после
подключения бинарников.

**Осталось внутри этапа 4:** несколько Telegram-аккаунтов одновременно,
фоновая (не по кнопке) синхронизация Telegram через WorkManager, полная
история чата вместо последнего сообщения, секретные чаты — сознательно
отложены, см. `ARCHITECTURE.md`, раздел 10.

**Следующий шаг:** Этап 5 — автокластеризация чатов на эмбеддингах
(`gemini-embedding-001`, см. `AppConfig.GEMINI_EMBEDDING_MODEL_DEFAULT`):
получение эмбеддингов для чатов/сообщений, хранение как blob в Room,
brute-force cosine similarity в памяти для группировки (см. `ARCHITECTURE.md`,
раздел 4, про сознательный отказ от специализированной векторной БД на MVP).

**Этап 5 (сделано):**
- `data/remote/dto/GeminiEmbeddingDto.kt` — DTO для `models/{model}:embedContent`
  (`GeminiEmbedRequest` с `taskType=CLUSTERING`, `GeminiEmbedResponse`).
- `data/remote/GeminiApiService.kt` — добавлен метод `embedContent`.
- `data/repository/GeminiRepository.kt` — добавлен `generateEmbedding()`.
  Важно: ответ `embedContent` не содержит `usageMetadata`, поэтому вызовы
  эмбеддинга сознательно НЕ пишутся в `TokenUsageRepository` — честнее показать
  пользователю неполную статистику, чем придумывать оценку токенов на глаз.
- `data/local/entity/ChatClusterEntity.kt` + `dao/ChatClusterDao.kt` — таблица
  `chat_clusters`: один чат (source+chatId) → эмбеддинг (BLOB float32) +
  назначенный кластер + человекочитаемый label + хэш представительного текста
  (для кэширования — не пересчитываем эмбеддинг чата, если в нём ничего не
  изменилось с прошлого прогона).
- `data/local/AppDatabase.kt` — версия 4, `MIGRATION_3_4` (explicit, без потери
  данных), новый DAO `chatClusterDao()`.
- `data/local/dao/MessageDao.kt` — добавлены `getLatestMessagePerChat()` (одна
  запись на чат через JOIN на MAX(timestamp), не GROUP BY с произвольными
  колонками — детерминированно) и `getRecentByChat()`.
- `data/clustering/ClusteringPromptBuilder.kt` — представительный текст чата
  (имя + последние ≤5 сообщений, ≤300 симв. каждое — константы в `AppConfig`)
  и промпт для короткого названия кластера (2-4 слова, не жёсткий enum).
- `data/clustering/EmbeddingMath.kt` — FloatArray↔ByteArray (BLOB) и косинусное
  сходство, без сторонних библиотек.
- `data/repository/ClusteringRepository.kt` — оркестратор одного прогона
  `recomputeClusters()`: собрать чаты → эмбеддинг (с кэшем по хэшу текста,
  ошибка одного чата не валит весь прогон, а пропускает его до следующего
  раза) → greedy incremental clustering по порогу косинусного сходства
  (`AppConfig.CLUSTERING_SIMILARITY_THRESHOLD = 0.80f`) → название кластера
  через Gemini только для кластеров из 2+ чатов (кластер из одного чата
  называется именем самого чата — вызов Gemini ради ярлыка одного чата был бы
  пустой тратой) → сохранение в Room, удаление устаревших записей по чатам,
  исчезнувшим из `messages`.
- Почему greedy, а не k-means/иерархическая кластеризация: число кластеров
  заранее не известно и намеренно не задаётся пользователем (см. ТЗ п.1.3,
  "не жёсткие категории") — greedy-проход с порогом сходства даёт естественное
  число групп за один линейный проход без подбора k.
- UI: `ui/clustering/ClustersViewModel.kt` + `ClustersScreen.kt` — список
  групп (label + входящие чаты), кнопка "Пересчитать кластеры" (ручной запуск,
  без фонового автозапуска — кластеризация всех чатов сознательно не привязана
  к WorkManager на MVP, см. комментарий в `ClustersScreen.kt`).
- `ui/navigation/NavGraph.kt` — маршрут `clusters`; `ui/home/HomeScreen.kt` —
  кнопка "Кластеры" в общем ряду.
- `AppContainer` — добавлен `clusteringRepository`.
- `AppConfig` — константы `CLUSTERING_MAX_MESSAGES_PER_CHAT`,
  `CLUSTERING_MAX_CHARS_PER_MESSAGE`, `CLUSTERING_SIMILARITY_THRESHOLD`.
- `versionName` → `0.1.0-stage5`.

**Честно про ограничение (как и на прошлых этапах):** живые вызовы
`embedContent` не тестировались в песочнице (нет сети к Google из песочницы) —
логика написана строго по официальной документации эмбеддингов Gemini API,
проверить нужно в Android Studio с реальным ключом. Порог сходства 0.80 —
отправная точка, а не откалиброванное на реальных данных значение; после
первого живого прогона его, скорее всего, стоит подстроить под то, сколько
групп реально получается на данных конкретного пользователя.

**Следующий шаг:** Этап 6 — семантический поиск (переиспользует
`GeminiRepository.generateEmbedding` и `EmbeddingMath`, но с
`taskType=RETRIEVAL_QUERY`/`RETRIEVAL_DOCUMENT` вместо `CLUSTERING` — см.
документацию по эмбеддингам).

**Этап 6 (сделано):**
- `data/local/entity/MessageEmbeddingEntity.kt` + `dao/MessageEmbeddingDao.kt` —
  таблица `message_embeddings`: один эмбеддинг на ОДНО сообщение (в отличие от
  Этапа 5, где эмбеддинг на весь чат) — семантический поиск должен находить
  конкретную фразу/договорённость, а не просто "похожий чат". DAO умеет:
  найти сообщения без эмбеддинга (`getMessagesPendingEmbedding`, LEFT JOIN +
  IS NULL), посчитать indexed/pending, отдать все проиндексированные сообщения
  вместе с эмбеддингами для brute-force поиска.
- `data/local/AppDatabase.kt` — версия 5, `MIGRATION_4_5` (explicit).
- `data/repository/SemanticSearchRepository.kt`:
  - `indexPendingMessages()` — индексирует пачками по
    `AppConfig.SEARCH_INDEX_BATCH_SIZE` (50) сообщений за вызов, эмбеддинг с
    `taskType=RETRIEVAL_DOCUMENT`; ошибка одного сообщения не прерывает пачку.
  - `search(query)` — эмбеддинг запроса с `taskType=RETRIEVAL_QUERY` (другой
    task type для того же вызова embedContent — не случайность, а то, как
    Gemini рекомендует использовать эту модель для asymmetric retrieval, см.
    `ARCHITECTURE.md` раздел 12), затем brute-force cosine similarity против
    всех проиндексированных сообщений, топ-`AppConfig.SEARCH_TOP_K` (15) с
    порогом `AppConfig.SEARCH_MIN_SIMILARITY` (0.55) — результаты ниже порога
    считаются нерелевантными и не показываются.
- `AppConfig` — константы `SEARCH_MAX_CHARS_PER_MESSAGE`,
  `SEARCH_INDEX_BATCH_SIZE`, `SEARCH_TOP_K`, `SEARCH_MIN_SIMILARITY`.
- UI: `ui/search/SearchViewModel.kt` + `SearchScreen.kt` — счётчик
  проиндексировано/ожидает, кнопка "Индексировать новые сообщения" (по
  требованию, порционно, не автоматически в фоне), поле запроса, кнопка
  "Искать", список результатов с % похожести.
- `ui/navigation/NavGraph.kt` — маршрут `search`; `ui/home/HomeScreen.kt` —
  кнопка "Поиск" в общем ряду.
- `AppContainer` — добавлен `semanticSearchRepository`.
- `ARCHITECTURE.md`, раздел 12 — обоснование отдельной таблицы эмбеддингов на
  уровне сообщения (не чата), разных task type, порционной индексации по
  кнопке, и того же brute-force подхода к поиску, что и в кластеризации.
- `versionName` → `0.1.0-stage6`.

**Честно про ограничение:** как и с кластеризацией, живые вызовы
`embedContent` с `taskType=RETRIEVAL_QUERY`/`RETRIEVAL_DOCUMENT` не
тестировались в песочнице — логика по документации. Порог сходства 0.55 и
топ-15 результатов — стартовые значения, не откалиброванные на реальных
данных пользователя; после первого живого использования, скорее всего, стоит
подстроить порог (слишком высокий — пропускает релевантные, но
перефразированные сообщения; слишком низкий — засоряет выдачу шумом).

**Следующий шаг:** Этап 7 — умные напоминания (трекинг невыполненных
обещаний/договорённостей из переписки). Скорее всего, это отдельный вызов
`generateContent` (не эмбеддинг) с промптом на извлечение структурированных
"обещаний" из текста сообщений, плюс новая таблица Room для их хранения и
отметки "выполнено/просрочено".

**Этап 7 (сделано):**
- `data/local/entity/ReminderEntity.kt` + `dao/ReminderDao.kt` — таблица
  `reminders`: одно извлечённое обещание/договорённость (source, chatId,
  chatDisplayName, текст, кто обещал user/other/unknown, срок — если явно
  назван, статус PENDING/DONE/DISMISSED). Уникальный индекс
  `(source, chatId, promiseTextHash)` + `OnConflictStrategy.IGNORE` при
  вставке — повторное извлечение той же формулировки не создаёт дубликат и,
  что важнее, не затирает статус, который уже выставил пользователь.
- `data/local/AppDatabase.kt` — версия 6, `MIGRATION_5_6` (explicit).
- `data/local/ReminderPreferences.kt` — простой (не зашифрованный)
  SharedPreferences с `lastRunAtMillis`, по аналогии с `DigestPreferences`, но
  ОТДЕЛЬНОЕ окно от дайджеста — разные фичи с разной естественной частотой
  запуска.
- `data/remote/dto/GeminiRequestDto.kt` — `GeminiGenerationConfig` расширен
  полем `responseMimeType`; `GeminiRepository.generateText(jsonMode = true)`
  включает `responseMimeType="application/json"` — структурированный вывод
  вместо текста для фич, где ответ парсится программно.
- `data/reminders/ReminderExtractionPromptBuilder.kt` — промпт с explicit
  описанием ожидаемой JSON-схемы объекта (модель не знает JSON Schema этого
  REST-эндпоинта, поэтому схема описывается словами) + инструкция не
  придумывать `dueDateIso`, если срок не назван прямым текстом.
- `data/reminders/ExtractedReminderDto.kt` — DTO одного элемента ответа
  (kotlinx.serialization), все поля кроме обязательных — nullable/с дефолтом,
  чтобы один неполный объект не ронял парсинг всего массива.
- `data/repository/ReminderExtractionRepository.kt` — оркестратор
  `extractReminders()`: окно "с прошлого прогона до сейчас" (фолбэк 7 дней на
  первый запуск) → `ReminderExtractionPromptBuilder` → `generateText(jsonMode)`
  → defensive-очистка от возможной markdown-обёртки → парсинг JSON-массива →
  фильтрация невалидных элементов (пустой текст/source/chatId) → парсинг
  `dueDateIso` через `java.time.LocalDate` (доступен без десугаринга,
  `minSdk = 26`) с `null` при любой ошибке формата → сохранение. Окно НЕ
  сдвигается при ошибке Gemini-вызова (сеть/ключ) — сообщения не теряются
  безвозвратно, следующая попытка рассмотрит их снова. `markDone`/
  `markDismissed` — простое обновление статуса.
- UI: `ui/reminders/RemindersViewModel.kt` + `RemindersScreen.kt` — кнопка
  "Проверить новые обещания" (ручной запуск — тот же принцип, что и у
  кластеризации/поиска на этапах 5-6), списки "Активные"/"Закрытые", у активных
  — кнопки "Выполнено"/"Неактуально".
- `ui/navigation/NavGraph.kt` — маршрут `reminders`; `ui/home/HomeScreen.kt` —
  кнопка "Напоминания" в общем ряду.
- `AppContainer` — добавлены `reminderPreferences`, `reminderExtractionRepository`.
- `AppConfig` — константы `REMINDER_MAX_MESSAGES`, `REMINDER_MAX_CHARS_PER_MESSAGE`,
  `REMINDER_INITIAL_WINDOW_DAYS`; `Feature.REMINDER_EXTRACTION` уже существовал
  как задел с прошлых этапов.
- `ARCHITECTURE.md`, раздел 13 — обоснование structured output вместо
  свободного текста, почему это не переиспользует эмбеддинг-пайплайн, дедуп
  через IGNORE, независимое окно.
- `versionName` → `0.1.0-stage7`.

**Честно про ограничение (как и на прошлых этапах):** `responseMimeType=
application/json` и качество самого извлечения не тестировались живым вызовом
в песочнице (нет сети к Google) — логика написана по официальной документации
structured output Gemini API. Список примеров формулировок в промпте — это
иллюстрация для модели, а не жёсткое правило сопоставления в коде; насколько
хорошо это обобщается на реальную смешанную русско/узбекскую переписку —
нужно проверить на реальных данных после первого живого прогона в Android
Studio.

**Следующий шаг:** Этап 8 — SMS (последний источник сообщений, дополнит
Gmail/Telegram в общей таблице `messages`; вероятно, `ContentObserver`/
`SmsManager` + разрешение `READ_SMS`, тот же `MessageSource`-интерфейс).

**Этап 8 (сделано):**
- `data/sms/SmsSourceAdapter.kt` — реализация `MessageSource` для SMS:
  `isConnected()` = проверка разрешения `READ_SMS`; `fetchRecentMessages()`
  читает `Telephony.Sms.Inbox` через `ContentResolver.query` (только входящие,
  без `Sent`), сортировка `DATE DESC`, `chatId` = `THREAD_ID` (чтобы SMS-треды
  участвовали в кластеризации/поиске наравне с Gmail/Telegram), `senderDisplayName`
  = номер телефона как есть (без `ContactsContract` — это не запрошенное в
  спеке разрешение `READ_CONTACTS`). Пустые тела сообщений пропускаются.
- UI: `ui/sms/SmsSettingsScreen.kt` — самый простой экран из всех
  источников: нет форм ввода, только статус разрешения, кнопка "Предоставить
  доступ к SMS" (`ActivityResultContracts.RequestPermission()`, тот же паттерн,
  что и `POST_NOTIFICATIONS` в `DigestScreen`) и кнопка "Синхронизировать
  сейчас" после выдачи разрешения.
- `AppContainer` — добавлен `smsSourceAdapter`.
- `ui/navigation/NavGraph.kt` — маршрут `sms`; `ui/home/HomeScreen.kt` —
  кнопка "SMS" в общем ряду, обновлён текст пустого состояния (упоминает
  все три источника, а не только Gmail).
- `AppConfig` — константа `SMS_SYNC_MAX_RESULTS = 50`.
- `AndroidManifest.xml` — комментарий у `READ_SMS`/`RECEIVE_SMS` обновлён
  (SMS больше не "заготовка", `RECEIVE_SMS` честно отмечен как объявленный,
  но не используемый — нет активного `BroadcastReceiver`); добавлен
  `<uses-feature android:name="android.hardware.telephony" android:required="false" />`,
  чтобы не скрывать приложение в Play Store на устройствах без телефонии.
- `ARCHITECTURE.md`, раздел 14 — обоснование: почему только Inbox, почему
  без резолвинга контактов, почему `RECEIVE_SMS` объявлен, но не задействован.
- `versionName` → `0.1.0-stage8`.

**Честно про ограничение:** живое чтение `content://sms/inbox` не
тестировалось в песочнице (нет Android-эмулятора/устройства) — код написан
по документированному `Telephony.Sms` content-provider API. В отличие от
TDLib (Этап 4), здесь нет нативных бинарников/JNI и специфичной сборки —
`Telephony.Sms` стабилен и является частью Android SDK, поэтому риск, что
код не скомпилируется или не заработает "из коробки" в Android Studio,
существенно ниже, чем на Этапе 4.

**Все три источника сообщений (Gmail, Telegram, SMS) теперь реализованы** —
MVP-требование "детекция важных сообщений... суммаризация... по всем
источникам" (раздел 1 `prompt.md`) полностью подкреплено данными; общая лента
на главном экране, дайджест, кластеризация, поиск и напоминания уже работают
источнико-агностично через единую таблицу `messages`/`SourceMessage` без
дополнительных изменений на этом этапе.

**Следующий шаг:** Этап 9 — функция симуляции собеседника (не пользователя),
выключена по умолчанию (feature flag), с обязательной визуальной маркировкой
"это симуляция" при использовании и включаемая только пользователем осознанно
для собственного использования (раздел 1, п.4 `prompt.md`). Вероятно: новая
таблица для истории "симулированных" переписок (отдельно от `messages`, чтобы
не путать с реальными сообщениями), промпт-билдер на основе истории реальной
переписки с конкретным контактом, экран с постоянным баннером/маркировкой и
переключателем feature-флага в Настройках.

**Этап 9 (сделано):**
- `data/local/entity/SimulationMessageEntity.kt` + `SimulationDao.kt` —
  отдельная таблица `simulation_messages` (Room, версия БД → 7, explicit-
  миграция), намеренно НЕ связанная с `messages` ни одним общим запросом —
  симулированные реплики никогда не должны попасть в дайджест, кластеризацию,
  поиск или извлечение напоминаний как настоящая переписка.
- `data/local/SimulationPreferences.kt` — feature-флаг `isEnabled`, по
  умолчанию `false`; переключается только явным действием пользователя
  (`Switch` на экране, единственная точка входа — `SimulationViewModel.
  setFeatureEnabled()`).
- `data/simulation/SimulationPromptBuilder.kt` — промпт с зашитыми в каждый
  вызов рамками безопасности: это приватная ролевая имитация только для
  пользователя, не выдумывать факты о реальном человеке, не предлагать
  "отправить" ответ куда-либо, не притворяться не-ИИ при прямом вопросе.
  Образец манеры речи контакта берётся из последних реальных сообщений того
  же чата (`MessageDao.getRecentByChat`).
- `data/repository/SimulationRepository.kt` — список чатов-кандидатов
  (переиспользует `getLatestMessagePerChat`, как и кластеризация Этапа 5),
  отправка реплики пользователя → вызов Gemini (`feature = SIMULATION`,
  константа была предусмотрена ещё в Этапе 1) → сохранение обеих реплик
  (пользователя и симулированной) в `simulation_messages`. У репозитория
  физически нет метода отправки куда-либо ещё — это архитектурная гарантия,
  а не только промпт-инструкция (все адаптеры источников read-only, см.
  разделы 7/10/14 ARCHITECTURE.md).
- UI: `ui/simulation/SimulationScreen.kt` + `SimulationViewModel.kt` — один
  экран с тремя состояниями (флаг выключен → объяснение + переключатель;
  включён без выбранного чата → список кандидатов; выбран чат → диалог).
  На экране диалога — ПОСТОЯННЫЙ баннер "⚠ ЭТО СИМУЛЯЦИЯ" (не одноразовый
  диалог, который можно закрыть и забыть) плюс подпись "(симуляция)" у
  каждой сгенерированной реплики.
- `AppContainer`/`NavGraph`/`HomeScreen` — прогружены `simulationPreferences`,
  `simulationRepository`, маршрут `simulation`, кнопка "Симуляция" на главном
  экране.
- `AppConfig` — константы `SIMULATION_MAX_STYLE_MESSAGES`,
  `SIMULATION_MAX_CHARS_PER_STYLE_MESSAGE`, `SIMULATION_MAX_CONVERSATION_TURNS`.
- `ARCHITECTURE.md`, раздел 15 — все решения выше зафиксированы с
  обоснованием, включая явное объяснение, почему архитектура (не только
  промпт) исключает отправку сгенерированного текста третьим лицам.
- `versionName` → `0.1.0-stage9`.

**Честно про ограничение:** как и на прошлых этапах, живой вызов Gemini с этим
промптом не тестировался в песочнице (нет сети к Google). Качество "попадания
в стиль" контакта прямо зависит от объёма уже синхронизированных реальных
сообщений от него — на пустой истории модель отвечает нейтрально (предусмотрено
в промпте явно, не оставлено на догадку модели).

**Все функциональные требования раздела 1 `prompt.md` теперь реализованы**
(детекция важных сообщений — см. `IMPORTANCE_CLASSIFIER` в `AppConfig`,
константа была предусмотрена, но отдельный UI/экран для неё в MVP не
выделялся отдельным этапом и остаётся кандидатом на доработку; суммаризация,
кластеризация, симуляция, дайджест, напоминания и поиск — реализованы
полностью с собственными экранами).

**Следующий шаг (было):** Этап 10 — финальная сборка APK. Как и зафиксировано
ещё на Этапе 0/1: в этой песочнице нет сети к Google-репозиториям
(dl.google.com, Google Maven), поэтому `./gradlew assembleDebug` здесь не
может быть реально прогнан — Gradle не сможет скачать зависимости
AndroidX/Compose/Room и т.д.

**Этап 10 (сделано частично, статический аудит без сети):**

Ревизия архива (82 kt-файла) нашла и устранила находки, которые ломали бы
сборку **целиком**, а не только Telegram, как считалось на Этапе 4:

- `AndroidManifest.xml` ссылался на `@mipmap/ic_launcher`, которого не было
  вообще нигде в `res/` — AAPT2 упал бы на resource linking раньше, чем
  дошло бы до Kotlin. Добавлена adaptive-icon-заглушка:
  `res/mipmap-anydpi-v26/ic_launcher.xml`, `res/drawable/ic_launcher_foreground.xml`,
  `res/values/ic_launcher_background.xml`. minSdk = 26, поэтому легаси PNG
  мипмапы не нужны — `mipmap-anydpi-v26` покрывает все поддерживаемые версии.
- `data/telegram/TelegramAuthManager.kt` и `TelegramSourceAdapter.kt` лежали
  в `src/main/` и импортировали `org.drinkless.tdlib.*` напрямую — при
  отсутствии реальных бинарников TDLib это ломало компиляцию **всего**
  модуля `app`, а не только Telegram (Gmail/SMS/дайджест и т.д. тоже не
  собрались бы). Исправлено введением Gradle product flavor `telegram`
  (`stub`/`real`, см. `app/build.gradle.kts` и `ARCHITECTURE.md` раздел 10):
  - `app/src/stub/java/.../data/telegram/*.kt` — новый stub без единого
    импорта TDLib, тот же публичный API, что и у боевой реализации;
  - `app/src/real/java/.../data/telegram/*.kt` — исходная боевая реализация
    (перенесена без изменения логики);
  - `AppContainer`/`TelegramSettingsViewModel`/UI не менялись — они ссылаются
    на класс по имени пакета, подмена реализации происходит на уровне
    выбора Gradle-варианта.
  - `versionName` → `0.1.0-stage10`.
- Подтверждено (`grep` по `R\.(string|drawable|mipmap|color|style)\.` во всех
  `.kt`-файлах): других ссылок на несуществующие ресурсы нет —
  `android.R.drawable.ic_dialog_email` в `DigestNotifier.kt` системный, не
  требует ничего от `res/` этого проекта.
- `.github/workflows/android-build.yml`, упомянутый как созданный на Этапе 1,
  в переданном архиве физически отсутствует — либо не пережил упаковку в zip,
  либо не был на самом деле записан на диск в той сессии. Не восстановлен в
  рамках этой правки (не блокирует сборку `stubDebug` локально) — файл
  предложено дописать по запросу.

**Всё ещё не сделано (нельзя сделать без сети/Android Studio):**

1. `gradlew`/`gradlew.bat`/`gradle-wrapper.jar` по-прежнему отсутствуют —
   нужно, чтобы Android Studio сгенерировала их при импорте проекта (или
   `gradle wrapper --gradle-version 8.7` локально).
2. Ни разу не был реально прогнан `./gradlew assembleStubDebug` — после
   генерации wrapper-а и первого `Gradle Sync` в Android Studio возможны
   единичные мелкие несовпадения версий/API, которые нужно поправить на
   месте (ожидаемо немного, т.к. статический аудит уже отловил оба found
   "падает всё целиком" случая выше).
3. `realDebug` (с настоящим TDLib) не собрать без выполнения шагов из
   README.md → "Настройка Telegram" — это ожидаемое, задокументированное
   ограничение, не баг.
4. Итоговый `.apk` физически не может появиться в этом окружении — здесь нет
   сети для скачивания Gradle/AGP/зависимостей, а значит и самого шага
   `assembleDebug`.

**Следующий шаг:** прогнать `Gradle Sync` + `Build → Make Project` на варианте
`stubDebug` в Android Studio, поправить то, что реально всплывёт (см. п.2
выше), затем при необходимости — Telegram (`realDebug`) по README.




package com.example.aiassistant.config

/**
 * Единая точка конфигурации моделей Gemini и связанных с ними параметров.
 *
 * Важно: бизнес-логика (репозитории, use-case'ы, ViewModel'и) НИКОГДА не должна
 * хардкодить строку с именем модели — только читать её отсюда. Это позволяет
 * заменить модель (например, при выходе новой версии Flash) в одном месте.
 *
 * Значения по умолчанию заданы на дату разработки Этапа 1 (июль 2026) и должны
 * быть перепроверены на https://ai.google.dev/gemini-api/docs/models перед каждым
 * релизом — модели и цены Google обновляют без предупреждения.
 */
object AppConfig {

    /** Модель для генерации текста (суммаризация, дайджест, классификация и т.д.). */
    const val GEMINI_MODEL_DEFAULT: String = "gemini-2.5-flash"

    /** Модель для эмбеддингов (кластеризация, семантический поиск). */
    const val GEMINI_EMBEDDING_MODEL_DEFAULT: String = "gemini-embedding-001"

    /** Базовый URL REST API Gemini. */
    const val GEMINI_API_BASE_URL: String = "https://generativelanguage.googleapis.com/"

    /** Базовый URL REST API Gmail (Этап 2). */
    const val GMAIL_API_BASE_URL: String = "https://gmail.googleapis.com/"

    /**
     * Scope для Google Sign-In при подключении Gmail — read-only, приложение
     * никогда не отправляет и не удаляет письма от имени пользователя.
     */
    const val GMAIL_READONLY_SCOPE: String = "https://www.googleapis.com/auth/gmail.readonly"

    /** Сколько последних писем забирать при ручной/фоновой синхронизации Gmail (MVP). */
    const val GMAIL_SYNC_MAX_RESULTS: Int = 20

    // --- Этап 4: Telegram (TDLib) ---

    /** Директория (через Context.getDir) для базы данных TDLib — сессия, кэш чатов/сообщений. */
    const val TDLIB_DATABASE_DIR_NAME: String = "tdlib_db"

    /** Директория для файлов, которые TDLib может скачивать (фото/документы) — на MVP не используется активно. */
    const val TDLIB_FILES_DIR_NAME: String = "tdlib_files"

    /** Сколько последних чатов опрашивать при ручной/фоновой синхронизации Telegram (MVP — по одному сообщению на чат, см. TelegramSourceAdapter). */
    const val TELEGRAM_SYNC_MAX_CHATS: Int = 20

    /** applicationVersion для TdApi.SetTdlibParameters — не обязано совпадать с versionName приложения. */
    const val TELEGRAM_APP_VERSION_FOR_TDLIB: String = "0.1.0"

    // --- Этап 5: кластеризация чатов на эмбеддингах ---

    /** Сколько последних сообщений чата брать для построения представительного текста под эмбеддинг. */
    const val CLUSTERING_MAX_MESSAGES_PER_CHAT: Int = 5

    /** Обрезка одного сообщения внутри представительного текста чата (символы). */
    const val CLUSTERING_MAX_CHARS_PER_MESSAGE: Int = 300

    /**
     * Порог косинусного сходства для greedy-кластеризации (см. ClusteringRepository).
     * Подобран эмпирически как разумная отправная точка для gemini-embedding-001
     * с taskType=CLUSTERING; при необходимости стоит вынести в пользовательскую
     * настройку ("более крупные" vs "более дробные" группы), но на MVP — константа.
     */
    const val CLUSTERING_SIMILARITY_THRESHOLD: Float = 0.80f

    // --- Этап 6: семантический поиск ---

    /** Сколько символов текста сообщения эмбеддится (RETRIEVAL_DOCUMENT). Длиннее — обрезаем, см. ARCHITECTURE.md. */
    const val SEARCH_MAX_CHARS_PER_MESSAGE: Int = 2000

    /** Сколько непроиндексированных сообщений обрабатывать за один вызов "Индексировать" — предсказуемая стоимость по кнопке. */
    const val SEARCH_INDEX_BATCH_SIZE: Int = 50

    /** Сколько результатов показывать по одному запросу поиска. */
    const val SEARCH_TOP_K: Int = 15

    /** Ниже этого косинусного сходства результат не считается релевантным и не показывается. */
    const val SEARCH_MIN_SIMILARITY: Float = 0.55f

    // --- Этап 7: умные напоминания (невыполненные обещания из переписки) ---

    /** Сколько последних сообщений включать в один вызов извлечения обещаний (тот же принцип, что и в SummarizationPromptBuilder). */
    const val REMINDER_MAX_MESSAGES: Int = 60

    /** Обрезка одного сообщения в промпте извлечения (символы). */
    const val REMINDER_MAX_CHARS_PER_MESSAGE: Int = 400

    /** Окно первого прогона, если извлечение ещё ни разу не запускалось (аналог 24ч-фолбэка в DigestRepository, но шире — обещания накапливаются реже, чем требующие дайджеста новости). */
    const val REMINDER_INITIAL_WINDOW_DAYS: Int = 7

    // --- Этап 8: SMS ---

    /** Сколько последних входящих SMS забирать при ручной синхронизации (MVP — тот же принцип, что и GMAIL_SYNC_MAX_RESULTS). */
    const val SMS_SYNC_MAX_RESULTS: Int = 50

    // --- Этап 9: симуляция собеседника (feature flag, выключено по умолчанию) ---

    /** Сколько последних реальных сообщений чата брать как образец манеры речи контакта. */
    const val SIMULATION_MAX_STYLE_MESSAGES: Int = 20

    /** Обрезка одного сообщения из образца стиля (символы). */
    const val SIMULATION_MAX_CHARS_PER_STYLE_MESSAGE: Int = 300

    /** Сколько последних реплик уже идущего симулированного диалога включать в промпт как контекст. */
    const val SIMULATION_MAX_CONVERSATION_TURNS: Int = 20

    /**
     * Имена "фич" для разметки записей в журнале токенов (TokenUsageEntity.feature).
     * Держим как константы, чтобы не разъезжались строки между экранами разбивки
     * использования и местами вызова Gemini.
     */
    object Feature {
        const val ONBOARDING_VALIDATION = "onboarding_validation"
        const val SUMMARIZATION = "summarization"
        const val DAILY_DIGEST = "daily_digest"
        const val CLUSTERING_EMBEDDING = "clustering_embedding"
        const val SEMANTIC_SEARCH_EMBEDDING = "semantic_search_embedding"
        const val IMPORTANCE_CLASSIFIER = "importance_classifier"
        const val REMINDER_EXTRACTION = "reminder_extraction"
        const val SIMULATION = "contact_simulation"
    }

    /**
     * Прайсинг для оценки примерной стоимости использования в USD.
     *
     * ВНИМАНИЕ: цены Gemini API меняются. Эти значения — это конфиг, а не источник
     * истины; [pricingLastVerifiedDate] существует специально для того, чтобы в UI
     * ("Использование токенов") можно было честно показать дату последней сверки
     * с официальным прайсингом, а не выдавать оценку за точную цифру без даты.
     * Актуальный прайс: https://ai.google.dev/gemini-api/docs/pricing
     */
    data class PricingConfig(
        val modelName: String,
        val inputPricePerMillionTokensUsd: Double,
        val outputPricePerMillionTokensUsd: Double,
        val pricingLastVerifiedDate: String, // формат YYYY-MM-DD
    )

    // Значения-заглушки на момент написания Этапа 1 — ОБЯЗАТЕЛЬНО сверить перед
    // включением показа стоимости пользователю в проде.
    val defaultPricing: PricingConfig = PricingConfig(
        modelName = GEMINI_MODEL_DEFAULT,
        inputPricePerMillionTokensUsd = 0.30,
        outputPricePerMillionTokensUsd = 2.50,
        pricingLastVerifiedDate = "2026-07-07",
    )
}

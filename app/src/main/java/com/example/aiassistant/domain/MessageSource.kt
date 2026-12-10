package com.example.aiassistant.domain

/** Тип источника сообщения — используется и в domain, и как строка в Room/UI. */
enum class MessageSourceType {
    GMAIL,
    TELEGRAM,
    SMS,
}

/**
 * Единая доменная модель сообщения независимо от источника (Gmail/Telegram/SMS).
 * Суммаризация, классификатор важности, кластеризация и поиск работают только
 * с этой моделью — не знают про специфику конкретного источника.
 * См. ARCHITECTURE.md, раздел 5.
 */
data class SourceMessage(
    val source: MessageSourceType,
    /** ID сообщения в системе источника (Gmail message id, Telegram message id, SMS id). */
    val externalId: String,
    /** ID треда/чата в системе источника (Gmail threadId, Telegram chatId, SMS thread_id). */
    val chatId: String,
    val senderDisplayName: String,
    val senderIdentifier: String, // email или телефон, или telegram user id
    /** Для Gmail — тема письма. Для Telegram/SMS обычно null. */
    val subject: String?,
    /** Основной текст: тело письма (plain text) или текст сообщения. */
    val text: String,
    val timestampUtcMillis: Long,
    val isRead: Boolean,
)

/**
 * Общий контракт источника сообщений. Реализации: GmailSourceAdapter (Этап 2),
 * TelegramSourceAdapter (Этап 4), SmsSourceAdapter (Этап 8).
 */
interface MessageSource {
    val sourceType: MessageSourceType

    suspend fun isConnected(): Boolean

    /**
     * Забирает последние сообщения (для ручной/фоновой синхронизации).
     * Пагинация и инкрементальная синхронизация (по historyId/дате) — на будущих
     * этапах, когда появится WorkManager-джоба периодического опроса.
     */
    suspend fun fetchRecentMessages(maxResults: Int): Result<List<SourceMessage>>
}

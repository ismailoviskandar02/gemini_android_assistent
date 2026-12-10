package com.example.aiassistant.data.telegram

import com.example.aiassistant.domain.MessageSource
import com.example.aiassistant.domain.MessageSourceType
import com.example.aiassistant.domain.SourceMessage

/**
 * STUB-реализация [MessageSource] для Telegram (см. пояснение в
 * `TelegramAuthManager` этого же source set) — используется в варианте
 * сборки `stub`, где TDLib не подключён. Всегда сообщает "не подключено" и
 * не возвращает сообщений; не мешает Gmail/SMS работать как обычно, т.к.
 * все источники независимы (`AppContainer`).
 */
class TelegramSourceAdapter(
    private val authManager: TelegramAuthManager,
) : MessageSource {

    override val sourceType: MessageSourceType = MessageSourceType.TELEGRAM

    override suspend fun isConnected(): Boolean = authManager.isReady()

    override suspend fun fetchRecentMessages(maxResults: Int): Result<List<SourceMessage>> =
        Result.failure(
            IllegalStateException(
                "Telegram недоступен в этой сборке (stub-флейвор, TDLib не подключён). " +
                    "См. README.md → «Настройка Telegram».",
            ),
        )
}

package com.example.aiassistant.data.telegram

import com.example.aiassistant.domain.MessageSource
import com.example.aiassistant.domain.MessageSourceType
import com.example.aiassistant.domain.SourceMessage
import org.drinkless.tdlib.TdApi

/**
 * Реализация [MessageSource] для Telegram через TDLib. См. [TelegramAuthManager]
 * для авторизации и ARCHITECTURE.md, раздел 10, для обоснования выбора TDLib.
 *
 * **MVP-упрощение** (в духе компромисса Gmail N+1 на Этапе 2 — см.
 * ARCHITECTURE.md, раздел 7): забирается только ПОСЛЕДНЕЕ сообщение каждого из
 * последних `maxResults` чатов (`Chat.lastMessage` приходит вместе со списком
 * чатов, без отдельного вызова `GetChatHistory` на каждый). Для ленты "что
 * нового" и дневного дайджеста этого достаточно; полная инкрементальная
 * синхронизация истории каждого чата (через `GetChatHistory` с пагинацией) —
 * кандидат для будущего этапа, если понадобится суммаризация отдельного
 * длинного треда целиком (`SummarizationPromptBuilder`/`feature = SUMMARIZATION`
 * из Этапа 3 уже готовы принять такой ввод, просто пока нет источника,
 * который отдаёт больше одного сообщения на чат).
 */
class TelegramSourceAdapter(
    private val authManager: TelegramAuthManager,
) : MessageSource {

    override val sourceType: MessageSourceType = MessageSourceType.TELEGRAM

    /** "userId -> отображаемое имя" на время одной синхронизации — не переживает процесс. */
    private val userNameCache = mutableMapOf<Long, String>()

    override suspend fun isConnected(): Boolean = authManager.isReady()

    override suspend fun fetchRecentMessages(maxResults: Int): Result<List<SourceMessage>> {
        if (!authManager.isReady()) {
            return Result.failure(
                IllegalStateException("Telegram не авторизован — подключите аккаунт в разделе «Источники»."),
            )
        }

        return try {
            val chatIds = loadMainChatList(maxResults)
            val messages = chatIds.mapNotNull { chatId ->
                try {
                    fetchLastMessageForChat(chatId)
                } catch (e: Exception) {
                    // Как и в GmailSourceAdapter: ошибка на одном чате (например,
                    // недостаточно прав на канал) не должна ронять всю синхронизацию.
                    null
                }
            }
            Result.success(messages)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun loadMainChatList(limit: Int): List<Long> {
        // ChatListMain — обычный список чатов (без Архива); лимит ограничивает
        // и число возвращаемых chatId, и, соответственно, число последующих
        // GetChat-вызовов ниже.
        return when (val response = authManager.sendRaw(TdApi.GetChats(TdApi.ChatListMain(), limit))) {
            is TdApi.Chats -> response.chatIds.toList()
            is TdApi.Error -> throw IllegalStateException("GetChats: ${response.message}")
            else -> emptyList()
        }
    }

    private suspend fun fetchLastMessageForChat(chatId: Long): SourceMessage? {
        val chat = authManager.sendRaw(TdApi.GetChat(chatId)) as? TdApi.Chat ?: return null
        val message = chat.lastMessage ?: return null

        val (displayName, identifier) = resolveSender(message.senderId, chat.title)
        val text = extractText(message.content)
        val isRead = message.isOutgoing || message.id <= chat.lastReadInboxMessageId

        return SourceMessage(
            source = MessageSourceType.TELEGRAM,
            // Message.id уникален в рамках чата, но не глобально — комбинируем с chatId.
            externalId = "${chatId}_${message.id}",
            chatId = chatId.toString(),
            senderDisplayName = displayName,
            senderIdentifier = identifier,
            subject = null,
            text = text,
            timestampUtcMillis = message.date.toLong() * 1000L, // TDLib отдаёт date в секундах Unix
            isRead = isRead,
        )
    }

    private suspend fun resolveSender(senderId: TdApi.MessageSender, chatTitle: String): Pair<String, String> =
        when (senderId) {
            is TdApi.MessageSenderUser -> {
                val name = userNameCache.getOrPut(senderId.userId) { fetchUserDisplayName(senderId.userId) }
                name to senderId.userId.toString()
            }
            is TdApi.MessageSenderChat -> chatTitle to senderId.chatId.toString()
            else -> chatTitle to chatTitle
        }

    private suspend fun fetchUserDisplayName(userId: Long): String {
        val user = authManager.sendRaw(TdApi.GetUser(userId)) as? TdApi.User ?: return "user$userId"
        return listOfNotNull(
            user.firstName.takeIf { it.isNotBlank() },
            user.lastName.takeIf { it.isNotBlank() },
        ).joinToString(" ").ifBlank { "user$userId" }
    }

    /**
     * Текст сообщения. Не-текстовый контент (фото/видео/файлы/стикеры/голосовые)
     * НЕ скачивается и не анализируется — только текстовое описание типа, в духе
     * приватности проекта (к Gemini уходит только необходимый текст, см.
     * ARCHITECTURE.md, раздел 6).
     */
    private fun extractText(content: TdApi.MessageContent): String = when (content) {
        is TdApi.MessageText -> content.text.text
        is TdApi.MessagePhoto -> content.caption.text.ifBlank { "[фото]" }
        is TdApi.MessageVideo -> content.caption.text.ifBlank { "[видео]" }
        is TdApi.MessageVoiceNote -> "[голосовое сообщение]"
        is TdApi.MessageVideoNote -> "[видеосообщение]"
        is TdApi.MessageDocument -> content.caption.text.ifBlank { "[файл: ${content.document.fileName}]" }
        is TdApi.MessageSticker -> "[стикер]"
        is TdApi.MessageAnimation -> content.caption.text.ifBlank { "[gif]" }
        is TdApi.MessageCall -> "[звонок]"
        is TdApi.MessagePoll -> content.poll.question.text.ifBlank { "[опрос]" }
        else -> "[неподдерживаемый тип сообщения]"
    }
}

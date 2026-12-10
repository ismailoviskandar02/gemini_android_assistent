package com.example.aiassistant.data.gmail

import android.util.Base64
import com.example.aiassistant.data.remote.gmail.GmailApiService
import com.example.aiassistant.data.remote.gmail.dto.GmailMessageDto
import com.example.aiassistant.data.remote.gmail.dto.GmailPayloadDto
import com.example.aiassistant.domain.MessageSource
import com.example.aiassistant.domain.MessageSourceType
import com.example.aiassistant.domain.SourceMessage

/**
 * Реализация MessageSource для Gmail. На MVP (Этап 2) синхронизация — ручная
 * (по кнопке), последовательные вызовы messages.list → messages.get(id) для
 * каждого письма. Это проще, чем batch-запросы Gmail API, но делает N+1 HTTP-вызовов
 * на синхронизацию — приемлемо для maxResults=20 (см. AppConfig.GMAIL_SYNC_MAX_RESULTS),
 * но при увеличении лимита стоит перейти на batch endpoint или historyId-based
 * инкрементальную синхронизацию (кандидат для Этапа 3, когда появится WorkManager).
 */
class GmailSourceAdapter(
    private val authManager: GmailAuthManager,
    private val apiService: GmailApiService,
) : MessageSource {

    override val sourceType: MessageSourceType = MessageSourceType.GMAIL

    override suspend fun isConnected(): Boolean = authManager.isConnected()

    override suspend fun fetchRecentMessages(maxResults: Int): Result<List<SourceMessage>> {
        val token = authManager.getFreshAccessToken()
            ?: return Result.failure(IllegalStateException("Gmail не подключён или доступ отозван — переподключите аккаунт в Настройках."))

        val bearer = "Bearer $token"

        return try {
            val listResponse = apiService.listMessages(bearerToken = bearer, maxResults = maxResults)
            val messages = listResponse.messages.mapNotNull { ref ->
                try {
                    val full = apiService.getMessage(bearerToken = bearer, messageId = ref.id)
                    mapToSourceMessage(full)
                } catch (e: Exception) {
                    // Пропускаем письмо, которое не удалось получить/распарсить, а не
                    // валим всю синхронизацию из-за одного проблемного письма.
                    null
                }
            }
            Result.success(messages)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapToSourceMessage(dto: GmailMessageDto): SourceMessage {
        val headers = dto.payload?.headers.orEmpty()
        val from = headers.firstOrNull { it.name.equals("From", ignoreCase = true) }?.value ?: "unknown@unknown"
        val subject = headers.firstOrNull { it.name.equals("Subject", ignoreCase = true) }?.value
        val (displayName, emailAddress) = parseFromHeader(from)

        val bodyText = dto.payload?.let { extractPlainText(it) } ?: dto.snippet.orEmpty()
        val timestamp = dto.internalDate?.toLongOrNull() ?: System.currentTimeMillis()
        val isUnread = dto.labelIds.contains("UNREAD")

        return SourceMessage(
            source = MessageSourceType.GMAIL,
            externalId = dto.id,
            chatId = dto.threadId,
            senderDisplayName = displayName,
            senderIdentifier = emailAddress,
            subject = subject,
            text = bodyText.ifBlank { dto.snippet.orEmpty() },
            timestampUtcMillis = timestamp,
            isRead = !isUnread,
        )
    }

    /** "Ivan Petrov <ivan@example.com>" -> ("Ivan Petrov", "ivan@example.com"). */
    private fun parseFromHeader(rawFrom: String): Pair<String, String> {
        val match = Regex("^(.*?)<(.+?)>$").find(rawFrom.trim())
        return if (match != null) {
            val name = match.groupValues[1].trim().trim('"').ifBlank { match.groupValues[2] }
            name to match.groupValues[2].trim()
        } else {
            rawFrom to rawFrom
        }
    }

    /** Рекурсивно ищет text/plain часть письма (при отсутствии — text/html как fallback). */
    private fun extractPlainText(payload: GmailPayloadDto): String {
        if (payload.mimeType == "text/plain" && payload.body?.data != null) {
            return decodeBase64Url(payload.body.data)
        }
        payload.parts?.forEach { part ->
            val found = extractPlainText(part)
            if (found.isNotBlank()) return found
        }
        if (payload.mimeType == "text/html" && payload.body?.data != null) {
            return stripHtmlTags(decodeBase64Url(payload.body.data))
        }
        return ""
    }

    private fun decodeBase64Url(data: String): String = try {
        String(Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
    } catch (e: Exception) {
        ""
    }

    private fun stripHtmlTags(html: String): String =
        html.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()
}

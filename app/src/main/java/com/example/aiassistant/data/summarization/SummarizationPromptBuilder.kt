package com.example.aiassistant.data.summarization

import com.example.aiassistant.data.local.entity.MessageEntity

/**
 * Строит текст промпта для Gemini из отфильтрованного списка сообщений
 * (см. ARCHITECTURE.md, раздел 6 про приватность — сюда попадает только уже
 * отобранное DigestRepository окно, а не вся база целиком).
 *
 * Границы намеренно жёсткие: без них длинный день переписки может улететь в
 * десятки тысяч токенов на один дайджест. Если сообщений/символов больше лимита,
 * берутся САМЫЕ СВЕЖИЕ [MAX_MESSAGES], а Gemini явно предупреждается, что часть
 * сообщений опущена — чтобы модель не делала вид, будто видела всё.
 */
object SummarizationPromptBuilder {

    private const val MAX_MESSAGES = 40
    private const val MAX_CHARS_PER_MESSAGE = 500

    fun buildDigestPrompt(messagesChronological: List<MessageEntity>): String {
        val totalCount = messagesChronological.size
        val included = messagesChronological.takeLast(MAX_MESSAGES)
        val omittedCount = totalCount - included.size

        val body = included.joinToString(separator = "\n\n") { message ->
            val sender = message.senderDisplayName.ifBlank { message.senderIdentifier }
            val subjectLine = message.subject?.takeIf { it.isNotBlank() }?.let { "Тема: $it\n" } ?: ""
            val text = message.text.take(MAX_CHARS_PER_MESSAGE).let {
                if (message.text.length > MAX_CHARS_PER_MESSAGE) "$it…" else it
            }
            "[${message.source}] От: $sender\n${subjectLine}$text"
        }

        val omittedNote = if (omittedCount > 0) {
            "\n\nПримечание: показаны только $MAX_MESSAGES самых свежих сообщений из $totalCount — " +
                "$omittedCount более старых сообщений в это окно намеренно не включены."
        } else {
            ""
        }

        return """
            Ты — личный ассистент пользователя. Ниже приведены новые сообщения из его
            почты и мессенджеров за последний период (каждое отделено пустой строкой).
            Составь краткий дайджест на русском языке:
            - сгруппируй по смыслу/отправителю, а не пересказывай каждое сообщение по отдельности;
            - отдельно выдели то, что похоже на срочное или требует действия/ответа;
            - если ничего важного нет, так и напиши одной строкой;
            - не придумывай ничего сверх того, что есть в тексте сообщений;
            - формат: маркированный список, без лишних вступлений.

            Сообщения:
            $body$omittedNote
        """.trimIndent()
    }
}

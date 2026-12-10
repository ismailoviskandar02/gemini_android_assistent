package com.example.aiassistant.data.reminders

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.entity.MessageEntity

/**
 * Строит промпт для извлечения невыполненных обещаний/договорённостей (Этап 7).
 *
 * В отличие от SummarizationPromptBuilder (свободный текст на выходе), здесь
 * ответ должен быть строго JSON-массивом — вызывающий код (ReminderExtractionRepository)
 * включает jsonMode=true в GeminiRepository.generateText, а этот промпт явно
 * описывает ожидаемую схему объекта, чтобы模ели было проще держаться формата.
 * Даже с responseMimeType=application/json схему всё равно нужно описать словами —
 * без явного описания полей в тексте промпта модели проще держаться свободной
 * формы, поэтому дисциплина промпта здесь — единственная гарантия структуры.
 *
 * Каждое сообщение помечено (source, chatId) явно в тексте, чтобы модель могла
 * вернуть их же значения в ответе как есть — они прокидываются в БД без изменений,
 * не парсятся из свободного текста.
 */
object ReminderExtractionPromptBuilder {

    fun buildExtractionPrompt(messagesChronological: List<MessageEntity>): String {
        val totalCount = messagesChronological.size
        val included = messagesChronological.takeLast(AppConfig.REMINDER_MAX_MESSAGES)
        val omittedCount = totalCount - included.size

        val body = included.joinToString(separator = "\n\n") { message ->
            val sender = message.senderDisplayName.ifBlank { message.senderIdentifier }
            val displayName = message.senderDisplayName.ifBlank {
                message.subject?.takeIf { it.isNotBlank() } ?: message.chatId
            }
            val text = message.text.take(AppConfig.REMINDER_MAX_CHARS_PER_MESSAGE).let {
                if (message.text.length > AppConfig.REMINDER_MAX_CHARS_PER_MESSAGE) "$it…" else it
            }
            "source=${message.source} chatId=${message.chatId} chatDisplayName=\"$displayName\" от=$sender\n$text"
        }

        val omittedNote = if (omittedCount > 0) {
            "\n\nПримечание: показаны только ${AppConfig.REMINDER_MAX_MESSAGES} самых свежих сообщений из " +
                "$totalCount — $omittedCount более старых намеренно не включены."
        } else {
            ""
        }

        return """
            Ниже — новые сообщения из почты и мессенджеров пользователя (каждое отделено
            пустой строкой, с полями source/chatId/chatDisplayName/отправитель).

            Найди в них КОНКРЕТНЫЕ обещания или договорённости о будущем действии —
            то, что кто-то (пользователь ИЛИ его собеседник) явно пообещал сделать,
            прислать, перезвонить, оплатить, встретиться и т.п. Примеры того, что
            считается обещанием: "пришлю отчёт завтра", "перезвоню в четверг",
            "давай встретимся во вторник в 15:00", "оплачу до конца недели".
            НЕ считается обещанием: обычная светская беседа, вопросы без обязательства,
            прошедшие события, общие рассуждения о планах без конкретики.

            Верни ТОЛЬКО валидный JSON-массив (без markdown-обёртки, без пояснений
            до/после) объектов со строго такими полями:
            [
              {
                "source": "<скопируй source этого сообщения как есть>",
                "chatId": "<скопируй chatId этого сообщения как есть>",
                "chatDisplayName": "<скопируй chatDisplayName как есть>",
                "promiseText": "<краткое описание обещания на русском, 1 предложение>",
                "whoPromised": "user" | "other",
                "dueDateIso": "YYYY-MM-DD" | null
              }
            ]

            Если срок явно не назван — dueDateIso должен быть null, НЕ придумывай дату.
            Если обещаний нет вообще — верни пустой массив [].

            Сообщения:
            $body$omittedNote
        """.trimIndent()
    }
}

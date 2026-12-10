package com.example.aiassistant.data.reminders

import kotlinx.serialization.Serializable

/**
 * Форма одного элемента JSON-массива, который Gemini возвращает в режиме
 * jsonMode=true (см. ReminderExtractionPromptBuilder и GeminiRepository.generateText).
 *
 * Все поля, кроме promiseText/source/chatId, — nullable/с дефолтом: модель может
 * прислать неполный объект, и это не должно ронять парсинг всего списка (см.
 * ReminderExtractionRepository — один "плохой" элемент отбрасывается, а не весь ответ).
 */
@Serializable
data class ExtractedReminderDto(
    val source: String,
    val chatId: String,
    val chatDisplayName: String = "",
    val promiseText: String,
    /** "user" (пользователь обещал) / "other" (собеседник обещал) — см. ReminderParty. */
    val whoPromised: String? = null,
    /** ISO-8601 дата (YYYY-MM-DD) если срок явно назван в переписке, иначе null. */
    val dueDateIso: String? = null,
)

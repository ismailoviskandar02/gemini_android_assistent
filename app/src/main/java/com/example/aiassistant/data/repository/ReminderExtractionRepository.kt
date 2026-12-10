package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.ReminderPreferences
import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.dao.ReminderDao
import com.example.aiassistant.data.local.entity.ReminderEntity
import com.example.aiassistant.data.local.entity.ReminderParty
import com.example.aiassistant.data.local.entity.ReminderStatus
import com.example.aiassistant.data.reminders.ExtractedReminderDto
import com.example.aiassistant.data.reminders.ReminderExtractionPromptBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.SerializationException
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

sealed class ReminderExtractionResult {
    data class Success(val extractedCount: Int, val messageCount: Int) : ReminderExtractionResult()
    /** Не было новых сообщений с прошлого прогона — Gemini не вызывался. */
    object Empty : ReminderExtractionResult()
    data class Error(val message: String) : ReminderExtractionResult()
}

/**
 * Этап 7: находит в новых сообщениях конкретные обещания/договорённости
 * ("пришлю завтра", "перезвоню в четверг") и хранит их как отслеживаемые
 * напоминания до тех пор, пока пользователь не отметит выполненным/неактуальным.
 *
 * Окно сообщений — по аналогии с DigestRepository ("с прошлого прогона до сейчас"),
 * но это НЕЗАВИСИМОЕ окно (своя дата в ReminderPreferences) — дайджест и извлечение
 * обещаний решают разные задачи и разумно могут запускаться с разной частотой.
 *
 * В отличие от суммаризации, ответ Gemini здесь — не текст для показа пользователю,
 * а JSON, который парсится программно (jsonMode=true в GeminiRepository.generateText).
 * Один "плохой" объект в массиве (например, пустой promiseText) отбрасывается —
 * не валит извлечение остальных.
 */
class ReminderExtractionRepository(
    private val messageDao: MessageDao,
    private val reminderDao: ReminderDao,
    private val reminderPreferences: ReminderPreferences,
    private val geminiRepository: GeminiRepository,
) {

    private val json = Json { ignoreUnknownKeys = true }

    fun observeReminders(): Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun extractReminders(): ReminderExtractionResult {
        val now = System.currentTimeMillis()
        val windowStart = reminderPreferences.lastRunAtMillis
            ?: (now - TimeUnit.DAYS.toMillis(AppConfig.REMINDER_INITIAL_WINDOW_DAYS.toLong()))

        val messages = messageDao.getMessagesSince(windowStart)
        if (messages.isEmpty()) {
            // Окно двигаем и на пустом результате — иначе при полном отсутствии
            // новых сообщений следующий прогон снова возьмёт то же (уже проверенное) окно.
            reminderPreferences.lastRunAtMillis = now
            return ReminderExtractionResult.Empty
        }

        val prompt = ReminderExtractionPromptBuilder.buildExtractionPrompt(messages)
        return when (
            val result = geminiRepository.generateText(
                prompt = prompt,
                feature = AppConfig.Feature.REMINDER_EXTRACTION,
                jsonMode = true,
            )
        ) {
            is GeminiCallResult.Success -> {
                val dtos = parseResponse(result.text)
                    ?: return ReminderExtractionResult.Error(
                        "Не удалось разобрать ответ Gemini как JSON-массив обещаний. " +
                            "Окно сообщений не сдвинуто — можно попробовать ещё раз."
                    )

                val entities = dtos.mapNotNull { toEntity(it, now) }
                if (entities.isNotEmpty()) {
                    reminderDao.insertAll(entities)
                }
                reminderPreferences.lastRunAtMillis = now
                ReminderExtractionResult.Success(extractedCount = entities.size, messageCount = messages.size)
            }
            is GeminiCallResult.Error -> {
                // Сеть/ключ подвели — НЕ двигаем окно, чтобы те же сообщения не потерялись безвозвратно.
                ReminderExtractionResult.Error(result.message)
            }
        }
    }

    suspend fun markDone(id: Long) {
        reminderDao.updateStatus(id, ReminderStatus.DONE, System.currentTimeMillis())
    }

    suspend fun markDismissed(id: Long) {
        reminderDao.updateStatus(id, ReminderStatus.DISMISSED, System.currentTimeMillis())
    }

    /** null означает "ответ вообще не похож на JSON-массив" — отдельно от "массив пуст" ([]). */
    private fun parseResponse(rawText: String): List<ExtractedReminderDto>? {
        // Защита от случая, когда модель всё же обернула JSON в markdown-забор,
        // несмотря на responseMimeType=application/json (наблюдалось у других
        // моделей семейства Gemini в edge-кейсах — дешёвая защита, не полагаемся
        // только на generationConfig).
        val cleaned = rawText.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```")
            .trim()

        return try {
            json.decodeFromString<List<ExtractedReminderDto>>(cleaned)
        } catch (e: SerializationException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun toEntity(dto: ExtractedReminderDto, now: Long): ReminderEntity? {
        val promiseText = dto.promiseText.trim()
        if (promiseText.isBlank() || dto.source.isBlank() || dto.chatId.isBlank()) return null

        val whoPromised = when (dto.whoPromised?.trim()?.lowercase()) {
            ReminderParty.USER -> ReminderParty.USER
            ReminderParty.OTHER -> ReminderParty.OTHER
            else -> ReminderParty.UNKNOWN
        }

        val dueAtMillis = dto.dueDateIso?.trim()?.takeIf { it.isNotBlank() }?.let { iso ->
            try {
                LocalDate.parse(iso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            } catch (e: DateTimeParseException) {
                null // модель прислала не-ISO дату — лучше null, чем угадывать формат
            }
        }

        return ReminderEntity(
            source = dto.source.trim(),
            chatId = dto.chatId.trim(),
            chatDisplayName = dto.chatDisplayName.trim().ifBlank { dto.chatId.trim() },
            promiseText = promiseText,
            promiseTextHash = promiseText.hashCode(),
            whoPromised = whoPromised,
            dueAtMillis = dueAtMillis,
            status = ReminderStatus.PENDING,
            extractedAtMillis = now,
            updatedAtMillis = now,
        )
    }
}

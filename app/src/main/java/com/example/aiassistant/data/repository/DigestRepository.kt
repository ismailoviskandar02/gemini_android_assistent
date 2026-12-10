package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.dao.DigestDao
import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.entity.DigestEntity
import com.example.aiassistant.data.summarization.SummarizationPromptBuilder
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

sealed class DigestGenerationResult {
    data class Success(val digest: DigestEntity) : DigestGenerationResult()

    /** Не было новых сообщений с прошлого дайджеста — Gemini не вызывался (экономия токенов). */
    object Empty : DigestGenerationResult()
    data class Error(val message: String) : DigestGenerationResult()
}

/**
 * Пайплайн суммаризации (Этап 3): собирает сообщения за окно "с прошлого дайджеста
 * до сейчас", строит промпт через [SummarizationPromptBuilder], вызывает Gemini
 * через [GeminiRepository] (который сам пишет расход токенов — см. TokenUsageRepository)
 * и сохраняет результат в историю.
 *
 * Используется и вручную (кнопка "Сформировать сейчас"), и из фонового [DigestWorker]
 * по расписанию — оба пути идут через один и тот же [generateDigest], поэтому
 * поведение (окно, обрезка, что считается "пустым") гарантированно одинаковое.
 */
class DigestRepository(
    private val messageDao: MessageDao,
    private val digestDao: DigestDao,
    private val geminiRepository: GeminiRepository,
) {

    fun observeHistory(): Flow<List<DigestEntity>> = digestDao.observeAll()

    suspend fun generateDigest(): DigestGenerationResult {
        val now = System.currentTimeMillis()
        val latest = digestDao.getLatest()
        // Если дайджестов ещё не было — берём последние 24 часа, а не всю историю
        // с начала времён (иначе первый дайджест после долгого использования
        // приложения без Telegram/SMS будет пытаться суммировать месяцы переписки).
        val windowStart = latest?.generatedAtMillis ?: (now - TimeUnit.HOURS.toMillis(24))

        val messages = messageDao.getMessagesSince(windowStart)
        if (messages.isEmpty()) {
            // Намеренно НЕ пишем пустую запись в историю — см. DigestEntity.kt.
            // Окно для следующей попытки при этом естественно расширится, т.к.
            // windowStart в следующий раз снова возьмётся от latest (старого).
            return DigestGenerationResult.Empty
        }

        val prompt = SummarizationPromptBuilder.buildDigestPrompt(messages)
        return when (val result = geminiRepository.generateText(prompt = prompt, feature = AppConfig.Feature.DAILY_DIGEST)) {
            is GeminiCallResult.Success -> {
                val breakdown = messages
                    .groupingBy { it.source }
                    .eachCount()
                    .entries
                    .joinToString(separator = ",") { "${it.key}:${it.value}" }

                val entity = DigestEntity(
                    generatedAtMillis = now,
                    windowStartMillis = windowStart,
                    windowEndMillis = now,
                    messageCount = messages.size,
                    sourceBreakdown = breakdown,
                    summaryText = result.text.trim(),
                    modelName = AppConfig.GEMINI_MODEL_DEFAULT,
                )
                digestDao.insert(entity)
                DigestGenerationResult.Success(entity)
            }
            is GeminiCallResult.Error -> DigestGenerationResult.Error(result.message)
        }
    }
}

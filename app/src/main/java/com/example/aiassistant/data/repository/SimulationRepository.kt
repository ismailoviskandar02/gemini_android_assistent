package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.dao.SimulationDao
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import com.example.aiassistant.data.local.entity.SimulationRole
import com.example.aiassistant.data.simulation.SimulationPromptBuilder
import kotlinx.coroutines.flow.Flow

/** Один "чат" как кандидат для симуляции — переиспользует ту же группировку, что и кластеризация/поиск. */
data class SimulationChatCandidate(
    val source: String,
    val chatId: String,
    val displayName: String,
)

sealed class SimulationSendResult {
    data class Success(val replyText: String) : SimulationSendResult()
    data class Error(val message: String) : SimulationSendResult()
}

/**
 * Этап 9: симуляция собеседника (prompt.md, раздел 1, п.4).
 *
 * Явно НЕ является отдельным "чат-ботом широкого назначения": каждый вызов
 * жёстко привязан к конкретному реальному (source, chatId) и строит промпт
 * через [SimulationPromptBuilder], который зашивает рамки безопасности в сам
 * текст запроса к Gemini (см. комментарий там же).
 *
 * У этого репозитория физически нет метода "отправить третьему лицу" — он
 * только читает [MessageDao] (для образца стиля) и пишет/читает отдельную
 * таблицу [SimulationDao] ("simulation_messages"), которая никогда не
 * пересекается с реальной перепиской в других фичах (дайджест, поиск,
 * кластеризация, напоминания).
 */
class SimulationRepository(
    private val messageDao: MessageDao,
    private val simulationDao: SimulationDao,
    private val geminiRepository: GeminiRepository,
) {

    /** Список чатов-кандидатов для симуляции — по одному представительному сообщению на чат. */
    suspend fun getCandidateChats(): List<SimulationChatCandidate> {
        return messageDao.getLatestMessagePerChat().map { message ->
            SimulationChatCandidate(
                source = message.source,
                chatId = message.chatId,
                displayName = message.senderDisplayName.ifBlank { message.senderIdentifier },
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    fun observeConversation(source: String, chatId: String): Flow<List<SimulationMessageEntity>> =
        simulationDao.observeConversation(source, chatId)

    /**
     * Отправляет реплику пользователя в симуляцию и запрашивает у Gemini ответ
     * "в роли" контакта. Обе реплики (пользователя и симулированная) сохраняются
     * в simulation_messages — НЕ в messages, чтобы не быть спутанными с реальной
     * перепиской ни в одной другой фиче приложения.
     */
    suspend fun sendUserTurn(
        source: String,
        chatId: String,
        chatDisplayName: String,
        userText: String,
    ): SimulationSendResult {
        val trimmed = userText.trim()
        if (trimmed.isBlank()) {
            return SimulationSendResult.Error("Введите текст реплики.")
        }

        val styleSample = messageDao.getRecentByChat(source, chatId, AppConfig.SIMULATION_MAX_STYLE_MESSAGES)
        val conversationSoFar = simulationDao
            .getRecentTurns(source, chatId, AppConfig.SIMULATION_MAX_CONVERSATION_TURNS)
            .asReversed() // getRecentTurns отдаёт DESC — промпт-билдеру нужен хронологический порядок

        val prompt = SimulationPromptBuilder.buildReplyPrompt(
            chatDisplayName = chatDisplayName,
            styleSampleMessages = styleSample,
            conversationSoFarChronological = conversationSoFar,
            newUserTurn = trimmed,
        )

        return when (
            val result = geminiRepository.generateText(
                prompt = prompt,
                feature = AppConfig.Feature.SIMULATION,
            )
        ) {
            is GeminiCallResult.Success -> {
                val now = System.currentTimeMillis()
                simulationDao.insert(
                    SimulationMessageEntity(
                        source = source,
                        chatId = chatId,
                        chatDisplayName = chatDisplayName,
                        role = SimulationRole.USER,
                        text = trimmed,
                        createdAtMillis = now,
                    )
                )
                simulationDao.insert(
                    SimulationMessageEntity(
                        source = source,
                        chatId = chatId,
                        chatDisplayName = chatDisplayName,
                        role = SimulationRole.SIMULATED_CONTACT,
                        text = result.text.trim(),
                        createdAtMillis = now + 1, // строго после реплики пользователя при сортировке ASC
                    )
                )
                SimulationSendResult.Success(result.text.trim())
            }
            is GeminiCallResult.Error -> SimulationSendResult.Error(result.message)
        }
    }

    suspend fun clearConversation(source: String, chatId: String) {
        simulationDao.clearConversation(source, chatId)
    }
}

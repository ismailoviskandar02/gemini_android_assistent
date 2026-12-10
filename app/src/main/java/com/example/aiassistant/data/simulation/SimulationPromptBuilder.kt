package com.example.aiassistant.data.simulation

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.entity.MessageEntity
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import com.example.aiassistant.data.local.entity.SimulationRole

/**
 * Этап 9: строит промпт для симуляции конкретного контакта.
 *
 * Важные архитектурные решения (см. ARCHITECTURE.md, раздел 15):
 * - Стиль контакта берётся из ПОСЛЕДНИХ реальных сообщений этого же чата
 *   (MessageDao.getRecentByChat) — просто как образец манеры речи, не как
 *   источник фактов, которые нужно домысливать за человека.
 * - Инструкция безопасности зашита в КАЖДЫЙ вызов, а не полагается на то,
 *   что пользователь помнит о рамках: это приватная ролевая имитация только
 *   для пользователя, ответ не должен ничего "утверждать" о реальном человеке
 *   как о факте, и модель не должна предлагать реально отправить что-либо
 *   третьим лицам — у приложения физически нет такой возможности (все
 *   адаптеры источников в этом проекте read-only, отправка нигде не
 *   реализована), но инструкция всё равно проговаривается явно.
 */
object SimulationPromptBuilder {

    fun buildReplyPrompt(
        chatDisplayName: String,
        styleSampleMessages: List<MessageEntity>,
        conversationSoFarChronological: List<SimulationMessageEntity>,
        newUserTurn: String,
    ): String {
        val styleSample = styleSampleMessages
            .takeLast(AppConfig.SIMULATION_MAX_STYLE_MESSAGES)
            .joinToString(separator = "\n") { message ->
                val text = message.text.take(AppConfig.SIMULATION_MAX_CHARS_PER_STYLE_MESSAGE)
                "- $text"
            }
            .ifBlank { "(реальных сообщений от этого контакта пока нет — отвечай нейтрально)" }

        val dialogueHistory = conversationSoFarChronological
            .takeLast(AppConfig.SIMULATION_MAX_CONVERSATION_TURNS)
            .joinToString(separator = "\n") { turn ->
                val speaker = if (turn.role == SimulationRole.USER) "Пользователь" else chatDisplayName
                "$speaker: ${turn.text}"
            }

        return """
            Это ПРИВАТНАЯ РОЛЕВАЯ ИМИТАЦИЯ для личного использования одним пользователем
            на его собственном устройстве. Ты играешь роль контакта по имени
            "$chatDisplayName" в переписке, которая в реальности сейчас недоступна или
            ограничена. Это НЕ реальный человек и не настоящая переписка с ним.

            Жёсткие правила:
            - Отвечай в характерной для этого контакта манере речи, ориентируясь на
              образец его реальных прошлых сообщений ниже, но НЕ выдумывай новые факты
              о его жизни как достоверные — если не уверен, отвечай обобщённо/нейтрально.
            - Ты отвечаешь ТОЛЬКО пользователю в этом приватном интерфейсе. Ничего из
              твоего ответа никуда не отправляется третьим лицам и не может быть
              отправлено — не предлагай "отправить" сообщение, не веди себя так, будто
              у этого есть получатель кроме пользователя, читающего этот экран.
            - Не притворяйся, что ты не ИИ, если пользователь напрямую спросит об этом.
            - Ответ короткий, в 1-3 предложения, как обычная реплика в переписке.

            Образец манеры речи контакта (реальные прошлые сообщения, для стиля, не для фактов):
            $styleSample

            История текущего симулированного диалога:
            ${dialogueHistory.ifBlank { "(диалог только начинается)" }}

            Новая реплика пользователя: $newUserTurn

            Ответь одной репликой от лица "$chatDisplayName", без пояснений и без кавычек.
        """.trimIndent()
    }
}

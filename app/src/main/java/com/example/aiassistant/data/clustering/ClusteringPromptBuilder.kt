package com.example.aiassistant.data.clustering

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.entity.MessageEntity

/**
 * Текстовые заготовки для Этапа 5 (кластеризация): представительный текст одного
 * чата (то, что реально уходит в embedContent) и промпт для короткого
 * человекочитаемого названия кластера (то, что уходит в generateContent).
 */
object ClusteringPromptBuilder {

    /**
     * Представительный текст чата = имя собеседника/чата + несколько последних
     * сообщений. Специально короткий (см. AppConfig.CLUSTERING_MAX_*) — эмбеддинг
     * считается заново при каждом заметном изменении чата, так что дорогой длинный
     * текст на каждый чат был бы неоправдан (см. ClusteringRepository про хэш-кэш).
     */
    fun buildChatRepresentativeText(displayName: String, recentMessagesNewestFirst: List<MessageEntity>): String {
        val snippets = recentMessagesNewestFirst
            .take(AppConfig.CLUSTERING_MAX_MESSAGES_PER_CHAT)
            .joinToString(separator = "\n") { message ->
                message.text.take(AppConfig.CLUSTERING_MAX_CHARS_PER_MESSAGE)
            }
        return "Чат: $displayName\n$snippets".trim()
    }

    /**
     * Промпт для названия одного кластера по представительным сниппетам входящих
     * в него чатов. Просим короткую фразу (2-4 слова), а не жёсткую категорию из
     * заранее заданного списка — see требование "не жёсткие категории" в задаче.
     */
    fun buildClusterLabelPrompt(chatSnippets: List<String>): String {
        val body = chatSnippets.joinToString(separator = "\n---\n")
        return """
            Ниже — короткие фрагменты переписки из нескольких чатов/писем, которые
            алгоритм посчитал похожими по смыслу. Придумай ОДНО короткое название
            этой группы на русском языке (2-4 слова, как ярлык папки, например
            "Работа", "Семья", "Доставки и уведомления", "Друзья"). Ответь ТОЛЬКО
            названием, без кавычек и пояснений.

            Фрагменты:
            $body
        """.trimIndent()
    }
}

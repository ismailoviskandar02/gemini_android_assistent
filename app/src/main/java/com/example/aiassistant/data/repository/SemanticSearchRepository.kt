package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.clustering.EmbeddingMath
import com.example.aiassistant.data.local.dao.MessageEmbeddingDao
import com.example.aiassistant.data.local.entity.MessageEmbeddingEntity
import com.example.aiassistant.data.local.entity.MessageEntity

sealed class IndexingResult {
    data class Success(val indexedCount: Int, val skipped: Int, val remainingPending: Int) : IndexingResult()
    object Empty : IndexingResult()
    data class Error(val message: String) : IndexingResult()
}

data class SearchHit(val message: MessageEntity, val similarity: Float)

sealed class SearchResult {
    data class Success(val hits: List<SearchHit>) : SearchResult()
    data class Error(val message: String) : SearchResult()
}

/**
 * Этап 6: семантический поиск "по смыслу, не по ключевым словам" (см.
 * функциональные требования, п.1.7). Переиспользует ту же инфраструктуру
 * эмбеддингов, что и кластеризация чатов (Этап 5) — [GeminiRepository.generateEmbedding]
 * и [EmbeddingMath] — но на уровне отдельных сообщений, а не одного вектора на чат,
 * и с другим `taskType` (см. ниже).
 *
 * Два разных `taskType` для одной и той же embedding-модели — это не деталь
 * реализации, а то, что реально влияет на качество: Gemini обучает разные
 * "режимы" эмбеддинга под то, что именно индексируется (документ) и что
 * ищется (запрос), см. официальную документацию по task types
 * (`RETRIEVAL_DOCUMENT` при индексации, `RETRIEVAL_QUERY` при поиске).
 *
 * Индексация — по кнопке, порционно ([AppConfig.SEARCH_INDEX_BATCH_SIZE] за раз),
 * а не автоматически в фоне: то же рассуждение, что и в разделе 11
 * ARCHITECTURE.md про кластеризацию — пользователь должен видеть и
 * контролировать, когда тратятся вызовы Gemini, а не обнаруживать это
 * постфактum по счётчику токенов.
 */
class SemanticSearchRepository(
    private val messageEmbeddingDao: MessageEmbeddingDao,
    private val geminiRepository: GeminiRepository,
) {

    suspend fun getIndexStatus(): Pair<Int, Int> {
        val indexed = messageEmbeddingDao.countIndexed()
        val pending = messageEmbeddingDao.countPendingEmbedding()
        return indexed to pending
    }

    /**
     * Индексирует до [AppConfig.SEARCH_INDEX_BATCH_SIZE] ещё не проиндексированных
     * сообщений. Ошибка эмбеддинга отдельного сообщения не прерывает пакет —
     * сообщение просто останется "pending" и попадёт в следующий вызов.
     */
    suspend fun indexPendingMessages(): IndexingResult {
        val pending = messageEmbeddingDao.getMessagesPendingEmbedding(AppConfig.SEARCH_INDEX_BATCH_SIZE)
        if (pending.isEmpty()) return IndexingResult.Empty

        val newEntities = mutableListOf<MessageEmbeddingEntity>()
        var skipped = 0
        val now = System.currentTimeMillis()

        for (message in pending) {
            val text = buildIndexText(message)
            when (val result = geminiRepository.generateEmbedding(text = text, taskType = "RETRIEVAL_DOCUMENT")) {
                is GeminiEmbedResult.Success -> {
                    newEntities.add(
                        MessageEmbeddingEntity(
                            messageId = message.id,
                            embeddingModel = AppConfig.GEMINI_EMBEDDING_MODEL_DEFAULT,
                            embedding = EmbeddingMath.toByteArray(result.values),
                            indexedAtMillis = now,
                        )
                    )
                }
                is GeminiEmbedResult.Error -> skipped++
            }
        }

        if (newEntities.isNotEmpty()) {
            messageEmbeddingDao.upsertAll(newEntities)
        }

        return if (newEntities.isEmpty()) {
            IndexingResult.Error("Не удалось проиндексировать ни одного сообщения (проверьте соединение и API-ключ).")
        } else {
            IndexingResult.Success(
                indexedCount = newEntities.size,
                skipped = skipped,
                remainingPending = messageEmbeddingDao.countPendingEmbedding(),
            )
        }
    }

    /**
     * Ищет [AppConfig.SEARCH_TOP_K] наиболее похожих по смыслу сообщений среди
     * уже проиндексированных. Brute-force O(n) cosine similarity — см.
     * ARCHITECTURE.md, раздел 4, обоснование для объёма данных одного пользователя.
     */
    suspend fun search(query: String): SearchResult {
        if (query.isBlank()) return SearchResult.Success(emptyList())

        val queryEmbedding = when (
            val result = geminiRepository.generateEmbedding(text = query, taskType = "RETRIEVAL_QUERY")
        ) {
            is GeminiEmbedResult.Success -> result.values
            is GeminiEmbedResult.Error -> return SearchResult.Error(result.message)
        }

        val messages = messageEmbeddingDao.getAllIndexedMessages().associateBy { it.id }
        val embeddings = messageEmbeddingDao.getAllEmbeddings()

        val hits = embeddings.mapNotNull { entity ->
            val message = messages[entity.messageId] ?: return@mapNotNull null
            val similarity = EmbeddingMath.cosineSimilarity(queryEmbedding, EmbeddingMath.toFloatArray(entity.embedding))
            if (similarity >= AppConfig.SEARCH_MIN_SIMILARITY) SearchHit(message, similarity) else null
        }
            .sortedByDescending { it.similarity }
            .take(AppConfig.SEARCH_TOP_K)

        return SearchResult.Success(hits)
    }

    private fun buildIndexText(message: MessageEntity): String {
        val subjectLine = message.subject?.takeIf { it.isNotBlank() }?.let { "Тема: $it\n" } ?: ""
        val body = message.text.take(AppConfig.SEARCH_MAX_CHARS_PER_MESSAGE)
        return "От: ${message.senderDisplayName}\n$subjectLine$body"
    }
}

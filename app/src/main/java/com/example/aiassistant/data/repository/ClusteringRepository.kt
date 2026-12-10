package com.example.aiassistant.data.repository

import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.clustering.ClusteringPromptBuilder
import com.example.aiassistant.data.clustering.EmbeddingMath
import com.example.aiassistant.data.local.dao.ChatClusterDao
import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.entity.ChatClusterEntity
import kotlinx.coroutines.flow.Flow

sealed class ClusteringResult {
    data class Success(val clusterCount: Int, val chatCount: Int, val skipped: Int) : ClusteringResult()
    object Empty : ClusteringResult()
    data class Error(val message: String) : ClusteringResult()
}

/** Внутреннее представление одного чата в процессе одного прогона кластеризации. */
private data class ChatEmbeddingInput(
    val source: String,
    val chatId: String,
    val displayName: String,
    val representativeText: String,
    val representativeTextHash: Int,
    val embedding: FloatArray,
)

/** Одна растущая группа во время greedy-прохода — центроид пересчитывается из members при каждом сравнении. */
private class ClusterBucket(val id: Int) {
    val members = mutableListOf<ChatEmbeddingInput>()

    fun centroid(): FloatArray {
        val dim = members.first().embedding.size
        val sum = FloatArray(dim)
        members.forEach { m -> for (i in 0 until dim) sum[i] += m.embedding[i] }
        for (i in 0 until dim) sum[i] /= members.size
        return sum
    }
}

/**
 * Этап 5: автокластеризация чатов по эмбеддингам ("не жёсткие категории" — см.
 * ТЗ п.1.3). Пайплайн одного прогона [recomputeClusters]:
 *
 * 1. Взять по одному представительному сообщению на чат (MessageDao.getLatestMessagePerChat).
 * 2. Для каждого чата построить короткий представительный текст (последние
 *    несколько сообщений) и посчитать его хэш; если хэш совпадает с уже
 *    сохранённым — эмбеддинг НЕ пересчитывается (экономия вызовов Gemini на
 *    чатах, где ничего не изменилось с прошлого прогона).
 * 3. Иначе — вызвать Gemini embedContent (taskType=CLUSTERING).
 * 4. Greedy incremental clustering по косинусному сходству с порогом
 *    AppConfig.CLUSTERING_SIMILARITY_THRESHOLD: чат уходит в существующий
 *    кластер, если сходство с его центроидом выше порога, иначе создаёт новый.
 *    Выбрано вместо k-means/иерархической кластеризации, т.к. количество
 *    кластеров заранее не известно и не должно быть жёстко задано пользователем —
 *    greedy-проход даёт естественное количество групп за один линейный проход.
 * 5. Для кластеров из 2+ чатов — один вызов generateText с фрагментами из этих
 *    чатов, чтобы получить короткое человекочитаемое название. Кластеры из
 *    одного чата называются просто именем этого чата — отдельный вызов Gemini
 *    ради ярлыка для одного чата был бы пустой тратой токенов.
 *
 * Ошибка эмбеддинга для отдельного чата (например, временная сеть) не валит
 * весь прогон — чат просто пропускается в этом прогоне и подхватится в
 * следующем; итоговый [ClusteringResult.Success.skipped] сообщает об этом честно.
 */
class ClusteringRepository(
    private val messageDao: MessageDao,
    private val chatClusterDao: ChatClusterDao,
    private val geminiRepository: GeminiRepository,
) {

    fun observeClusters(): Flow<List<ChatClusterEntity>> = chatClusterDao.observeAll()

    suspend fun recomputeClusters(): ClusteringResult {
        val latestPerChat = messageDao.getLatestMessagePerChat()
        if (latestPerChat.isEmpty()) return ClusteringResult.Empty

        val inputs = mutableListOf<ChatEmbeddingInput>()
        var skipped = 0

        for (chat in latestPerChat) {
            val recent = messageDao.getRecentByChat(
                source = chat.source,
                chatId = chat.chatId,
                limit = AppConfig.CLUSTERING_MAX_MESSAGES_PER_CHAT,
            )
            val displayName = chat.senderDisplayName.ifBlank {
                chat.subject?.takeIf { it.isNotBlank() } ?: chat.chatId
            }
            val text = ClusteringPromptBuilder.buildChatRepresentativeText(displayName, recent)
            val hash = text.hashCode()

            val cached = chatClusterDao.getByChatKey(chat.source, chat.chatId)
            val embedding: FloatArray = if (cached != null && cached.representativeTextHash == hash) {
                EmbeddingMath.toFloatArray(cached.embedding)
            } else {
                when (val result = geminiRepository.generateEmbedding(text)) {
                    is GeminiEmbedResult.Success -> result.values
                    is GeminiEmbedResult.Error -> {
                        skipped++
                        continue
                    }
                }
            }

            inputs.add(
                ChatEmbeddingInput(
                    source = chat.source,
                    chatId = chat.chatId,
                    displayName = displayName,
                    representativeText = text,
                    representativeTextHash = hash,
                    embedding = embedding,
                )
            )
        }

        if (inputs.isEmpty()) {
            return if (skipped > 0) {
                ClusteringResult.Error("Не удалось посчитать ни одного эмбеддинга (проверьте соединение и API-ключ).")
            } else {
                ClusteringResult.Empty
            }
        }

        val buckets = greedyCluster(inputs)

        val now = System.currentTimeMillis()
        val entities = mutableListOf<ChatClusterEntity>()
        for (bucket in buckets) {
            val label = if (bucket.members.size >= 2) {
                labelCluster(bucket) ?: bucket.members.first().displayName
            } else {
                bucket.members.first().displayName
            }
            bucket.members.forEach { member ->
                entities.add(
                    ChatClusterEntity(
                        source = member.source,
                        chatId = member.chatId,
                        displayName = member.displayName,
                        embeddingModel = AppConfig.GEMINI_EMBEDDING_MODEL_DEFAULT,
                        embedding = EmbeddingMath.toByteArray(member.embedding),
                        representativeTextHash = member.representativeTextHash,
                        clusterId = bucket.id,
                        clusterLabel = label,
                        updatedAtMillis = now,
                    )
                )
            }
        }

        chatClusterDao.upsertAll(entities)

        // Убираем из хранилища кластеров чаты, которые больше не существуют в messages
        // (например, отключили Gmail и удалили его сообщения) — по источникам, участвовавшим в этом прогоне.
        latestPerChat.groupBy { it.source }.forEach { (source, chats) ->
            chatClusterDao.deleteMissing(source, chats.map { it.chatId })
        }

        return ClusteringResult.Success(
            clusterCount = buckets.size,
            chatCount = inputs.size,
            skipped = skipped,
        )
    }

    private fun greedyCluster(inputs: List<ChatEmbeddingInput>): List<ClusterBucket> {
        val buckets = mutableListOf<ClusterBucket>()
        var nextId = 0
        for (item in inputs) {
            var bestBucket: ClusterBucket? = null
            var bestSimilarity = -1f
            for (bucket in buckets) {
                val similarity = EmbeddingMath.cosineSimilarity(item.embedding, bucket.centroid())
                if (similarity > bestSimilarity) {
                    bestSimilarity = similarity
                    bestBucket = bucket
                }
            }
            if (bestBucket != null && bestSimilarity >= AppConfig.CLUSTERING_SIMILARITY_THRESHOLD) {
                bestBucket.members.add(item)
            } else {
                val newBucket = ClusterBucket(nextId++)
                newBucket.members.add(item)
                buckets.add(newBucket)
            }
        }
        return buckets
    }

    private suspend fun labelCluster(bucket: ClusterBucket): String? {
        val snippets = bucket.members.map { it.representativeText }
        val prompt = ClusteringPromptBuilder.buildClusterLabelPrompt(snippets)
        return when (
            val result = geminiRepository.generateText(
                prompt = prompt,
                feature = AppConfig.Feature.CLUSTERING_EMBEDDING,
            )
        ) {
            is GeminiCallResult.Success -> result.text.trim().take(60)
            is GeminiCallResult.Error -> null
        }
    }
}

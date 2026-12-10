package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Этап 5: одна запись на "чат" (пара source+chatId, та же группировка, что и
 * в messages — см. MessageDao.getLatestMessagePerChat) — хранит последний
 * посчитанный эмбеддинг представительного текста чата и назначенный кластер.
 *
 * Эмбеддинг хранится как BLOB (сырые float32, little-endian) прямо в Room —
 * см. ARCHITECTURE.md, раздел 3: для объёма данных одного пользователя (десятки
 * чатов, не миллионы) in-memory similarity search достаточно, отдельная
 * векторная СУБД не оправдана на MVP.
 *
 * [representativeTextHash] — хэш текста, из которого посчитан эмбеддинг. Если
 * при следующем запуске кластеризации представительный текст чата не изменился
 * (нет новых сообщений с прошлого расчёта), Gemini НЕ вызывается повторно —
 * это единственный практичный способ не тратить эмбеддинги впустую на чаты,
 * где ничего не произошло.
 *
 * [clusterId] — не "жёсткая категория" из фиксированного enum, а просто число,
 * присвоенное текущим прогоном кластеризации (см. ClusteringRepository) — при
 * следующем прогоне кластеры пересчитываются заново и id могут не совпадать
 * со старыми. [clusterLabel] — человекочитаемое имя кластера, сгенерированное
 * Gemini (например, "Работа", "Семья", "Доставки/уведомления").
 */
@Entity(
    tableName = "chat_clusters",
    indices = [Index(value = ["source", "chatId"], unique = true)],
)
data class ChatClusterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val source: String,
    val chatId: String,
    val displayName: String,
    val embeddingModel: String,
    val embedding: ByteArray,
    val representativeTextHash: Int,
    val clusterId: Int,
    val clusterLabel: String,
    val updatedAtMillis: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatClusterEntity) return false
        return id == other.id && source == other.source && chatId == other.chatId &&
            displayName == other.displayName && embeddingModel == other.embeddingModel &&
            embedding.contentEquals(other.embedding) &&
            representativeTextHash == other.representativeTextHash &&
            clusterId == other.clusterId && clusterLabel == other.clusterLabel &&
            updatedAtMillis == other.updatedAtMillis
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + source.hashCode()
        result = 31 * result + chatId.hashCode()
        result = 31 * result + embedding.contentHashCode()
        return result
    }
}

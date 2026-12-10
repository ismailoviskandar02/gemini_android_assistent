package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Этап 6: один эмбеддинг на одно сообщение (в отличие от Этапа 5, где эмбеддинг
 * считается на "представительный текст чата" — здесь нужна точность на уровне
 * конкретного сообщения, т.к. семантический поиск должен находить конкретную
 * фразу/договорённость, а не просто "похожий чат").
 *
 * [messageId] — не FK на уровне Room (никакой @ForeignKey с CASCADE не заведено
 * намеренно: сообщения из messages никогда не удаляются по одному, только
 * таблицей целиком при отключении источника — см. MessageRepository — так что
 * risk осиротевших embedding-строк на MVP принят сознательно, а не отловлен
 * миграцией; таблицу можно очистить полностью через clearAll при необходимости).
 */
@Entity(tableName = "message_embeddings")
data class MessageEmbeddingEntity(
    @PrimaryKey
    val messageId: Long,
    val embeddingModel: String,
    val embedding: ByteArray,
    val indexedAtMillis: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MessageEmbeddingEntity) return false
        return messageId == other.messageId && embeddingModel == other.embeddingModel &&
            embedding.contentEquals(other.embedding) && indexedAtMillis == other.indexedAtMillis
    }

    override fun hashCode(): Int {
        var result = messageId.hashCode()
        result = 31 * result + embedding.contentHashCode()
        return result
    }
}

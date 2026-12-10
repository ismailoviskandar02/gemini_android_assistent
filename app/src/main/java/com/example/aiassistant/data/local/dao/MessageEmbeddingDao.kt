package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.aiassistant.data.local.entity.MessageEmbeddingEntity
import com.example.aiassistant.data.local.entity.MessageEntity

@Dao
interface MessageEmbeddingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MessageEmbeddingEntity>)

    /**
     * Сообщения, у которых ещё нет эмбеддинга — то, что должно быть проиндексировано
     * следующим [com.example.aiassistant.data.repository.SemanticSearchRepository.indexPendingMessages].
     * LEFT JOIN + IS NULL, а не NOT IN (SELECT ...) — понятнее план выполнения и
     * не деградирует на больших таблицах так, как может NOT IN с NULL-семантикой.
     */
    @Query(
        """
        SELECT m.* FROM messages m
        LEFT JOIN message_embeddings e ON m.id = e.messageId
        WHERE e.messageId IS NULL
        ORDER BY m.timestampUtcMillis DESC
        LIMIT :limit
        """
    )
    suspend fun getMessagesPendingEmbedding(limit: Int): List<MessageEntity>

    @Query("SELECT COUNT(*) FROM messages m LEFT JOIN message_embeddings e ON m.id = e.messageId WHERE e.messageId IS NULL")
    suspend fun countPendingEmbedding(): Int

    @Query("SELECT COUNT(*) FROM message_embeddings")
    suspend fun countIndexed(): Int

    /**
     * Все проиндексированные сообщения вместе с их эмбеддингами — используется
     * SemanticSearchRepository для brute-force cosine similarity в памяти (см.
     * ARCHITECTURE.md, раздел 4 — тот же принцип, что и для кластеризации чатов,
     * только на уровне отдельных сообщений, а не одного вектора на чат).
     */
    @Query(
        """
        SELECT m.* FROM messages m
        INNER JOIN message_embeddings e ON m.id = e.messageId
        """
    )
    suspend fun getAllIndexedMessages(): List<MessageEntity>

    @Query("SELECT * FROM message_embeddings")
    suspend fun getAllEmbeddings(): List<MessageEmbeddingEntity>

    /** Полная переиндексация (например, при смене embedding-модели) — стирает все эмбеддинги. */
    @Query("DELETE FROM message_embeddings")
    suspend fun clearAll()
}

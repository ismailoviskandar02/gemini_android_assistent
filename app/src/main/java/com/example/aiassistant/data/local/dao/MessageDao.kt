package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.aiassistant.data.local.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    /**
     * REPLACE по уникальному индексу (source, externalId): повторная синхронизация
     * того же письма обновляет запись (например, если isRead изменился), не создаёт дубликат.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages WHERE source = :source ORDER BY timestampUtcMillis DESC LIMIT :limit")
    fun observeRecentBySource(source: String, limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages ORDER BY timestampUtcMillis DESC LIMIT :limit")
    fun observeRecentAll(limit: Int): Flow<List<MessageEntity>>

    @Query("SELECT COUNT(*) FROM messages WHERE source = :source AND isRead = 0")
    fun observeUnreadCount(source: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE source = :source")
    suspend fun countBySource(source: String): Int

    /**
     * Одноразовая (не реактивная) выборка сообщений с [sinceMillis] — используется
     * DigestRepository для построения текста суммаризации за окно времени
     * (Этап 3). ASC — чтобы Gemini видел сообщения в хронологическом порядке.
     */
    @Query("SELECT * FROM messages WHERE timestampUtcMillis >= :sinceMillis ORDER BY timestampUtcMillis ASC")
    suspend fun getMessagesSince(sinceMillis: Long): List<MessageEntity>

    /**
     * Одна (последняя) запись на каждую пару (source, chatId) — используется
     * ClusteringRepository (Этап 5), чтобы получить список "чатов" как таковых:
     * в таблице messages нет отдельной сущности "чат", группировка идёт на лету.
     * Через INNER JOIN на MAX(timestampUtcMillis), а не "GROUP BY + произвольные
     * столбцы" — поведение GROUP BY для не-агрегированных колонок в SQLite не
     * специфицировано контрактом Room/SQL, а через JOIN результат детерминирован.
     */
    @Query(
        """
        SELECT m.* FROM messages m
        INNER JOIN (
            SELECT source, chatId, MAX(timestampUtcMillis) AS maxTs
            FROM messages
            GROUP BY source, chatId
        ) latest
        ON m.source = latest.source AND m.chatId = latest.chatId AND m.timestampUtcMillis = latest.maxTs
        """
    )
    suspend fun getLatestMessagePerChat(): List<MessageEntity>

    /** Несколько последних сообщений одного чата — представительный текст для эмбеддинга. */
    @Query(
        "SELECT * FROM messages WHERE source = :source AND chatId = :chatId " +
            "ORDER BY timestampUtcMillis DESC LIMIT :limit"
    )
    suspend fun getRecentByChat(source: String, chatId: String, limit: Int): List<MessageEntity>
}

package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.aiassistant.data.local.entity.ChatClusterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatClusterDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ChatClusterEntity>)

    @Query("SELECT * FROM chat_clusters")
    suspend fun getAll(): List<ChatClusterEntity>

    @Query("SELECT * FROM chat_clusters ORDER BY clusterId ASC, updatedAtMillis DESC")
    fun observeAll(): Flow<List<ChatClusterEntity>>

    @Query("SELECT * FROM chat_clusters WHERE source = :source AND chatId = :chatId LIMIT 1")
    suspend fun getByChatKey(source: String, chatId: String): ChatClusterEntity?

    /** Чаты, которые пропали из messages (например, отключили источник) — не показываем их кластер. */
    @Query("DELETE FROM chat_clusters WHERE source = :source AND chatId NOT IN (:keepChatIds)")
    suspend fun deleteMissing(source: String, keepChatIds: List<String>)
}

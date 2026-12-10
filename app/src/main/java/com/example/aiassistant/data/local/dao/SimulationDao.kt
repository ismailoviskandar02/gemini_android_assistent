package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SimulationDao {

    @Insert
    suspend fun insert(message: SimulationMessageEntity): Long

    @Query(
        "SELECT * FROM simulation_messages WHERE source = :source AND chatId = :chatId " +
            "ORDER BY createdAtMillis ASC"
    )
    fun observeConversation(source: String, chatId: String): Flow<List<SimulationMessageEntity>>

    /** Одноразовая выборка — используется при построении промпта (последние N реплик диалога). */
    @Query(
        "SELECT * FROM simulation_messages WHERE source = :source AND chatId = :chatId " +
            "ORDER BY createdAtMillis DESC LIMIT :limit"
    )
    suspend fun getRecentTurns(source: String, chatId: String, limit: Int): List<SimulationMessageEntity>

    @Query("DELETE FROM simulation_messages WHERE source = :source AND chatId = :chatId")
    suspend fun clearConversation(source: String, chatId: String)
}

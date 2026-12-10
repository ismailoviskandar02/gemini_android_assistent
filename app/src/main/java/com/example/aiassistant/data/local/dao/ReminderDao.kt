package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.aiassistant.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    /**
     * IGNORE, а не REPLACE: см. комментарий в ReminderEntity — повторное извлечение
     * той же формулировки не должно затирать статус, уже выставленный пользователем.
     * Возвращает список id (для уже существующих строк Room вернёт -1 — используется
     * только для подсчёта реально новых записей в ReminderExtractionRepository).
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(reminders: List<ReminderEntity>): List<Long>

    @Query("SELECT * FROM reminders ORDER BY (status = 'PENDING') DESC, dueAtMillis IS NULL, dueAtMillis ASC, extractedAtMillis DESC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("UPDATE reminders SET status = :status, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, updatedAtMillis: Long)
}

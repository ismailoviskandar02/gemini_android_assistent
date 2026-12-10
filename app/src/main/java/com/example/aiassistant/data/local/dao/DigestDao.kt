package com.example.aiassistant.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.aiassistant.data.local.entity.DigestEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DigestDao {

    @Insert
    suspend fun insert(digest: DigestEntity): Long

    @Query("SELECT * FROM digests ORDER BY generatedAtMillis DESC")
    fun observeAll(): Flow<List<DigestEntity>>

    /** Используется, чтобы определить начало окна для следующего дайджеста. */
    @Query("SELECT * FROM digests ORDER BY generatedAtMillis DESC LIMIT 1")
    suspend fun getLatest(): DigestEntity?
}

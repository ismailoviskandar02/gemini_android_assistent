package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Одна запись = один вызов Gemini API. Хранится только локально (Room),
 * никогда не отправляется на внешний backend — это приватные данные пользователя
 * о паттернах его использования приложения.
 */
@Entity(tableName = "token_usage")
data class TokenUsageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Unix millis, UTC. */
    val timestamp: Long,
    /** Одно из значений AppConfig.Feature.* */
    val feature: String,
    val modelName: String,
    val promptTokenCount: Int,
    val candidatesTokenCount: Int,
    val totalTokenCount: Int,
)

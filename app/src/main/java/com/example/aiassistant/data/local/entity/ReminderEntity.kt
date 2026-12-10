package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Значения поля [ReminderEntity.status]. */
object ReminderStatus {
    const val PENDING = "PENDING"
    const val DONE = "DONE"
    /** Пользователь отметил как неактуальное/ложное срабатывание — не показывается в активных. */
    const val DISMISSED = "DISMISSED"
}

/** Значения поля [ReminderEntity.whoPromised] — кто дал обещание/договорённость. */
object ReminderParty {
    const val USER = "user"
    const val OTHER = "other"
    /** Gemini не смог однозначно определить сторону — показываем как есть, без выдумывания. */
    const val UNKNOWN = "unknown"
}

/**
 * Одно извлечённое обещание/договорённость из переписки (Этап 7).
 *
 * Уникальный индекс на (source, chatId, promiseTextHash) — если Gemini на следующем
 * прогоне снова "увидит" ту же формулировку в новом окне сообщений (например,
 * человек напомнил о том же в новом письме), запись не дублируется благодаря
 * OnConflictStrategy.IGNORE в ReminderDao. Важное следствие: IGNORE, а не REPLACE,
 * специально выбран, чтобы повторное извлечение НЕ затирало status, если пользователь
 * уже отметил напоминание как выполненное/неактуальное.
 */
@Entity(
    tableName = "reminders",
    indices = [Index(value = ["source", "chatId", "promiseTextHash"], unique = true)],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val source: String,
    val chatId: String,
    val chatDisplayName: String,
    val promiseText: String,
    val promiseTextHash: Int,
    /** [ReminderParty.USER] / [ReminderParty.OTHER] / [ReminderParty.UNKNOWN]. */
    val whoPromised: String,
    /** Срок, если он явно назван в переписке (например, "до пятницы") — иначе null, без домысливания. */
    val dueAtMillis: Long?,
    /** [ReminderStatus]. */
    val status: String,
    val extractedAtMillis: Long,
    val updatedAtMillis: Long,
)

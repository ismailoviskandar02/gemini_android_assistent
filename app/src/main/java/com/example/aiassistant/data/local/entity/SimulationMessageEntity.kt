package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Значения поля [SimulationMessageEntity.role]. */
object SimulationRole {
    /** Реплика, которую в диалоге с симуляцией напечатал сам пользователь. */
    const val USER = "user"
    /** Реплика, сгенерированная Gemini "в роли" контакта — НЕ реальное сообщение. */
    const val SIMULATED_CONTACT = "simulated_contact"
}

/**
 * Этап 9: одна реплика симулированного диалога с контактом.
 *
 * Намеренно ОТДЕЛЬНАЯ таблица от [MessageEntity] ("messages") — это ключевое
 * архитектурное решение раздела 1, п.4 prompt.md: симулированная переписка
 * никогда не должна попасть в общую ленту, дайджест, кластеризацию, поиск или
 * извлечение напоминаний как будто это реальные сообщения. Общий (source, chatId)
 * с реальным чатом используется только для того, чтобы ПРИВЯЗАТЬ симуляцию к
 * контакту и подтянуть стиль его реальных сообщений в промпт — никаких JOIN
 * или общих запросов с таблицей messages эта таблица не участвует.
 */
@Entity(
    tableName = "simulation_messages",
    indices = [Index(value = ["source", "chatId"])],
)
data class SimulationMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val source: String,
    val chatId: String,
    val chatDisplayName: String,
    /** [SimulationRole.USER] или [SimulationRole.SIMULATED_CONTACT]. */
    val role: String,
    val text: String,
    val createdAtMillis: Long,
)

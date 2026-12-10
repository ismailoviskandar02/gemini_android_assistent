package com.example.aiassistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Локальное хранилище сообщений из всех источников (Gmail/Telegram/SMS).
 * Уникальный индекс (source, externalId) — при повторной синхронизации то же
 * письмо/сообщение обновляется (REPLACE), а не дублируется.
 */
@Entity(
    tableName = "messages",
    indices = [Index(value = ["source", "externalId"], unique = true)],
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Строковое имя MessageSourceType (GMAIL/TELEGRAM/SMS). */
    val source: String,
    val externalId: String,
    val chatId: String,
    val senderDisplayName: String,
    val senderIdentifier: String,
    val subject: String?,
    val text: String,
    val timestampUtcMillis: Long,
    val isRead: Boolean,
    /** Когда запись синхронизирована локально — для отладки и будущих инкрементальных синков. */
    val syncedAtMillis: Long,
)

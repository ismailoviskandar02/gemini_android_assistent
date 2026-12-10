package com.example.aiassistant.data.repository

import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.entity.MessageEntity
import com.example.aiassistant.domain.MessageSourceType
import com.example.aiassistant.domain.SourceMessage
import kotlinx.coroutines.flow.Flow

class MessageRepository(private val dao: MessageDao) {

    suspend fun upsertFromSource(messages: List<SourceMessage>) {
        val now = System.currentTimeMillis()
        dao.upsertAll(
            messages.map { msg ->
                MessageEntity(
                    source = msg.source.name,
                    externalId = msg.externalId,
                    chatId = msg.chatId,
                    senderDisplayName = msg.senderDisplayName,
                    senderIdentifier = msg.senderIdentifier,
                    subject = msg.subject,
                    text = msg.text,
                    timestampUtcMillis = msg.timestampUtcMillis,
                    isRead = msg.isRead,
                    syncedAtMillis = now,
                )
            }
        )
    }

    fun observeRecent(source: MessageSourceType, limit: Int = 50): Flow<List<MessageEntity>> =
        dao.observeRecentBySource(source.name, limit)

    fun observeRecentAll(limit: Int = 50): Flow<List<MessageEntity>> =
        dao.observeRecentAll(limit)

    fun observeUnreadCount(source: MessageSourceType): Flow<Int> =
        dao.observeUnreadCount(source.name)

    suspend fun countBySource(source: MessageSourceType): Int = dao.countBySource(source.name)
}

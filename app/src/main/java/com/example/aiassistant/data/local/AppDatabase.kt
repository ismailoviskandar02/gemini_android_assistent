package com.example.aiassistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration
import com.example.aiassistant.data.local.dao.ChatClusterDao
import com.example.aiassistant.data.local.dao.DigestDao
import com.example.aiassistant.data.local.dao.MessageDao
import com.example.aiassistant.data.local.dao.MessageEmbeddingDao
import com.example.aiassistant.data.local.dao.ReminderDao
import com.example.aiassistant.data.local.dao.SimulationDao
import com.example.aiassistant.data.local.dao.TokenUsageDao
import com.example.aiassistant.data.local.entity.ChatClusterEntity
import com.example.aiassistant.data.local.entity.DigestEntity
import com.example.aiassistant.data.local.entity.MessageEmbeddingEntity
import com.example.aiassistant.data.local.entity.MessageEntity
import com.example.aiassistant.data.local.entity.ReminderEntity
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import com.example.aiassistant.data.local.entity.TokenUsageEntity

/**
 * Версия 7 (Этап 9): добавлена таблица simulation_messages (реплики симуляции
 * собеседника) — намеренно ОТДЕЛЬНАЯ от messages, см. SimulationMessageEntity.
 * Версия 6 (Этап 7): добавлена таблица reminders (извлечённые обещания/договорённости).
 * Версия 5 (Этап 6): добавлена таблица message_embeddings (эмбеддинги отдельных
 * сообщений для семантического поиска).
 * Версия 4 (Этап 5): добавлена таблица chat_clusters (эмбеддинги чатов + кластер).
 * Версия 3 (Этап 3): добавлена таблица digests (история дневных дайджестов).
 * Версия 2 (Этап 2): добавлена таблица messages (Gmail; Telegram/SMS переиспользуют
 * ту же таблицу на этапах 4/8). Начиная с версии 2 — только explicit-миграции,
 * fallbackToDestructiveMigration не используется, чтобы не терять данные пользователя.
 */
@Database(
    entities = [
        TokenUsageEntity::class,
        MessageEntity::class,
        DigestEntity::class,
        ChatClusterEntity::class,
        MessageEmbeddingEntity::class,
        ReminderEntity::class,
        SimulationMessageEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun tokenUsageDao(): TokenUsageDao
    abstract fun messageDao(): MessageDao
    abstract fun digestDao(): DigestDao
    abstract fun chatClusterDao(): ChatClusterDao
    abstract fun messageEmbeddingDao(): MessageEmbeddingDao
    abstract fun reminderDao(): ReminderDao
    abstract fun simulationDao(): SimulationDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        source TEXT NOT NULL,
                        externalId TEXT NOT NULL,
                        chatId TEXT NOT NULL,
                        senderDisplayName TEXT NOT NULL,
                        senderIdentifier TEXT NOT NULL,
                        subject TEXT,
                        text TEXT NOT NULL,
                        timestampUtcMillis INTEGER NOT NULL,
                        isRead INTEGER NOT NULL,
                        syncedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_messages_source_externalId ON messages(source, externalId)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS digests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        generatedAtMillis INTEGER NOT NULL,
                        windowStartMillis INTEGER NOT NULL,
                        windowEndMillis INTEGER NOT NULL,
                        messageCount INTEGER NOT NULL,
                        sourceBreakdown TEXT NOT NULL,
                        summaryText TEXT NOT NULL,
                        modelName TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS chat_clusters (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        source TEXT NOT NULL,
                        chatId TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        embeddingModel TEXT NOT NULL,
                        embedding BLOB NOT NULL,
                        representativeTextHash INTEGER NOT NULL,
                        clusterId INTEGER NOT NULL,
                        clusterLabel TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_chat_clusters_source_chatId ON chat_clusters(source, chatId)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS message_embeddings (
                        messageId INTEGER PRIMARY KEY NOT NULL,
                        embeddingModel TEXT NOT NULL,
                        embedding BLOB NOT NULL,
                        indexedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS reminders (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        source TEXT NOT NULL,
                        chatId TEXT NOT NULL,
                        chatDisplayName TEXT NOT NULL,
                        promiseText TEXT NOT NULL,
                        promiseTextHash INTEGER NOT NULL,
                        whoPromised TEXT NOT NULL,
                        dueAtMillis INTEGER,
                        status TEXT NOT NULL,
                        extractedAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_reminders_source_chatId_promiseTextHash " +
                        "ON reminders(source, chatId, promiseTextHash)"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS simulation_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        source TEXT NOT NULL,
                        chatId TEXT NOT NULL,
                        chatDisplayName TEXT NOT NULL,
                        role TEXT NOT NULL,
                        text TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_simulation_messages_source_chatId " +
                        "ON simulation_messages(source, chatId)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_assistant.db",
                )
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
                    )
                    .build().also { INSTANCE = it }
            }
    }
}

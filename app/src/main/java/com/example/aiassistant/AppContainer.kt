package com.example.aiassistant

import android.content.Context
import com.example.aiassistant.data.gmail.GmailAuthManager
import com.example.aiassistant.data.gmail.GmailSourceAdapter
import com.example.aiassistant.data.local.AppDatabase
import com.example.aiassistant.data.local.DigestPreferences
import com.example.aiassistant.data.local.ReminderPreferences
import com.example.aiassistant.data.local.SimulationPreferences
import com.example.aiassistant.data.remote.GeminiClient
import com.example.aiassistant.data.remote.gmail.GmailClient
import com.example.aiassistant.data.repository.ClusteringRepository
import com.example.aiassistant.data.repository.DigestRepository
import com.example.aiassistant.data.repository.GeminiRepository
import com.example.aiassistant.data.repository.MessageRepository
import com.example.aiassistant.data.repository.ReminderExtractionRepository
import com.example.aiassistant.data.repository.SemanticSearchRepository
import com.example.aiassistant.data.repository.SimulationRepository
import com.example.aiassistant.data.repository.TokenUsageRepository
import com.example.aiassistant.data.security.ApiKeyManager
import com.example.aiassistant.data.sms.SmsSourceAdapter
import com.example.aiassistant.data.telegram.TelegramAuthManager
import com.example.aiassistant.data.telegram.TelegramCredentialsManager
import com.example.aiassistant.data.telegram.TelegramSourceAdapter
import com.example.aiassistant.notification.DigestNotifier

/**
 * Ручной, минимальный контейнер зависимостей (без Hilt/Dagger) — оправдан
 * на размере проекта. Если проект вырастет дальше (Этапы 4-9 добавят TDLib,
 * WorkManager-джобы, несколько репозиториев источников), стоит рассмотреть Hilt.
 * Пока осознанно откладываем эту зависимость ради простоты сборки.
 */
class AppContainer(context: Context) {
    /** Безопасно хранить и передавать дальше (например, в ViewModel для DigestScheduler) — это applicationContext, не Activity. */
    val applicationContext: Context = context.applicationContext

    val apiKeyManager: ApiKeyManager = ApiKeyManager(context)
    private val database: AppDatabase = AppDatabase.getInstance(context)
    val tokenUsageRepository: TokenUsageRepository = TokenUsageRepository(database.tokenUsageDao())
    val geminiRepository: GeminiRepository = GeminiRepository(
        apiService = GeminiClient.service,
        apiKeyManager = apiKeyManager,
        tokenUsageRepository = tokenUsageRepository,
    )

    // --- Этап 2: Gmail ---
    val gmailAuthManager: GmailAuthManager = GmailAuthManager(context)
    val messageRepository: MessageRepository = MessageRepository(database.messageDao())
    val gmailSourceAdapter: GmailSourceAdapter = GmailSourceAdapter(
        authManager = gmailAuthManager,
        apiService = GmailClient.service,
    )

    // --- Этап 3: суммаризация и дневной дайджест ---
    val digestPreferences: DigestPreferences = DigestPreferences(context)
    val digestNotifier: DigestNotifier = DigestNotifier(applicationContext)
    val digestRepository: DigestRepository = DigestRepository(
        messageDao = database.messageDao(),
        digestDao = database.digestDao(),
        geminiRepository = geminiRepository,
    )

    // --- Этап 4: Telegram (TDLib) ---
    val telegramCredentialsManager: TelegramCredentialsManager = TelegramCredentialsManager(context)
    val telegramAuthManager: TelegramAuthManager = TelegramAuthManager(applicationContext, telegramCredentialsManager)
    val telegramSourceAdapter: TelegramSourceAdapter = TelegramSourceAdapter(telegramAuthManager)

    // --- Этап 5: кластеризация чатов на эмбеддингах ---
    val clusteringRepository: ClusteringRepository = ClusteringRepository(
        messageDao = database.messageDao(),
        chatClusterDao = database.chatClusterDao(),
        geminiRepository = geminiRepository,
    )

    // --- Этап 6: семантический поиск ---
    val semanticSearchRepository: SemanticSearchRepository = SemanticSearchRepository(
        messageEmbeddingDao = database.messageEmbeddingDao(),
        geminiRepository = geminiRepository,
    )

    // --- Этап 7: умные напоминания (невыполненные обещания из переписки) ---
    val reminderPreferences: ReminderPreferences = ReminderPreferences(context)
    val reminderExtractionRepository: ReminderExtractionRepository = ReminderExtractionRepository(
        messageDao = database.messageDao(),
        reminderDao = database.reminderDao(),
        reminderPreferences = reminderPreferences,
        geminiRepository = geminiRepository,
    )

    // --- Этап 8: SMS ---
    val smsSourceAdapter: SmsSourceAdapter = SmsSourceAdapter(applicationContext)

    // --- Этап 9: симуляция собеседника (feature flag, выключено по умолчанию) ---
    val simulationPreferences: SimulationPreferences = SimulationPreferences(context)
    val simulationRepository: SimulationRepository = SimulationRepository(
        messageDao = database.messageDao(),
        simulationDao = database.simulationDao(),
        geminiRepository = geminiRepository,
    )
}

package com.example.aiassistant.data.telegram

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * STUB-реализация [TelegramAuthManager] для варианта сборки `stub` (флейвор
 * `telegram`, см. `app/build.gradle.kts`). Используется, когда реальные
 * бинарники TDLib (`org.drinkless.tdlib.*`) не подключены к проекту —
 * позволяет собрать и запустить всё приложение (Gmail/SMS/дайджест/
 * кластеризация/поиск/напоминания/симуляция) без TDLib.
 *
 * Публичный API 1:1 совпадает с "боевой" реализацией в
 * `src/real/java/.../data/telegram/TelegramAuthManager.kt` — переключение
 * между ними делается ТОЛЬКО выбором Gradle-варианта (`stubDebug` vs
 * `realDebug`), без изменений в вызывающем коде (`AppContainer`,
 * `TelegramSettingsViewModel`).
 *
 * Как включить настоящий Telegram: см. README.md, раздел "Настройка
 * Telegram", и `app/build.gradle.kts`, комментарий у флейвора `real`.
 */
class TelegramAuthManager(
    @Suppress("UNUSED_PARAMETER") context: Context,
    @Suppress("UNUSED_PARAMETER") credentialsManager: TelegramCredentialsManager,
) {
    private val _state = MutableStateFlow<TelegramAuthState>(
        TelegramAuthState.Error(
            "Telegram недоступен в этой сборке: TDLib не подключён (используется stub-флейвор). " +
                "См. README.md → «Настройка Telegram», затем соберите вариант realDebug.",
        ),
    )
    val state: StateFlow<TelegramAuthState> = _state.asStateFlow()

    fun start() {
        // Намеренно ничего не делает — нет TDLib Client для создания.
        // Состояние уже выставлено в конструкторе как понятная для UI ошибка.
    }

    fun provideCredentials(apiId: Int, apiHash: String) {
        // api_id/api_hash в stub-сборке сохранять некуда применить — TDLib
        // Client не создаётся. Состояние осознанно не меняем, чтобы UI
        // продолжал показывать причину недоступности, а не тихо "зависал".
    }

    fun isReady(): Boolean = false

    suspend fun submitPhoneNumber(phoneNumber: String): Result<Unit> = unavailable()

    suspend fun submitCode(code: String): Result<Unit> = unavailable()

    suspend fun submitPassword(password: String): Result<Unit> = unavailable()

    suspend fun logOut(): Result<Unit> = unavailable()

    private fun unavailable(): Result<Unit> = Result.failure(
        IllegalStateException(
            "Telegram недоступен в этой сборке (stub-флейвор, TDLib не подключён).",
        ),
    )
}

package com.example.aiassistant.ui.telegram

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.repository.MessageRepository
import com.example.aiassistant.data.telegram.TelegramAuthManager
import com.example.aiassistant.data.telegram.TelegramAuthState
import com.example.aiassistant.data.telegram.TelegramSourceAdapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TelegramSettingsViewModel(
    val authManager: TelegramAuthManager,
    private val sourceAdapter: TelegramSourceAdapter,
    private val messageRepository: MessageRepository,
) : ViewModel() {

    val authState: StateFlow<TelegramAuthState> = authManager.state

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    init {
        // Идемпотентно: если Client уже создан (например, экран пересобрался
        // после поворота экрана), start() ничего не делает.
        authManager.start()
    }

    fun submitCredentials(apiIdRaw: String, apiHash: String) {
        val apiId = apiIdRaw.trim().toIntOrNull()
        if (apiId == null || apiHash.isBlank()) {
            _statusMessage.value = "Введите числовой api_id и непустой api_hash с my.telegram.org/apps."
            return
        }
        _statusMessage.value = null
        authManager.provideCredentials(apiId, apiHash.trim())
    }

    fun submitPhoneNumber(phone: String) = launchAuthStep {
        authManager.submitPhoneNumber(phone)
    }

    fun submitCode(code: String) = launchAuthStep {
        authManager.submitCode(code)
    }

    fun submitPassword(password: String) = launchAuthStep {
        authManager.submitPassword(password)
    }

    fun logOut() = launchAuthStep {
        authManager.logOut()
    }

    private fun launchAuthStep(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _statusMessage.value = null
            block().onFailure { error ->
                _statusMessage.value = error.message ?: "Ошибка авторизации Telegram."
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _isSyncing.value = true
            _statusMessage.value = null
            sourceAdapter.fetchRecentMessages(AppConfig.TELEGRAM_SYNC_MAX_CHATS)
                .onSuccess { messages ->
                    messageRepository.upsertFromSource(messages)
                    _statusMessage.value = "Синхронизировано чатов: ${messages.size}."
                }
                .onFailure { error ->
                    _statusMessage.value = error.message ?: "Ошибка синхронизации Telegram."
                }
            _isSyncing.value = false
        }
    }
}

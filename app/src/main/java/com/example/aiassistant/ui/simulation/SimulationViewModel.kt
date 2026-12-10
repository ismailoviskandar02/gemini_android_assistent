package com.example.aiassistant.ui.simulation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.local.SimulationPreferences
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import com.example.aiassistant.data.repository.SimulationChatCandidate
import com.example.aiassistant.data.repository.SimulationRepository
import com.example.aiassistant.data.repository.SimulationSendResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SimulationUiState(
    val featureEnabled: Boolean = false,
    val candidateChats: List<SimulationChatCandidate> = emptyList(),
    val isLoadingChats: Boolean = false,
    val selectedChat: SimulationChatCandidate? = null,
    val conversation: List<SimulationMessageEntity> = emptyList(),
    val isSending: Boolean = false,
    val statusMessage: String? = null,
)

/**
 * Этап 9. ВАЖНО: [SimulationPreferences.isEnabled] переключается ТОЛЬКО через
 * [setFeatureEnabled], которая вызывается ТОЛЬКО из явного действия пользователя
 * на экране (переключатель Switch) — см. требование "включается пользователем
 * осознанно" (prompt.md, раздел 1, п.4). Ни один другой метод здесь не включает
 * флаг сам по себе.
 */
class SimulationViewModel(
    private val simulationRepository: SimulationRepository,
    private val simulationPreferences: SimulationPreferences,
) : ViewModel() {

    private val candidateChats = MutableStateFlow<List<SimulationChatCandidate>>(emptyList())
    private val isLoadingChats = MutableStateFlow(false)
    private val selectedChat = MutableStateFlow<SimulationChatCandidate?>(null)
    private val featureEnabled = MutableStateFlow(simulationPreferences.isEnabled)
    private val isSending = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    private val conversationFlow = selectedChat.flatMapLatest { chat ->
        if (chat == null) {
            flowOf(emptyList())
        } else {
            simulationRepository.observeConversation(chat.source, chat.chatId)
        }
    }

    val uiState: StateFlow<SimulationUiState> = combine(
        featureEnabled, candidateChats, isLoadingChats, selectedChat, conversationFlow, isSending, statusMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SimulationUiState(
            featureEnabled = values[0] as Boolean,
            candidateChats = values[1] as List<SimulationChatCandidate>,
            isLoadingChats = values[2] as Boolean,
            selectedChat = values[3] as SimulationChatCandidate?,
            conversation = values[4] as List<SimulationMessageEntity>,
            isSending = values[5] as Boolean,
            statusMessage = values[6] as String?,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SimulationUiState(featureEnabled = simulationPreferences.isEnabled),
    )

    /** Единственная точка входа для изменения флага — вызывается напрямую из Switch на экране. */
    fun setFeatureEnabled(enabled: Boolean) {
        simulationPreferences.isEnabled = enabled
        featureEnabled.value = enabled
        if (!enabled) {
            // Выключение фичи сбрасывает текущий выбранный диалог — не оставляем
            // пользователя посреди симуляции, если он осознанно всё выключил.
            selectedChat.value = null
        } else {
            loadCandidateChats()
        }
    }

    fun loadCandidateChats() {
        if (!featureEnabled.value) return
        viewModelScope.launch {
            isLoadingChats.value = true
            candidateChats.value = simulationRepository.getCandidateChats()
            isLoadingChats.value = false
        }
    }

    fun selectChat(chat: SimulationChatCandidate) {
        statusMessage.value = null
        selectedChat.value = chat
    }

    fun closeChat() {
        selectedChat.value = null
        statusMessage.value = null
    }

    fun sendMessage(text: String) {
        val chat = selectedChat.value ?: return
        if (isSending.value) return
        isSending.value = true
        statusMessage.value = null
        viewModelScope.launch {
            when (
                val result = simulationRepository.sendUserTurn(
                    source = chat.source,
                    chatId = chat.chatId,
                    chatDisplayName = chat.displayName,
                    userText = text,
                )
            ) {
                is SimulationSendResult.Success -> Unit // реплики уже пришли через observeConversation
                is SimulationSendResult.Error -> statusMessage.value = result.message
            }
            isSending.value = false
        }
    }

    fun clearConversation() {
        val chat = selectedChat.value ?: return
        viewModelScope.launch {
            simulationRepository.clearConversation(chat.source, chat.chatId)
        }
    }
}

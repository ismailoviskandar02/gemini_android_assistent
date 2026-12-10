package com.example.aiassistant.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.local.entity.ReminderEntity
import com.example.aiassistant.data.repository.ReminderExtractionRepository
import com.example.aiassistant.data.repository.ReminderExtractionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemindersUiState(
    val reminders: List<ReminderEntity> = emptyList(),
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
)

class RemindersViewModel(
    private val reminderExtractionRepository: ReminderExtractionRepository,
) : ViewModel() {

    private val isProcessing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RemindersUiState> = combine(
        reminderExtractionRepository.observeReminders(),
        isProcessing,
        statusMessage,
    ) { reminders, processing, status ->
        RemindersUiState(reminders = reminders, isProcessing = processing, statusMessage = status)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState(),
    )

    fun extract() {
        if (isProcessing.value) return
        isProcessing.value = true
        statusMessage.value = null
        viewModelScope.launch {
            statusMessage.value = when (val result = reminderExtractionRepository.extractReminders()) {
                is ReminderExtractionResult.Success ->
                    "Проверено сообщений: ${result.messageCount}. Новых обещаний найдено: ${result.extractedCount}."
                ReminderExtractionResult.Empty ->
                    "Нет новых сообщений с прошлой проверки."
                is ReminderExtractionResult.Error -> result.message
            }
            isProcessing.value = false
        }
    }

    fun markDone(id: Long) {
        viewModelScope.launch { reminderExtractionRepository.markDone(id) }
    }

    fun markDismissed(id: Long) {
        viewModelScope.launch { reminderExtractionRepository.markDismissed(id) }
    }
}

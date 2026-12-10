package com.example.aiassistant.ui.digest

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.local.DigestPreferences
import com.example.aiassistant.data.local.entity.DigestEntity
import com.example.aiassistant.data.repository.DigestGenerationResult
import com.example.aiassistant.data.repository.DigestRepository
import com.example.aiassistant.worker.DigestScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DigestUiState(
    val history: List<DigestEntity> = emptyList(),
    val isGenerating: Boolean = false,
    val statusMessage: String? = null,
    val scheduledHour: Int,
    val scheduledMinute: Int,
)

class DigestViewModel(
    private val digestRepository: DigestRepository,
    private val digestPreferences: DigestPreferences,
    /** Обязательно applicationContext (см. AppContainer.applicationContext) — не Activity. */
    private val appContext: Context,
) : ViewModel() {

    private val isGenerating = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val schedule = MutableStateFlow(digestPreferences.hour to digestPreferences.minute)

    val uiState: StateFlow<DigestUiState> = combine(
        digestRepository.observeHistory(),
        isGenerating,
        statusMessage,
        schedule,
    ) { history, generating, status, sched ->
        DigestUiState(
            history = history,
            isGenerating = generating,
            statusMessage = status,
            scheduledHour = sched.first,
            scheduledMinute = sched.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DigestUiState(
            scheduledHour = digestPreferences.hour,
            scheduledMinute = digestPreferences.minute,
        ),
    )

    fun generateNow() {
        if (isGenerating.value) return
        isGenerating.value = true
        statusMessage.value = null
        viewModelScope.launch {
            statusMessage.value = when (val result = digestRepository.generateDigest()) {
                is DigestGenerationResult.Success -> "Дайджест сформирован."
                DigestGenerationResult.Empty -> "Новых сообщений с прошлого дайджеста не было."
                is DigestGenerationResult.Error -> result.message
            }
            isGenerating.value = false
        }
    }

    fun updateSchedule(hour: Int, minute: Int) {
        digestPreferences.hour = hour
        digestPreferences.minute = minute
        schedule.value = hour to minute
        DigestScheduler.scheduleDaily(appContext, hour, minute)
        statusMessage.value = "Время дайджеста обновлено: %02d:%02d.".format(hour, minute)
    }
}

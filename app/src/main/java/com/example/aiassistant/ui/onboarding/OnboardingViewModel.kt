package com.example.aiassistant.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.repository.ApiKeyValidationResult
import com.example.aiassistant.data.repository.GeminiRepository
import com.example.aiassistant.data.security.ApiKeyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class OnboardingUiState {
    object Idle : OnboardingUiState()
    object Validating : OnboardingUiState()
    object Success : OnboardingUiState()
    data class Error(val message: String) : OnboardingUiState()
}

class OnboardingViewModel(
    private val geminiRepository: GeminiRepository,
    private val apiKeyManager: ApiKeyManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow<OnboardingUiState>(OnboardingUiState.Idle)
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _apiKeyInput = MutableStateFlow("")
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    fun onApiKeyChanged(value: String) {
        _apiKeyInput.value = value
        // Сбрасываем состояние ошибки при редактировании, чтобы не путать пользователя
        // устаревшим сообщением об ошибке для нового ввода.
        if (_uiState.value is OnboardingUiState.Error) {
            _uiState.value = OnboardingUiState.Idle
        }
    }

    fun onSaveClicked() {
        val key = _apiKeyInput.value.trim()
        if (key.isBlank()) {
            _uiState.value = OnboardingUiState.Error("Введите API-ключ — без него приложение не сможет обращаться к Gemini.")
            return
        }

        viewModelScope.launch {
            _uiState.value = OnboardingUiState.Validating
            when (val result = geminiRepository.validateApiKey(key)) {
                is ApiKeyValidationResult.Valid -> {
                    apiKeyManager.saveKey(key)
                    _uiState.value = OnboardingUiState.Success
                }
                is ApiKeyValidationResult.Invalid -> {
                    _uiState.value = OnboardingUiState.Error(result.message)
                }
            }
        }
    }
}

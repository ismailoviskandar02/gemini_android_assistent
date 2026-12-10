package com.example.aiassistant.ui.tokenusage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.local.dao.FeatureUsageAggregate
import com.example.aiassistant.data.repository.TokenUsageRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TokenUsageUiState(
    val today: Int = 0,
    val thisWeek: Int = 0,
    val thisMonth: Int = 0,
    val allTime: Int = 0,
    val breakdownByFeature: List<FeatureUsageAggregate> = emptyList(),
    val pricingLastVerifiedDate: String = AppConfig.defaultPricing.pricingLastVerifiedDate,
)

class TokenUsageViewModel(
    repository: TokenUsageRepository,
) : ViewModel() {

    val uiState: StateFlow<TokenUsageUiState> = combine(
        repository.observeTotalToday(),
        repository.observeTotalThisWeek(),
        repository.observeTotalThisMonth(),
        repository.observeTotalAllTime(),
        repository.observeBreakdownByFeatureThisMonth(),
    ) { today, week, month, allTime, breakdown ->
        TokenUsageUiState(
            today = today,
            thisWeek = week,
            thisMonth = month,
            allTime = allTime,
            breakdownByFeature = breakdown,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TokenUsageUiState(),
    )
}

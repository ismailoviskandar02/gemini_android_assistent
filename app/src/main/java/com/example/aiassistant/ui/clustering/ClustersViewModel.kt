package com.example.aiassistant.ui.clustering

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.local.entity.ChatClusterEntity
import com.example.aiassistant.data.repository.ClusteringRepository
import com.example.aiassistant.data.repository.ClusteringResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ClusterGroup(
    val clusterId: Int,
    val label: String,
    val chats: List<ChatClusterEntity>,
)

data class ClustersUiState(
    val groups: List<ClusterGroup> = emptyList(),
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
)

class ClustersViewModel(
    private val clusteringRepository: ClusteringRepository,
) : ViewModel() {

    private val isProcessing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ClustersUiState> = combine(
        clusteringRepository.observeClusters(),
        isProcessing,
        statusMessage,
    ) { entities, processing, status ->
        val groups = entities
            .groupBy { it.clusterId }
            .map { (clusterId, chats) ->
                ClusterGroup(
                    clusterId = clusterId,
                    label = chats.first().clusterLabel,
                    chats = chats.sortedByDescending { it.updatedAtMillis },
                )
            }
            .sortedByDescending { it.chats.size }
        ClustersUiState(groups = groups, isProcessing = processing, statusMessage = status)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClustersUiState(),
    )

    fun recompute() {
        if (isProcessing.value) return
        isProcessing.value = true
        statusMessage.value = null
        viewModelScope.launch {
            statusMessage.value = when (val result = clusteringRepository.recomputeClusters()) {
                is ClusteringResult.Success -> {
                    val skippedNote = if (result.skipped > 0) " (пропущено чатов: ${result.skipped})" else ""
                    "Готово: ${result.chatCount} чатов, ${result.clusterCount} групп$skippedNote."
                }
                ClusteringResult.Empty -> "Нет ни одного синхронизированного сообщения — сначала подключите источник."
                is ClusteringResult.Error -> result.message
            }
            isProcessing.value = false
        }
    }
}

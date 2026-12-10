package com.example.aiassistant.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.repository.IndexingResult
import com.example.aiassistant.data.repository.SearchHit
import com.example.aiassistant.data.repository.SearchResult
import com.example.aiassistant.data.repository.SemanticSearchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val hits: List<SearchHit> = emptyList(),
    val isSearching: Boolean = false,
    val isIndexing: Boolean = false,
    val indexedCount: Int = 0,
    val pendingCount: Int = 0,
    val statusMessage: String? = null,
    val hasSearched: Boolean = false,
)

class SearchViewModel(
    private val semanticSearchRepository: SemanticSearchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        refreshIndexStatus()
    }

    private fun refreshIndexStatus() {
        viewModelScope.launch {
            val (indexed, pending) = semanticSearchRepository.getIndexStatus()
            _uiState.value = _uiState.value.copy(indexedCount = indexed, pendingCount = pending)
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.value = _uiState.value.copy(query = newQuery)
    }

    fun search() {
        val query = _uiState.value.query
        if (query.isBlank() || _uiState.value.isSearching) return
        _uiState.value = _uiState.value.copy(isSearching = true, statusMessage = null)
        viewModelScope.launch {
            when (val result = semanticSearchRepository.search(query)) {
                is SearchResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        hits = result.hits,
                        isSearching = false,
                        hasSearched = true,
                        statusMessage = if (result.hits.isEmpty()) {
                            "Ничего похожего по смыслу не найдено. Если сообщений мало проиндексировано — сначала нажмите «Индексировать»."
                        } else null,
                    )
                }
                is SearchResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isSearching = false,
                        hasSearched = true,
                        statusMessage = result.message,
                    )
                }
            }
        }
    }

    fun indexPending() {
        if (_uiState.value.isIndexing) return
        _uiState.value = _uiState.value.copy(isIndexing = true, statusMessage = null)
        viewModelScope.launch {
            val message = when (val result = semanticSearchRepository.indexPendingMessages()) {
                is IndexingResult.Success -> {
                    val skippedNote = if (result.skipped > 0) " (пропущено: ${result.skipped})" else ""
                    val remainingNote = if (result.remainingPending > 0) {
                        " Осталось не проиндексировано: ${result.remainingPending} — нажмите ещё раз."
                    } else {
                        " Все сообщения проиндексированы."
                    }
                    "Проиндексировано: ${result.indexedCount}$skippedNote.$remainingNote"
                }
                IndexingResult.Empty -> "Все сообщения уже проиндексированы."
                is IndexingResult.Error -> result.message
            }
            _uiState.value = _uiState.value.copy(isIndexing = false, statusMessage = message)
            refreshIndexStatus()
        }
    }
}

package com.example.aiassistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiassistant.data.local.entity.MessageEntity
import com.example.aiassistant.data.repository.MessageRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    messageRepository: MessageRepository,
) : ViewModel() {

    val recentMessages: StateFlow<List<MessageEntity>> = messageRepository.observeRecentAll(limit = 30)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )
}

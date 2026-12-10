package com.example.aiassistant.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.repository.SearchHit
import kotlin.math.roundToInt

/**
 * Экран "Поиск" (Этап 6): семантический поиск по смыслу, а не по ключевым
 * словам — запрос и сообщения эмбеддятся одной моделью с разными task type
 * (см. SemanticSearchRepository), релевантность считается косинусным сходством.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Семантический поиск", style = MaterialTheme.typography.titleLarge)
        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = "Ищет по смыслу, а не по точному совпадению слов — например, запрос " +
                "«договорились созвониться» найдёт сообщение «давай созвонимся завтра», даже " +
                "без общих слов.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = "Проиндексировано: ${uiState.indexedCount}, ожидают индексации: ${uiState.pendingCount}",
            style = MaterialTheme.typography.labelSmall,
        )
        OutlinedButton(
            modifier = Modifier.padding(top = 8.dp),
            enabled = !uiState.isIndexing,
            onClick = { viewModel.indexPending() },
        ) {
            Text(if (uiState.isIndexing) "Индексация..." else "Индексировать новые сообщения")
        }

        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            label = { Text("Что ищем") },
            singleLine = true,
        )

        Row(modifier = Modifier.padding(top = 12.dp)) {
            Button(enabled = !uiState.isSearching, onClick = { viewModel.search() }) {
                Text(if (uiState.isSearching) "Ищем..." else "Искать")
            }
        }

        uiState.statusMessage?.let {
            Text(modifier = Modifier.padding(top = 12.dp), text = it, style = MaterialTheme.typography.bodyMedium)
        }

        if (uiState.hits.isNotEmpty()) {
            Text(
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                text = "Результаты",
                style = MaterialTheme.typography.titleMedium,
            )
            uiState.hits.forEach { hit ->
                SearchHitCard(hit)
            }
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun SearchHitCard(hit: SearchHit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "[${hit.message.source}] ${hit.message.senderDisplayName}",
                style = MaterialTheme.typography.titleMedium,
            )
            hit.message.subject?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.labelMedium)
            }
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = hit.message.text.take(200),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                modifier = Modifier.padding(top = 6.dp),
                text = "Похожесть: ${(hit.similarity * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

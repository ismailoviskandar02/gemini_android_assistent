package com.example.aiassistant.ui.clustering

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.local.entity.ChatClusterEntity

/**
 * Экран "Кластеры" (Этап 5): группы чатов, автоматически собранные по смыслу
 * через эмбеддинги, а не по жёстким категориям. Пересчитывается вручную кнопкой —
 * фоновый автозапуск (по аналогии с дайджестом) осознанно не делается на MVP,
 * т.к. кластеризация всех чатов имеет смысл гонять реже, чем раз в день, и
 * пользователю полезнее видеть свежесть группы, а не удивляться скрытому фоновому
 * списанию эмбеддингов.
 */
@Composable
fun ClustersScreen(
    viewModel: ClustersViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Кластеры чатов", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = "Gemini группирует чаты по смыслу переписки (эмбеддинги), а не по " +
                "жёстко заданным категориям — группы и их названия могут меняться от прогона к прогону.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Button(
            modifier = Modifier.padding(top = 16.dp),
            enabled = !uiState.isProcessing,
            onClick = { viewModel.recompute() },
        ) {
            Text(if (uiState.isProcessing) "Считаем..." else "Пересчитать кластеры")
        }

        uiState.statusMessage?.let {
            Text(modifier = Modifier.padding(top = 12.dp), text = it, style = MaterialTheme.typography.bodyMedium)
        }

        if (uiState.groups.isEmpty()) {
            Text(
                modifier = Modifier.padding(top = 24.dp),
                text = "Кластеров пока нет. Нажмите «Пересчитать кластеры» после того, как появятся " +
                    "синхронизированные сообщения хотя бы из одного источника.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            uiState.groups.forEach { group ->
                ClusterCard(label = group.label, chats = group.chats)
            }
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun ClusterCard(label: String, chats: List<ChatClusterEntity>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                modifier = Modifier.padding(top = 2.dp),
                text = "Чатов: ${chats.size}",
                style = MaterialTheme.typography.labelSmall,
            )
            chats.forEach { chat ->
                Text(
                    modifier = Modifier.padding(top = 6.dp),
                    text = "[${chat.source}] ${chat.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

package com.example.aiassistant.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.local.entity.MessageEntity

/**
 * Главный экран: список последних синхронизированных сообщений из всех источников
 * (Gmail, Telegram, SMS) — все пишут в одну таблицу `messages`, поэтому лента
 * источнико-агностична и не менялась при добавлении Telegram (Этап 4) и SMS (Этап 8).
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit,
    onOpenTokenUsage: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenDigest: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenClusters: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSms: () -> Unit,
    onOpenSimulation: () -> Unit,
) {
    val messages by viewModel.recentMessages.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("AI Assistant", style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier
                .padding(top = 12.dp, bottom = 16.dp)
                .horizontalScroll(rememberScrollState()),
        ) {
            OutlinedButton(onClick = onOpenSources) { Text("Источники") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenTelegram) { Text("Telegram") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenSms) { Text("SMS") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenDigest) { Text("Дайджест") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenClusters) { Text("Кластеры") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenSearch) { Text("Поиск") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenReminders) { Text("Напоминания") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenSimulation) { Text("Симуляция") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenTokenUsage) { Text("Токены") }
            OutlinedButton(modifier = Modifier.padding(start = 8.dp), onClick = onOpenSettings) { Text("API-ключ") }
        }

        if (messages.isEmpty()) {
            Text(
                text = "Пока нет сообщений. Подключите Gmail («Источники»), Telegram или " +
                    "предоставьте доступ к SMS, затем нажмите «Синхронизировать сейчас».",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(messages, key = { it.id }) { message ->
                    MessageRow(message)
                }
            }
        }
    }
}

@Composable
private fun MessageRow(message: MessageEntity) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = message.subject?.takeIf { it.isNotBlank() } ?: message.senderDisplayName,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = message.senderDisplayName,
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = message.text.take(160),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

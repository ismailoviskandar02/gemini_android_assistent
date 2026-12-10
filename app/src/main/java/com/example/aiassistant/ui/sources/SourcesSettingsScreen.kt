package com.example.aiassistant.ui.sources

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aiassistant.config.AppConfig
import com.example.aiassistant.data.gmail.GmailAuthManager
import com.example.aiassistant.data.gmail.GmailSourceAdapter
import com.example.aiassistant.data.repository.MessageRepository
import kotlinx.coroutines.launch

@Composable
fun SourcesSettingsScreen(
    gmailAuthManager: GmailAuthManager,
    gmailSourceAdapter: GmailSourceAdapter,
    messageRepository: MessageRepository,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isConnected by remember { mutableStateOf(gmailAuthManager.isConnected()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val handled = gmailAuthManager.handleSignInResult(result.data)
        handled.onSuccess {
            isConnected = true
            statusMessage = "Gmail подключён (${it.email})."
        }.onFailure { error ->
            statusMessage = error.message ?: "Не удалось подключить Gmail."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("Источники", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 16.dp),
            text = "Gmail: ${if (isConnected) "подключён" else "не подключён"}",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "Доступ только на чтение (gmail.readonly). Приложение никогда не " +
                "отправляет и не удаляет письма от вашего имени.",
            style = MaterialTheme.typography.bodyMedium,
        )

        if (!isConnected) {
            Button(
                modifier = Modifier.padding(top = 12.dp),
                onClick = { signInLauncher.launch(gmailAuthManager.signInIntent()) },
            ) {
                Text("Подключить Gmail")
            }
        } else {
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                enabled = !isSyncing,
                onClick = {
                    isSyncing = true
                    statusMessage = null
                    scope.launch {
                        val result = gmailSourceAdapter.fetchRecentMessages(AppConfig.GMAIL_SYNC_MAX_RESULTS)
                        result.onSuccess { messages ->
                            messageRepository.upsertFromSource(messages)
                            statusMessage = "Синхронизировано писем: ${messages.size}."
                        }.onFailure { error ->
                            statusMessage = error.message ?: "Ошибка синхронизации Gmail."
                        }
                        isSyncing = false
                    }
                },
            ) {
                Text(if (isSyncing) "Синхронизация..." else "Синхронизировать сейчас")
            }

            OutlinedButton(
                modifier = Modifier.padding(top = 8.dp),
                onClick = {
                    scope.launch {
                        gmailAuthManager.signOut()
                        isConnected = false
                        statusMessage = "Gmail отключён."
                    }
                },
            ) {
                Text("Отключить Gmail")
            }
        }

        statusMessage?.let {
            Text(modifier = Modifier.padding(top = 12.dp), text = it, style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

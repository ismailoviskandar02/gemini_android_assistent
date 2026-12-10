package com.example.aiassistant.ui.sms

import android.Manifest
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
import com.example.aiassistant.data.repository.MessageRepository
import com.example.aiassistant.data.sms.SmsSourceAdapter
import kotlinx.coroutines.launch

/**
 * Экран «SMS» (Этап 8) — последний источник сообщений. В отличие от Gmail/Telegram
 * тут нет отдельного шага входа/авторизации: единственное, что нужно, — разрешение
 * READ_SMS, запрашиваемое стандартным Android-диалогом.
 */
@Composable
fun SmsSettingsScreen(
    smsSourceAdapter: SmsSourceAdapter,
    messageRepository: MessageRepository,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var hasPermission by remember { mutableStateOf(smsSourceAdapter.hasReadSmsPermission()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isSyncing by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        statusMessage = if (granted) {
            "Доступ к SMS предоставлен."
        } else {
            "Без разрешения READ_SMS синхронизация SMS невозможна."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("SMS", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 16.dp),
            text = "Доступ: ${if (hasPermission) "разрешён" else "не предоставлен"}",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "Читаются только входящие SMS (папка «Входящие»), только для " +
                "локальной обработки на устройстве. Имя отправителя показывается как " +
                "номер телефона — приложение не запрашивает доступ к контактам.",
            style = MaterialTheme.typography.bodyMedium,
        )

        if (!hasPermission) {
            Button(
                modifier = Modifier.padding(top = 12.dp),
                onClick = { permissionLauncher.launch(Manifest.permission.READ_SMS) },
            ) {
                Text("Предоставить доступ к SMS")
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
                        val result = smsSourceAdapter.fetchRecentMessages(AppConfig.SMS_SYNC_MAX_RESULTS)
                        result.onSuccess { messages ->
                            messageRepository.upsertFromSource(messages)
                            statusMessage = "Синхронизировано SMS: ${messages.size}."
                        }.onFailure { error ->
                            statusMessage = error.message ?: "Ошибка синхронизации SMS."
                        }
                        isSyncing = false
                    }
                },
            ) {
                Text(if (isSyncing) "Синхронизация..." else "Синхронизировать сейчас")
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

package com.example.aiassistant.ui.digest

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.local.entity.DigestEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран дайджеста (Этап 3): история сгенерированных дайджестов, ручной запуск
 * ("Сформировать сейчас") и настройка времени ежедневного автоматического запуска.
 */
@Composable
fun DigestScreen(
    viewModel: DigestViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showTimeDialog by remember { mutableStateOf(false) }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { /* если отказали — дайджест просто не будет показывать уведомление, экран это переживёт */ }
        LaunchedEffect(Unit) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Дайджест дня", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = "Каждый день в %02d:%02d Gemini собирает краткую сводку новых сообщений " +
                "со всех подключённых источников.".format(uiState.scheduledHour, uiState.scheduledMinute),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = "Точное время может немного плавать (Android экономит батарею и не всегда " +
                "будит приложение секунда в секунду) — это нормально.",
            style = MaterialTheme.typography.labelSmall,
        )

        Row(modifier = Modifier.padding(top = 16.dp)) {
            Button(enabled = !uiState.isGenerating, onClick = { viewModel.generateNow() }) {
                Text(if (uiState.isGenerating) "Формирование..." else "Сформировать сейчас")
            }
            OutlinedButton(
                modifier = Modifier.padding(start = 8.dp),
                onClick = { showTimeDialog = true },
            ) {
                Text("Изменить время")
            }
        }

        uiState.statusMessage?.let {
            Text(modifier = Modifier.padding(top = 12.dp), text = it, style = MaterialTheme.typography.bodyMedium)
        }

        Text(
            modifier = Modifier.padding(top = 28.dp, bottom = 8.dp),
            text = "История",
            style = MaterialTheme.typography.titleMedium,
        )

        if (uiState.history.isEmpty()) {
            Text(
                text = "Дайджестов пока нет. Они появятся здесь после первого автоматического " +
                    "запуска или после нажатия «Сформировать сейчас».",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            uiState.history.forEach { digest ->
                DigestCard(digest)
            }
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }

    if (showTimeDialog) {
        DigestTimePickerDialog(
            initialHour = uiState.scheduledHour,
            initialMinute = uiState.scheduledMinute,
            onDismiss = { showTimeDialog = false },
            onConfirm = { hour, minute ->
                viewModel.updateSchedule(hour, minute)
                showTimeDialog = false
            },
        )
    }
}

@Composable
private fun DigestCard(digest: DigestEntity) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = formatDigestTimestamp(digest.generatedAtMillis), style = MaterialTheme.typography.labelMedium)
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = digest.summaryText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                modifier = Modifier.padding(top = 6.dp),
                text = "Сообщений учтено: ${digest.messageCount}",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DigestTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true,
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.large) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Время дайджеста", style = MaterialTheme.typography.titleMedium)
                TimePicker(modifier = Modifier.padding(top = 16.dp), state = timePickerState)
                Row(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .align(Alignment.End),
                ) {
                    TextButton(onClick = onDismiss) { Text("Отмена") }
                    TextButton(
                        onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                    ) { Text("Сохранить") }
                }
            }
        }
    }
}

private fun formatDigestTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("d MMMM, HH:mm", Locale("ru"))
    return formatter.format(Date(millis))
}

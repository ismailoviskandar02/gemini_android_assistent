package com.example.aiassistant.ui.reminders

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.local.entity.ReminderEntity
import com.example.aiassistant.data.local.entity.ReminderParty
import com.example.aiassistant.data.local.entity.ReminderStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран "Напоминания" (Этап 7): обещания/договорённости, найденные Gemini в новой
 * переписке ("пришлю завтра", "перезвоню в четверг"). Проверка запускается вручную
 * кнопкой — по тому же принципу, что и кластеры/поиск (Этапы 5-6): фича, которая
 * тратит вызов Gemini на весь объём новых сообщений, не должна тихо срабатывать в
 * фоне без ведома пользователя на MVP.
 */
@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pending = uiState.reminders.filter { it.status == ReminderStatus.PENDING }
    val resolved = uiState.reminders.filter { it.status != ReminderStatus.PENDING }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("Напоминания", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = "Gemini ищет в новой переписке конкретные обещания и договорённости " +
                "(и ваши, и собеседников) — сроки показываются только там, где они явно названы.",
            style = MaterialTheme.typography.bodyMedium,
        )

        Button(
            modifier = Modifier.padding(top = 16.dp),
            enabled = !uiState.isProcessing,
            onClick = { viewModel.extract() },
        ) {
            Text(if (uiState.isProcessing) "Проверяем..." else "Проверить новые обещания")
        }

        uiState.statusMessage?.let {
            Text(modifier = Modifier.padding(top = 12.dp), text = it, style = MaterialTheme.typography.bodyMedium)
        }

        if (pending.isEmpty()) {
            Text(
                modifier = Modifier.padding(top = 24.dp),
                text = "Активных напоминаний нет. Нажмите «Проверить новые обещания» после " +
                    "того, как появятся новые синхронизированные сообщения.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Text(
                modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
                text = "Активные (${pending.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            pending.forEach { reminder ->
                ReminderCard(
                    reminder = reminder,
                    onMarkDone = { viewModel.markDone(reminder.id) },
                    onMarkDismissed = { viewModel.markDismissed(reminder.id) },
                )
            }
        }

        if (resolved.isNotEmpty()) {
            Text(
                modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
                text = "Закрытые (${resolved.size})",
                style = MaterialTheme.typography.titleMedium,
            )
            resolved.forEach { reminder -> ReminderCard(reminder = reminder, onMarkDone = null, onMarkDismissed = null) }
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun ReminderCard(
    reminder: ReminderEntity,
    onMarkDone: (() -> Unit)?,
    onMarkDismissed: (() -> Unit)?,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = reminder.promiseText, style = MaterialTheme.typography.titleMedium)

            val whoLabel = when (reminder.whoPromised) {
                ReminderParty.USER -> "Обещал(а) пользователь"
                ReminderParty.OTHER -> "Обещал(а) собеседник"
                else -> "Кто обещал — не определено"
            }
            Text(
                modifier = Modifier.padding(top = 4.dp),
                text = "[${reminder.source}] ${reminder.chatDisplayName} · $whoLabel",
                style = MaterialTheme.typography.labelSmall,
            )

            reminder.dueAtMillis?.let { due ->
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = "Срок: ${formatReminderDueDate(due)}",
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            if (reminder.status != ReminderStatus.PENDING) {
                val statusLabel = if (reminder.status == ReminderStatus.DONE) "Выполнено" else "Отклонено"
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            if (onMarkDone != null && onMarkDismissed != null) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onMarkDone) { Text("Выполнено") }
                    TextButton(onClick = onMarkDismissed) { Text("Неактуально") }
                }
            }
        }
    }
}

private fun formatReminderDueDate(millis: Long): String {
    val formatter = SimpleDateFormat("d MMMM", Locale("ru"))
    return formatter.format(Date(millis))
}

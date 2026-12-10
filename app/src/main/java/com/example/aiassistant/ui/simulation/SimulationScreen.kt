package com.example.aiassistant.ui.simulation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.local.entity.SimulationMessageEntity
import com.example.aiassistant.data.local.entity.SimulationRole
import com.example.aiassistant.data.repository.SimulationChatCandidate

/**
 * Экран "Симуляция собеседника" (Этап 9, prompt.md раздел 1, п.4).
 *
 * Три состояния в одном экране (без отдельных nav-маршрутов, чтобы не тащить
 * source/chatId аргументами навигации): флаг выключен → показать объяснение и
 * переключатель; флаг включён и диалог не выбран → список чатов-кандидатов;
 * диалог выбран → чат с ПОСТОЯННЫМ баннером "это симуляция" сверху и такой же
 * подписью у каждой сгенерированной реплики.
 */
@Composable
fun SimulationScreen(
    viewModel: SimulationViewModel,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Симуляция собеседника", style = MaterialTheme.typography.titleLarge)

        when {
            !uiState.featureEnabled -> DisabledContent(
                onEnable = { viewModel.setFeatureEnabled(true) },
                onBack = onBack,
            )
            uiState.selectedChat == null -> PickerContent(
                uiState = uiState,
                onDisable = { viewModel.setFeatureEnabled(false) },
                onRefresh = { viewModel.loadCandidateChats() },
                onSelect = { viewModel.selectChat(it) },
                onBack = onBack,
            )
            else -> ChatContent(
                chat = uiState.selectedChat!!,
                conversation = uiState.conversation,
                isSending = uiState.isSending,
                statusMessage = uiState.statusMessage,
                onSend = { viewModel.sendMessage(it) },
                onClear = { viewModel.clearConversation() },
                onClose = { viewModel.closeChat() },
            )
        }
    }
}

@Composable
private fun DisabledContent(onEnable: () -> Unit, onBack: () -> Unit) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = "Эта функция выключена по умолчанию. Она позволяет вести ЧЕРНОВУЮ, " +
                "приватную имитацию переписки с конкретным контактом на основе манеры его " +
                "прошлых сообщений — только для вас, ничего никуда не отправляется настоящему " +
                "человеку и не может быть отправлено (в приложении вообще нет функции отправки " +
                "сообщений — все источники подключены только на чтение).",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = "Используйте её осознанно — сгенерированные ответы не являются словами " +
                "реального человека, даже если стилистически похожи.",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.padding(top = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Включить функцию симуляции", style = MaterialTheme.typography.bodyLarge)
            Switch(
                modifier = Modifier.padding(start = 12.dp),
                checked = false,
                onCheckedChange = { if (it) onEnable() },
            )
        }
        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun PickerContent(
    uiState: SimulationUiState,
    onDisable: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (SimulationChatCandidate) -> Unit,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Функция включена", style = MaterialTheme.typography.bodyMedium)
        Switch(checked = true, onCheckedChange = { if (!it) onDisable() })
    }

    Button(modifier = Modifier.padding(top = 12.dp), onClick = onRefresh) {
        Text(if (uiState.isLoadingChats) "Загрузка..." else "Обновить список чатов")
    }

    if (uiState.candidateChats.isEmpty() && !uiState.isLoadingChats) {
        Text(
            modifier = Modifier.padding(top = 20.dp),
            text = "Нет синхронизированных чатов для выбора. Подключите и синхронизируйте " +
                "источники на главном экране, затем нажмите «Обновить список чатов».",
            style = MaterialTheme.typography.bodyMedium,
        )
    } else {
        LazyColumn(modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) {
            items(uiState.candidateChats, key = { it.source + it.chatId }) { chat ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        Text(chat.displayName, style = MaterialTheme.typography.titleMedium)
                        Text("[${chat.source}]", style = MaterialTheme.typography.labelSmall)
                        TextButton(
                            modifier = Modifier.padding(top = 4.dp),
                            onClick = { onSelect(chat) },
                        ) { Text("Начать симуляцию") }
                    }
                }
            }
        }
    }

    OutlinedButton(modifier = Modifier.padding(top = 16.dp), onClick = onBack) {
        Text("Назад")
    }
}

@Composable
private fun ColumnScope.ChatContent(
    chat: SimulationChatCandidate,
    conversation: List<SimulationMessageEntity>,
    isSending: Boolean,
    statusMessage: String?,
    onSend: (String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    var inputText by remember(chat) { mutableStateOf("") }

    // Постоянный, невозможный не заметить баннер — требование ТЗ "строго с
    // визуальной маркировкой 'это симуляция'". Не одноразовый диалог, а
    // элемент, видимый на экране всё время, пока идёт симуляция.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(12.dp),
    ) {
        Text(
            text = "⚠ ЭТО СИМУЛЯЦИЯ. \"${chat.displayName}\" здесь — не настоящий человек, " +
                "это текст, сгенерированный ИИ в стиле этого контакта. Ничего не отправляется.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    LazyColumn(
        modifier = Modifier
            .padding(top = 12.dp)
            .weight(1f, fill = true)
            .fillMaxWidth(),
    ) {
        items(conversation, key = { it.id }) { turn -> SimulationTurnRow(turn) }
    }

    statusMessage?.let {
        Text(modifier = Modifier.padding(top = 8.dp), text = it, style = MaterialTheme.typography.bodyMedium)
    }

    Row(
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            modifier = Modifier.weight(1f),
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Ваша реплика") },
        )
        Button(
            modifier = Modifier.padding(start = 8.dp),
            enabled = !isSending && inputText.isNotBlank(),
            onClick = {
                onSend(inputText)
                inputText = ""
            },
        ) { Text(if (isSending) "..." else "Отправить") }
    }

    Row(modifier = Modifier.padding(top = 12.dp)) {
        TextButton(onClick = onClear) { Text("Очистить диалог") }
        TextButton(onClick = onClose) { Text("Закрыть симуляцию") }
    }
}

@Composable
private fun SimulationTurnRow(turn: SimulationMessageEntity) {
    val isUser = turn.role == SimulationRole.USER
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (isUser) "Вы" else "${turn.chatDisplayName} (симуляция)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                modifier = Modifier.padding(top = 2.dp),
                text = turn.text,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

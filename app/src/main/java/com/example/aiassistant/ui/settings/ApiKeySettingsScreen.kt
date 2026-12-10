package com.example.aiassistant.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aiassistant.data.security.ApiKeyManager

/**
 * Экран настроек API-ключа: показывает замаскированную версию текущего ключа,
 * позволяет заменить (со сбросом старого) или полностью удалить.
 *
 * Примечание: полноценная повторная онлайн-валидация нового ключа перед заменой
 * переиспользует OnboardingViewModel.onSaveClicked-подобную логику — для Этапа 1
 * этот экран делает то же самое напрямую через ApiKeyManager без повторного вызова
 * сети (упрощение, чтобы не дублировать вызов validate из двух мест; в будущем
 * стоит вынести общий use case SaveAndValidateApiKeyUseCase).
 */
@Composable
fun ApiKeySettingsScreen(
    apiKeyManager: ApiKeyManager,
    onBack: () -> Unit,
) {
    var maskedKey by remember { mutableStateOf(apiKeyManager.getMaskedKey()) }
    var newKeyInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("API-ключ Gemini", style = MaterialTheme.typography.titleLarge)

        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = "Текущий ключ: ${maskedKey ?: "не задан"}",
            style = MaterialTheme.typography.bodyMedium,
        )

        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            value = newKeyInput,
            onValueChange = { newKeyInput = it },
            label = { Text("Новый ключ") },
            singleLine = true,
        )

        Row(modifier = Modifier.padding(top = 12.dp)) {
            Button(
                onClick = {
                    if (newKeyInput.isNotBlank()) {
                        // Полная замена: старое значение перезаписывается атомарно.
                        apiKeyManager.saveKey(newKeyInput)
                        maskedKey = apiKeyManager.getMaskedKey()
                        newKeyInput = ""
                    }
                },
            ) {
                Text("Сохранить новый ключ")
            }

            OutlinedButton(
                modifier = Modifier.padding(start = 8.dp),
                onClick = { showDeleteConfirm = true },
            ) {
                Text("Удалить ключ")
            }
        }

        OutlinedButton(
            modifier = Modifier.padding(top = 24.dp),
            onClick = onBack,
        ) {
            Text("Назад")
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Удалить ключ?") },
            text = { Text("Без ключа приложение не сможет обращаться к Gemini, пока вы не зададите новый.") },
            confirmButton = {
                Button(onClick = {
                    apiKeyManager.clearKey()
                    maskedKey = null
                    showDeleteConfirm = false
                }) { Text("Удалить") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) { Text("Отмена") }
            },
        )
    }
}

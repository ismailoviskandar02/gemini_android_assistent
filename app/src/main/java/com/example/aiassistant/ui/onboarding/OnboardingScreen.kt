package com.example.aiassistant.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Экран первого запуска: объясняет, зачем нужен собственный Gemini API-ключ
 * (приложение работает напрямую с Google, без стороннего backend — ключ
 * пользователя нужен для оплаты его же собственного использования Gemini),
 * даёт ссылку куда его получить, принимает ввод и валидирует тестовым вызовом.
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onOnboardingComplete: () -> Unit,
    onOpenGetKeyLink: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val apiKeyInput by viewModel.apiKeyInput.collectAsStateWithLifecycle()

    if (uiState is OnboardingUiState.Success) {
        onOnboardingComplete()
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Подключите свой Gemini API-ключ",
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            text = "Приложение обращается к Gemini напрямую с вашего устройства, " +
                "используя ваш собственный бесплатный/платный ключ. Мы не храним и " +
                "не видим ваши данные и не берём с вас плату за использование ИИ — " +
                "вы платите (или используете бесплатную квоту) напрямую Google.",
            style = MaterialTheme.typography.bodyMedium,
        )

        TextButton(onClick = onOpenGetKeyLink) {
            Text("Где взять ключ? (Google AI Studio)")
        }

        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            value = apiKeyInput,
            onValueChange = viewModel::onApiKeyChanged,
            label = { Text("Gemini API-ключ") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )

        when (val state = uiState) {
            is OnboardingUiState.Error -> {
                Text(
                    modifier = Modifier.padding(top = 8.dp),
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            else -> Unit
        }

        Button(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            enabled = uiState !is OnboardingUiState.Validating,
            onClick = viewModel::onSaveClicked,
        ) {
            if (uiState is OnboardingUiState.Validating) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp).then(Modifier),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Text("Проверяем ключ...")
            } else {
                Text("Сохранить и продолжить")
            }
        }
    }
}

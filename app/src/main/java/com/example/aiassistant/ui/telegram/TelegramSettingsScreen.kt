package com.example.aiassistant.ui.telegram

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiassistant.data.telegram.TelegramAuthState

@Composable
fun TelegramSettingsScreen(
    viewModel: TelegramSettingsViewModel,
    onBack: () -> Unit,
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Text("Telegram", style = MaterialTheme.typography.titleLarge)

        // Предупреждение показывается постоянно, независимо от состояния —
        // это требование к UI, а не одноразовый диалог, который можно закрыть
        // и забыть (см. п.3 функциональных требований проекта).
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Text(
                modifier = Modifier.padding(12.dp),
                text = "Это неофициальный клиентский путь (TDLib, полный MTProto-доступ " +
                    "к аккаунту), а не Bot API. Telegram может расценить подозрительную " +
                    "активность как повод для ограничения или блокировки аккаунта. " +
                    "Используйте на свой риск, только со своим личным аккаунтом.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }

        when (val state = authState) {
            TelegramAuthState.Idle, TelegramAuthState.Connecting -> {
                CircularProgressIndicator()
                Text(modifier = Modifier.padding(top = 8.dp), text = "Подключение к Telegram...")
            }

            TelegramAuthState.CredentialsRequired -> CredentialsForm(onSubmit = viewModel::submitCredentials)

            TelegramAuthState.WaitPhoneNumber -> PhoneNumberForm(onSubmit = viewModel::submitPhoneNumber)

            TelegramAuthState.WaitCode -> CodeForm(onSubmit = viewModel::submitCode)

            is TelegramAuthState.WaitPassword -> PasswordForm(
                hint = state.passwordHint,
                onSubmit = viewModel::submitPassword,
            )

            TelegramAuthState.Ready -> ReadyContent(
                isSyncing = isSyncing,
                onSyncNow = viewModel::syncNow,
                onLogOut = viewModel::logOut,
            )

            TelegramAuthState.LoggingOut -> Text("Выход из аккаунта...")

            TelegramAuthState.Closed -> {
                Text("Сессия закрыта.")
                Button(modifier = Modifier.padding(top = 8.dp), onClick = { viewModel.authManager.start() }) {
                    Text("Подключить заново")
                }
            }

            is TelegramAuthState.Error -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(modifier = Modifier.padding(top = 8.dp), onClick = { viewModel.authManager.start() }) {
                    Text("Повторить")
                }
            }
        }

        statusMessage?.let {
            Text(
                modifier = Modifier.padding(top = 12.dp),
                text = it,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        OutlinedButton(modifier = Modifier.padding(top = 24.dp), onClick = onBack) {
            Text("Назад")
        }
    }
}

@Composable
private fun CredentialsForm(onSubmit: (apiId: String, apiHash: String) -> Unit) {
    var apiId by remember { mutableStateOf("") }
    var apiHash by remember { mutableStateOf("") }

    Text(
        text = "Для входа через TDLib приложению нужны собственные api_id и " +
            "api_hash — бесплатно регистрируются на my.telegram.org/apps " +
            "(войдите под своим номером телефона, создайте любое приложение).",
        style = MaterialTheme.typography.bodyMedium,
    )

    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        value = apiId,
        onValueChange = { apiId = it },
        label = { Text("api_id") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        value = apiHash,
        onValueChange = { apiHash = it },
        label = { Text("api_hash") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
    )
    Button(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        onClick = { onSubmit(apiId, apiHash) },
    ) {
        Text("Сохранить и продолжить")
    }
}

@Composable
private fun PhoneNumberForm(onSubmit: (String) -> Unit) {
    var phone by remember { mutableStateOf("") }

    Text("Введите номер телефона в международном формате (например, +79991234567).")
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        value = phone,
        onValueChange = { phone = it },
        label = { Text("Номер телефона") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
    )
    Button(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), onClick = { onSubmit(phone) }) {
        Text("Отправить код")
    }
}

@Composable
private fun CodeForm(onSubmit: (String) -> Unit) {
    var code by remember { mutableStateOf("") }

    Text("Введите код, полученный в Telegram или по SMS.")
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        value = code,
        onValueChange = { code = it },
        label = { Text("Код подтверждения") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    Button(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), onClick = { onSubmit(code) }) {
        Text("Подтвердить")
    }
}

@Composable
private fun PasswordForm(hint: String, onSubmit: (String) -> Unit) {
    var password by remember { mutableStateOf("") }

    Text(
        text = "Включена двухфакторная аутентификация." +
            if (hint.isNotBlank()) " Подсказка: $hint" else "",
    )
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        value = password,
        onValueChange = { password = it },
        label = { Text("Пароль облачного пароля (2FA)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    Button(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), onClick = { onSubmit(password) }) {
        Text("Подтвердить")
    }
}

@Composable
private fun ReadyContent(
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onLogOut: () -> Unit,
) {
    Text("Telegram подключён.", style = MaterialTheme.typography.bodyLarge)

    Button(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        enabled = !isSyncing,
        onClick = onSyncNow,
    ) {
        Text(if (isSyncing) "Синхронизация..." else "Синхронизировать сейчас")
    }

    TextButton(modifier = Modifier.padding(top = 8.dp), onClick = onLogOut) {
        Text("Выйти из Telegram")
    }
}

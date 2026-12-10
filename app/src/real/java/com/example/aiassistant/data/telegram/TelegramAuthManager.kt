package com.example.aiassistant.data.telegram

import android.content.Context
import com.example.aiassistant.config.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import kotlin.coroutines.resume

/**
 * Обёртка над TDLib `Client` — единственное место в проекте, которое напрямую
 * трогает JNI-биндинги TDLib. См. ARCHITECTURE.md, раздел 10, для обоснования
 * выбора TDLib и раздел "Настройка Telegram" в README.md для того, как
 * получить сами нативные библиотеки (они НЕ входят в этот архив — см. ниже).
 *
 * ВАЖНО (ограничение среды генерации кода): у TDLib нет официального артефакта
 * в Maven Central/Google Maven — только исходники + JNI-биндинги, которые нужно
 * собрать самостоятельно под Android NDK (или взять уже собранный community-AAR).
 * В этой песочнице нет доступа ни к dl.google.com (см. предыдущие этапы), ни тем
 * более к сборке нативного кода под Android NDK — поэтому классы `org.drinkless.tdlib.Client`
 * и `org.drinkless.tdlib.TdApi`, импортируемые ниже, здесь ничем не подкреплены:
 * этот файл физически не скомпилируется, пока вы не положите реальные TDLib-бинды
 * в проект (см. README.md). Это единственный этап из десяти, где ограничение
 * песочницы блокирует не "прогон Gradle", а сама компиляцию кода — честно
 * зафиксировано и в PROGRESS.md.
 *
 * Поток авторизации TDLib управляется через `TdApi.UpdateAuthorizationState`,
 * а не через прямые ответы на запросы — см. [handleUpdate].
 */
class TelegramAuthManager(
    private val context: Context,
    private val credentialsManager: TelegramCredentialsManager,
) {
    private val _state = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Idle)
    val state: StateFlow<TelegramAuthState> = _state.asStateFlow()

    @Volatile
    private var client: Client? = null

    /**
     * Создаёт TDLib `Client`, если он ещё не создан (идемпотентно — безопасно
     * вызывать из `ViewModel.init`). Если api_id/api_hash ещё не введены —
     * сразу выставляет [TelegramAuthState.CredentialsRequired], не трогая TDLib.
     */
    fun start() {
        if (client != null) return
        if (!credentialsManager.hasCredentials()) {
            _state.value = TelegramAuthState.CredentialsRequired
            return
        }
        createClient()
    }

    /** Вызывается из UI после ввода api_id/api_hash на экране Telegram-настроек. */
    fun provideCredentials(apiId: Int, apiHash: String) {
        credentialsManager.saveCredentials(apiId, apiHash)
        if (client == null) {
            createClient()
        } else {
            // Клиент уже существует и стоит в состоянии WaitTdlibParameters —
            // переотправляем параметры, не пересоздавая Client.
            sendTdlibParameters()
        }
    }

    fun isReady(): Boolean = _state.value is TelegramAuthState.Ready

    private fun createClient() {
        _state.value = TelegramAuthState.Connecting
        // Client.create(updatesHandler, updatesExceptionHandler, defaultExceptionHandler).
        // Оба ExceptionHandler передаём null — на MVP любую внутреннюю ошибку
        // обработчика обновлений просто проглатываем (best-effort UI-состояние),
        // не роняя процесс.
        client = Client.create({ update -> handleUpdate(update) }, null, null)
    }

    private fun handleUpdate(update: TdApi.Object) {
        val authUpdate = update as? TdApi.UpdateAuthorizationState ?: return
        when (val authState = authUpdate.authorizationState) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendTdlibParameters()
            is TdApi.AuthorizationStateWaitEncryptionKey -> {
                // На MVP не шифруем локальную БД TDLib отдельным паролем (это
                // отдельный слой сверх Android Keystore, которым уже защищены
                // Gemini-ключ и Telegram api_id/hash) — передаём пустой ключ.
                client?.send(TdApi.CheckDatabaseEncryptionKey()) { /* игнорируем результат, ждём следующий update */ }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> _state.value = TelegramAuthState.WaitPhoneNumber
            is TdApi.AuthorizationStateWaitCode -> _state.value = TelegramAuthState.WaitCode
            is TdApi.AuthorizationStateWaitPassword ->
                _state.value = TelegramAuthState.WaitPassword(authState.passwordHint.orEmpty())
            is TdApi.AuthorizationStateReady -> _state.value = TelegramAuthState.Ready
            is TdApi.AuthorizationStateLoggingOut -> _state.value = TelegramAuthState.LoggingOut
            is TdApi.AuthorizationStateClosing -> Unit // промежуточное состояние, ждём Closed
            is TdApi.AuthorizationStateClosed -> {
                // Закрытый Client непригоден для повторного использования —
                // следующий start() должен создать новый через createClient().
                client = null
                _state.value = TelegramAuthState.Closed
            }
            // AuthorizationStateWaitOtherDeviceConfirmation (QR-вход) и
            // AuthorizationStateWaitRegistration (регистрация нового аккаунта
            // через приложение) — сознательно вне скоупа MVP: пользователь и так
            // уже зарегистрирован в Telegram, входим по номеру+коду(+2FA).
            else -> Unit
        }
    }

    private fun sendTdlibParameters() {
        val creds = credentialsManager.getCredentials()
        if (creds == null) {
            _state.value = TelegramAuthState.CredentialsRequired
            return
        }
        val params = TdApi.SetTdlibParameters().apply {
            databaseDirectory = context.getDir(AppConfig.TDLIB_DATABASE_DIR_NAME, Context.MODE_PRIVATE).path
            filesDirectory = context.getDir(AppConfig.TDLIB_FILES_DIR_NAME, Context.MODE_PRIVATE).path
            useFileDatabase = true
            useChatInfoDatabase = true
            useMessageDatabase = true
            useSecretChats = false // секретные чаты — отдельный E2E-слой, вне скоупа MVP
            apiId = creds.apiId
            apiHash = creds.apiHash
            systemLanguageCode = "ru"
            deviceModel = "Android"
            systemVersion = android.os.Build.VERSION.RELEASE ?: "unknown"
            applicationVersion = AppConfig.TELEGRAM_APP_VERSION_FOR_TDLIB
            enableStorageOptimizer = true
        }
        client?.send(params) { result ->
            if (result is TdApi.Error) {
                _state.value = TelegramAuthState.Error("Ошибка инициализации TDLib: ${result.message}")
            }
            // Успех приходит не здесь, а следующим UpdateAuthorizationState
            // (обычно WaitEncryptionKey или сразу WaitPhoneNumber).
        }
    }

    suspend fun submitPhoneNumber(phoneNumber: String): Result<Unit> =
        sendAuthQuery(TdApi.SetAuthenticationPhoneNumber(phoneNumber.trim(), null))

    suspend fun submitCode(code: String): Result<Unit> =
        sendAuthQuery(TdApi.CheckAuthenticationCode(code.trim()))

    suspend fun submitPassword(password: String): Result<Unit> =
        sendAuthQuery(TdApi.CheckAuthenticationPassword(password))

    suspend fun logOut(): Result<Unit> = sendAuthQuery(TdApi.LogOut())

    private suspend fun sendAuthQuery(function: TdApi.Function): Result<Unit> {
        val activeClient = client
            ?: return Result.failure(IllegalStateException("TDLib клиент не инициализирован — вызовите start() и дождитесь авторизации."))
        return suspendCancellableCoroutine { cont ->
            activeClient.send(function) { result ->
                if (result is TdApi.Error) {
                    cont.resume(Result.failure(IllegalStateException(result.message)))
                } else {
                    cont.resume(Result.success(Unit))
                }
            }
        }
    }

    /**
     * Универсальная обёртка для запросов, специфичных для чтения данных
     * (GetChats/GetChat/GetUser и т.д.) — используется [TelegramSourceAdapter].
     * Сырой [TdApi.Object] разбирается по типу вызывающей стороной, т.к. у
     * `TdApi.Function` в официальных Java-биндингах нет generic-параметра
     * результата (это функция уровня "прими что угодно, сам разберись").
     */
    suspend fun sendRaw(function: TdApi.Function): TdApi.Object {
        val activeClient = client
            ?: return TdApi.Error(500, "TDLib клиент не инициализирован.")
        return suspendCancellableCoroutine { cont ->
            activeClient.send(function) { result -> cont.resume(result) }
        }
    }
}

package com.example.aiassistant.data.telegram

/**
 * Состояние авторизации Telegram (TDLib) для UI (TelegramSettingsScreen).
 * Отражает подмножество `TdApi.AuthorizationState*`, актуальное для MVP —
 * см. TelegramAuthManager.handleUpdate() для полного маппинга.
 */
sealed interface TelegramAuthState {
    /** Клиент TDLib ещё не создавался ([TelegramAuthManager.start] не вызывался). */
    data object Idle : TelegramAuthState

    /** Нет сохранённых api_id/api_hash — нужно ввести их в UI (см. my.telegram.org/apps). */
    data object CredentialsRequired : TelegramAuthState

    /** Клиент создан, параметры/шифрование БД отправляются — обычно доли секунды. */
    data object Connecting : TelegramAuthState

    /** Ожидается ввод номера телефона. */
    data object WaitPhoneNumber : TelegramAuthState

    /** Ожидается ввод кода из SMS/Telegram. */
    data object WaitCode : TelegramAuthState

    /** Ожидается пароль двухфакторной аутентификации. [passwordHint] может быть пустым. */
    data class WaitPassword(val passwordHint: String) : TelegramAuthState

    /** Авторизация завершена, можно делать запросы (GetChats и т.д.). */
    data object Ready : TelegramAuthState

    /** Пользователь инициировал выход — TDLib очищает сессию. */
    data object LoggingOut : TelegramAuthState

    /** Клиент закрыт (после LogOut или фатальной ошибки) — нужен новый [TelegramAuthManager.start]. */
    data object Closed : TelegramAuthState

    /** Ошибка на любом из шагов — человекочитаемое сообщение для показа в UI. */
    data class Error(val message: String) : TelegramAuthState
}

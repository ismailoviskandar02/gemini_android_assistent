package com.example.aiassistant.data.telegram

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** api_id/api_hash пары приложения, зарегистрированного на my.telegram.org/apps. */
data class TelegramApiCredentials(val apiId: Int, val apiHash: String)

/**
 * Хранит api_id/api_hash для TDLib — тот же принцип "bring your own credentials",
 * что и с Gemini API-ключом (см. [com.example.aiassistant.data.security.ApiKeyManager]):
 * TDLib (как и любой MTProto-клиент) требует зарегистрированное приложение на
 * my.telegram.org/apps — это бесплатно и обязательно, регистрирует сам пользователь,
 * значения никуда не передаются, кроме прямого соединения устройства с серверами
 * Telegram через TDLib.
 *
 * Строго говоря, api_id/api_hash — это идентификатор приложения, а не секрет уровня
 * пароля аккаунта (он валиден для множества пользователей одного и того же клиента),
 * но храним зашифрованным по той же причине, что и любой ключ доступа: не должен
 * лежать открытым текстом в общедоступных SharedPreferences.
 */
class TelegramCredentialsManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_FILE_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun hasCredentials(): Boolean = getCredentials() != null

    fun getCredentials(): TelegramApiCredentials? {
        val apiId = prefs.getInt(KEY_API_ID, -1)
        val apiHash = prefs.getString(KEY_API_HASH, null)
        return if (apiId > 0 && !apiHash.isNullOrBlank()) TelegramApiCredentials(apiId, apiHash) else null
    }

    fun saveCredentials(apiId: Int, apiHash: String) {
        prefs.edit().putInt(KEY_API_ID, apiId).putString(KEY_API_HASH, apiHash.trim()).apply()
    }

    fun clearCredentials() {
        prefs.edit().remove(KEY_API_ID).remove(KEY_API_HASH).apply()
    }

    companion object {
        private const val PREFS_FILE_NAME = "secure_telegram_credentials_prefs"
        private const val KEY_API_ID = "telegram_api_id"
        private const val KEY_API_HASH = "telegram_api_hash"
    }
}

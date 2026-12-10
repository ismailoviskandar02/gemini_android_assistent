package com.example.aiassistant.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Единая точка чтения/записи Gemini API-ключа.
 *
 * Ключ хранится ТОЛЬКО локально на устройстве, зашифрован через
 * EncryptedSharedPreferences (Jetpack Security), которая, в свою очередь,
 * защищена MasterKey из Android Keystore. Ключ никогда не отправляется
 * ни на какой backend разработчика — используется только для прямых вызовов
 * с устройства пользователя к generativelanguage.googleapis.com.
 */
class ApiKeyManager(context: Context) {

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

    fun hasKey(): Boolean = prefs.getString(KEY_API_KEY, null)?.isNotBlank() == true

    fun getKey(): String? = prefs.getString(KEY_API_KEY, null)

    /**
     * Замаскированное представление ключа для UI настроек
     * (например, "AIza••••••••••••1F3k").
     */
    fun getMaskedKey(): String? {
        val key = getKey() ?: return null
        if (key.length <= 8) return "•".repeat(key.length)
        return key.take(4) + "•".repeat(8) + key.takeLast(4)
    }

    /**
     * Сохраняет новый ключ. Если старый ключ существовал — он полностью
     * перезаписывается (EncryptedSharedPreferences.edit().putString(...) атомарно
     * заменяет значение, старое зашифрованное значение не остаётся на диске).
     */
    fun saveKey(newKey: String) {
        prefs.edit().putString(KEY_API_KEY, newKey.trim()).apply()
    }

    /** Полностью удаляет ключ из хранилища. */
    fun clearKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    companion object {
        private const val PREFS_FILE_NAME = "secure_api_key_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
    }
}

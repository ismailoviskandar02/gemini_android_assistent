package com.example.aiassistant.data.local

import android.content.Context

/**
 * Время суточного дайджеста (час/минута локального времени). В отличие от
 * [com.example.aiassistant.data.security.ApiKeyManager], это не секрет —
 * обычный SharedPreferences достаточно, EncryptedSharedPreferences тут избыточен.
 */
class DigestPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("digest_prefs", Context.MODE_PRIVATE)

    var hour: Int
        get() = prefs.getInt(KEY_HOUR, DEFAULT_HOUR)
        set(value) = prefs.edit().putInt(KEY_HOUR, value).apply()

    var minute: Int
        get() = prefs.getInt(KEY_MINUTE, DEFAULT_MINUTE)
        set(value) = prefs.edit().putInt(KEY_MINUTE, value).apply()

    companion object {
        private const val KEY_HOUR = "digest_hour"
        private const val KEY_MINUTE = "digest_minute"
        const val DEFAULT_HOUR = 8
        const val DEFAULT_MINUTE = 0
    }
}

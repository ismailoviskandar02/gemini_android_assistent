package com.example.aiassistant.data.local

import android.content.Context

/**
 * Хранит момент времени последнего успешного прогона извлечения напоминаний
 * (Этап 7) — используется ReminderExtractionRepository, чтобы каждый следующий
 * прогон брал только НОВЫЕ сообщения (по аналогии с окном дайджеста в
 * DigestRepository, но отдельно от него: дайджест и напоминания — разные фичи
 * с разными окнами и разной частотой запуска).
 *
 * Обычный (не зашифрованный) SharedPreferences — это не секрет, как и в
 * DigestPreferences.
 */
class ReminderPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("reminder_prefs", Context.MODE_PRIVATE)

    /** null — извлечение ещё ни разу не запускалось. */
    var lastRunAtMillis: Long?
        get() = prefs.getLong(KEY_LAST_RUN, NO_VALUE).takeIf { it != NO_VALUE }
        set(value) = prefs.edit()
            .putLong(KEY_LAST_RUN, value ?: NO_VALUE)
            .apply()

    companion object {
        private const val KEY_LAST_RUN = "reminder_last_run_at_millis"
        private const val NO_VALUE = -1L
    }
}

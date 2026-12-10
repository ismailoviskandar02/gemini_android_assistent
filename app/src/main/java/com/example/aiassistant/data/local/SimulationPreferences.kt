package com.example.aiassistant.data.local

import android.content.Context

/**
 * Feature-флаг функции "симуляция собеседника" (Этап 9, prompt.md раздел 1, п.4).
 *
 * Требование ТЗ буквально: функция ВЫКЛЮЧЕНА по умолчанию и включается пользователем
 * осознанно, только для собственного использования. Поэтому [isEnabled] по умолчанию
 * false, и ни один другой код в приложении не имеет права переключить это значение
 * автоматически — переключатель есть только на [com.example.aiassistant.ui.simulation.SimulationScreen],
 * управляется явным действием пользователя (Switch).
 *
 * Обычный SharedPreferences — сам факт "включена ли фича" не секрет (в отличие от
 * API-ключа), как и в DigestPreferences/ReminderPreferences.
 */
class SimulationPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("simulation_prefs", Context.MODE_PRIVATE)

    var isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    companion object {
        private const val KEY_ENABLED = "simulation_enabled"
    }
}

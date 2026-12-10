package com.example.aiassistant.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Планирует [DigestWorker] на ежедневный запуск в заданное локальное время.
 *
 * Известное ограничение (честно, а не замалчиваем): WorkManager — это НЕ точный
 * будильник (AlarmManager.setExactAndAllowWhileIdle). Doze/App Standby могут
 * сдвинуть фактический запуск на дай-два позже целевого времени, особенно если
 * приложением давно не пользовались. Для дайджеста это приемлемо (не критично
 * получить его на 20 минут позже) — сознательный компромисс в пользу заряда
 * батареи и простоты, а не полноценный AlarmManager + BOOT_COMPLETED receiver.
 *
 * ExistingPeriodicWorkPolicy.UPDATE (доступно с work-runtime 2.8+, у нас 2.9.1)
 * при изменении времени пользователем в разделе "Дайджест" переустанавливает
 * период с новым initialDelay, не сбрасывая uniqueWork полностью.
 */
object DigestScheduler {

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<DigestWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(computeInitialDelayMillis(hour, minute), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            DigestWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DigestWorker.WORK_NAME)
    }

    private fun computeInitialDelayMillis(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    }
}

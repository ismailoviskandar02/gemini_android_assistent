package com.example.aiassistant.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.aiassistant.data.repository.DigestGenerationResult
import com.example.aiassistant.data.repository.DigestRepository
import com.example.aiassistant.notification.DigestNotifier

/**
 * Фоновая джоба ежедневного дайджеста. Не создаётся системой напрямую — Room/Gemini
 * репозитории не имеют конструктора без аргументов, поэтому инстанс собирает [AppWorkerFactory]
 * из [com.example.aiassistant.AppContainer] (см. MyApplication.workManagerConfiguration).
 *
 * При ошибке — ограниченный retry с бэкоффом от WorkManager (см. [MAX_ATTEMPTS]),
 * а не бесконечный: одна неудачная попытка не должна крутиться сутками до
 * следующего расписания.
 */
class DigestWorker(
    context: Context,
    params: WorkerParameters,
    private val digestRepository: DigestRepository,
    private val notifier: DigestNotifier,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            when (val result = digestRepository.generateDigest()) {
                is DigestGenerationResult.Success -> {
                    notifier.showDigestNotification(result.digest.summaryText)
                    Result.success()
                }
                DigestGenerationResult.Empty -> Result.success()
                is DigestGenerationResult.Error -> retryOrFail()
            }
        } catch (e: Exception) {
            retryOrFail()
        }
    }

    private fun retryOrFail(): Result =
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()

    companion object {
        const val WORK_NAME = "daily_digest_periodic"
        private const val MAX_ATTEMPTS = 3
    }
}

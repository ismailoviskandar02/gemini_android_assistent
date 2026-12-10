package com.example.aiassistant.worker

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.aiassistant.AppContainer

/**
 * Ручной эквивалент HiltWorkerFactory (проект осознанно без Hilt — см.
 * AppContainer.kt). Возвращает null для незнакомых воркеров, чтобы WorkManager
 * откатился на дефолтную фабрику (на случай, если в будущем появятся воркеры
 * без зависимостей из контейнера, например, простой cleanup-джобе).
 */
class AppWorkerFactory(private val container: AppContainer) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        DigestWorker::class.java.name -> DigestWorker(
            context = appContext,
            params = workerParameters,
            digestRepository = container.digestRepository,
            notifier = container.digestNotifier,
        )
        else -> null
    }
}

package com.example.aiassistant

import android.app.Application
import androidx.work.Configuration
import com.example.aiassistant.worker.AppWorkerFactory
import com.example.aiassistant.worker.DigestScheduler

/**
 * Реализует Configuration.Provider (Этап 3), т.к. DigestWorker получает
 * зависимости (репозитории) через ручной DI-контейнер, а не через
 * конструктор без аргументов — стандартной автоинициализации WorkManager для этого
 * недостаточно. См. AndroidManifest.xml — штатный androidx-startup
 * инициализатор WorkManager явно отключён (tools:node="remove"), иначе
 * будет конфликт "WorkManager is already initialized".
 */
class MyApplication : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Расписание восстанавливается при каждом запуске процесса: WorkManager
        // сам переживает перезагрузки/обновления приложения (сохраняет очередь
        // в своей БД), но explicit re-schedule здесь — простая защита от
        // рассинхронизации, если пользователь поменял время в настройках,
        // пока процесс был убит, и это почему-то не долетело до WorkManager.
        DigestScheduler.scheduleDaily(
            context = this,
            hour = container.digestPreferences.hour,
            minute = container.digestPreferences.minute,
        )
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(AppWorkerFactory(container))
            .build()
}

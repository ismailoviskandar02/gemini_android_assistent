package com.example.aiassistant.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Показывает уведомление о готовом дайджесте. На Android 13+ (TIRAMISU) для этого
 * требуется рантайм-разрешение POST_NOTIFICATIONS — запрашивается на экране
 * дайджеста (ui/digest/DigestScreen.kt). Если разрешения нет, [showDigestNotification]
 * молча ничего не делает — фоновая генерация дайджеста НЕ должна падать из-за
 * отсутствия разрешения на уведомление, дайджест всё равно сохраняется в историю.
 */
class DigestNotifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Дневной дайджест",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Уведомление о том, что новый дайджест сообщений готов"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun showDigestNotification(summaryText: String) {
        ensureChannel()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        // TODO: заменить системную иконку-заглушку на собственную моно-иконку приложения
        // (android:drawable в res/drawable), когда появится финальный дизайн.
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("Дайджест дня готов")
            .setContentText(summaryText.take(120))
            .setStyle(NotificationCompat.BigTextStyle().bigText(summaryText.take(500)))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "daily_digest"
        private const val NOTIFICATION_ID = 1001
    }
}

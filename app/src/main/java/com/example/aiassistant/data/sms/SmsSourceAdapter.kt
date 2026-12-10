package com.example.aiassistant.data.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.example.aiassistant.domain.MessageSource
import com.example.aiassistant.domain.MessageSourceType
import com.example.aiassistant.domain.SourceMessage

/**
 * Реализация MessageSource для SMS (Этап 8) — последний источник сообщений.
 *
 * В отличие от Gmail/Telegram, здесь нет OAuth/API-ключа — доступ определяется
 * ровно двумя runtime-разрешениями Android: READ_SMS (чтение истории) и RECEIVE_SMS
 * (объявлено в манифесте на будущее, см. секцию "Честно про ограничение" ниже).
 *
 * Осознанные упрощения MVP (см. ARCHITECTURE.md, раздел 14):
 * 1. Читаем только Telephony.Sms.Inbox (входящие) — по аналогии с тем, что для Gmail
 *    в первую очередь интересна входящая переписка, а не исходящие письма/SMS от
 *    самого пользователя. Sent-сообщения не читаются на этом этапе.
 * 2. senderDisplayName = номер телефона (address) как есть, БЕЗ обращения к
 *    ContactsContract — это потребовало бы ещё и READ_CONTACTS, а спецификация
 *    (раздел 3 prompt.md) называет только READ_SMS/RECEIVE_SMS. Разрешаем себе не
 *    расширять запрашиваемые разрешения без явного запроса пользователя/спеки.
 * 3. RECEIVE_SMS объявлен в манифесте (см. AndroidManifest.xml), но никакой
 *    BroadcastReceiver на этом этапе не регистрируется — синхронизация всё ещё
 *    ручная (по кнопке), как и у Gmail/Telegram. Живой приём новых SMS "на лету"
 *    через BroadcastReceiver — кандидат на будущий этап фоновой обработки.
 */
class SmsSourceAdapter(private val appContext: Context) : MessageSource {

    override val sourceType: MessageSourceType = MessageSourceType.SMS

    /** "Подключён" для SMS означает "разрешение READ_SMS уже выдано" — нет отдельного шага входа. */
    override suspend fun isConnected(): Boolean = hasReadSmsPermission()

    fun hasReadSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun fetchRecentMessages(maxResults: Int): Result<List<SourceMessage>> {
        if (!hasReadSmsPermission()) {
            return Result.failure(
                IllegalStateException("Нет разрешения READ_SMS — предоставьте доступ на экране «SMS»."),
            )
        }

        return try {
            val messages = mutableListOf<SourceMessage>()
            val projection = arrayOf(
                Telephony.Sms._ID,
                Telephony.Sms.THREAD_ID,
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.READ,
            )

            appContext.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val threadIdIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val addressIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                while (cursor.moveToNext() && messages.size < maxResults) {
                    val address = cursor.getString(addressIdx)?.takeIf { it.isNotBlank() } ?: "unknown"
                    val body = cursor.getString(bodyIdx).orEmpty()
                    // Пустое тело (редкий edge-case — например, служебные SMS) пропускаем,
                    // а не сохраняем как сообщение без текста.
                    if (body.isBlank()) continue

                    messages += SourceMessage(
                        source = MessageSourceType.SMS,
                        externalId = cursor.getLong(idIdx).toString(),
                        chatId = cursor.getLong(threadIdIdx).toString(),
                        senderDisplayName = address,
                        senderIdentifier = address,
                        subject = null,
                        text = body,
                        timestampUtcMillis = cursor.getLong(dateIdx),
                        isRead = cursor.getInt(readIdx) != 0,
                    )
                }
            }

            Result.success(messages)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

package com.smsc.app.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.smsc.app.R
import com.smsc.app.crypto.MessageCrypto
import com.smsc.app.data.ContactsRepository
import com.smsc.app.ui.MainActivity

object Notifications {

    private const val CHANNEL_MESSAGES = "messages"
    private const val CHANNEL_ALERTS = "alerts"
    const val ACTION_REPLY = "com.smsc.app.REPLY"
    const val ACTION_MARK_READ = "com.smsc.app.MARK_READ"
    const val KEY_REPLY = "reply"
    const val EXTRA_THREAD_ID = "thread_id"
    const val EXTRA_ADDRESS = "address"
    private const val ID_MMS = -100
    private const val ID_FAILED = -101

    /** Chat que el usuario tiene abierto en pantalla (no se notifica). */
    @Volatile
    var visibleThreadId: Long = -1

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, "Mensajes", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Mensajes SMS entrantes"
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Avisos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Errores de envío y otros avisos"
            }
        )
    }

    private fun canNotify(context: Context) =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun flags(mutable: Boolean) = PendingIntent.FLAG_UPDATE_CURRENT or
        if (mutable && Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE
        else if (!mutable) PendingIntent.FLAG_IMMUTABLE else 0

    fun openChatIntent(context: Context, threadId: Long, address: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.smsc.app.OPEN_CHAT_$threadId"
            putExtra(EXTRA_THREAD_ID, threadId)
            putExtra(EXTRA_ADDRESS, address)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(context, threadId.toInt(), intent, flags(false))
    }

    /** Notificación de chat con los mensajes no leídos y respuesta rápida. */
    fun showIncoming(context: Context, threadId: Long, address: String) {
        if (threadId == visibleThreadId || !canNotify(context)) return
        val name = ContactsRepository.displayName(context, address)
        val sender = Person.Builder().setName(name).setKey(address).build()
        val me = Person.Builder().setName("Tú").build()
        val style = NotificationCompat.MessagingStyle(me)

        // Por privacidad, el contenido de los mensajes cifrados NO se muestra en la notificación.
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE),
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0 AND ${Telephony.Sms.TYPE} = ${Telephony.Sms.MESSAGE_TYPE_INBOX}",
                arrayOf(threadId.toString()), Telephony.Sms.DATE + " ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val body = c.getString(0) ?: ""
                    val text = if (MessageCrypto.isEncrypted(body)) "🔒 Mensaje cifrado" else body
                    style.addMessage(text, c.getLong(1), sender)
                }
            }
        }
        if (style.messages.isEmpty()) return

        val actionIntent = { action: String, mutable: Boolean ->
            PendingIntent.getBroadcast(
                context, (threadId * 10 + action.length).toInt(),
                Intent(context, NotificationActionReceiver::class.java).apply {
                    this.action = action
                    putExtra(EXTRA_THREAD_ID, threadId)
                    putExtra(EXTRA_ADDRESS, address)
                },
                flags(mutable)
            )
        }
        val reply = NotificationCompat.Action.Builder(
            0, "Responder", actionIntent(ACTION_REPLY, true)
        ).addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Mensaje").build())
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
        val markRead = NotificationCompat.Action.Builder(0, "Marcar como leído", actionIntent(ACTION_MARK_READ, false))
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .setShowsUserInterface(false)
            .build()

        val n = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0B57D0.toInt())
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Nuevo mensaje")
                    .build()
            )
            .setContentIntent(openChatIntent(context, threadId, address))
            .addAction(reply)
            .addAction(markRead)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .build()
        notify(context, threadId.toInt(), n)
    }

    fun showSendFailed(context: Context, address: String, reason: String) {
        if (!canNotify(context)) return
        val name = ContactsRepository.displayName(context, address)
        val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("No se pudo enviar el mensaje")
            .setContentText("Para $name: $reason")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Para $name: $reason.\nAbre el chat y toca el mensaje para reintentar."))
            .setContentIntent(openChatIntent(context, -1, address))
            .setAutoCancel(true)
            .build()
        notify(context, ID_FAILED, n)
    }

    fun showMmsUnsupported(context: Context) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Recibiste un mensaje multimedia (MMS)")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "SMS-C todavía no descarga MMS (fotos o mensajes de grupo). Para verlo, " +
                        "elige temporalmente otra app de mensajería como predeterminada."
                )
            )
            .setAutoCancel(true)
            .build()
        notify(context, ID_MMS, n)
    }

    fun cancel(context: Context, threadId: Long) = NotificationManagerCompat.from(context).cancel(threadId.toInt())

    @Suppress("MissingPermission")
    private fun notify(context: Context, id: Int, n: android.app.Notification) {
        if (canNotify(context)) NotificationManagerCompat.from(context).notify(id, n)
    }
}

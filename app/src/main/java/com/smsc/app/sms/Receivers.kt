package com.smsc.app.sms

import android.app.Activity
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.provider.Telephony
import android.telephony.SmsMessage
import androidx.core.app.RemoteInput
import androidx.core.net.toUri
import com.smsc.app.data.PhoneUtils
import com.smsc.app.data.SmsRepository
import kotlin.concurrent.thread

/** Ejecuta trabajo fuera del hilo principal manteniendo vivo el broadcast. */
private fun BroadcastReceiver.async(block: () -> Unit) {
    val pending = goAsync()
    thread {
        try { block() } finally { pending.finish() }
    }
}

/** SMS entrante. Android solo lo entrega a la app de SMS predeterminada, que debe guardarlo. */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (parts.isEmpty()) return
        val subId = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX", intent.getIntExtra("subscription", -1))
        async {
            // Un SMS largo llega en varias partes: se agrupan por remitente y se unen.
            parts.filterNotNull().groupBy { it.displayOriginatingAddress ?: it.originatingAddress ?: "" }.forEach { (address, msgs) ->
                val body = msgs.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
                val uri = SmsRepository.insertIncoming(context, address, body, msgs.first().timestampMillis, subId)
                if (uri != null) {
                    val threadId = SmsRepository.threadIdFor(context, address)
                    Notifications.showIncoming(context, threadId, address)
                }
            }
        }
    }
}

/**
 * MMS entrante. Obligatorio declararlo para ser app predeterminada. La descarga de MMS aún no está
 * implementada: avisamos al usuario para que no pierda el mensaje sin enterarse.
 */
class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Notifications.showMmsUnsupported(context)
    }
}

/** Resultado de envío (enviado / error) e informes de entrega de cada SMS. */
class SmsStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.getStringExtra(SmsSender.EXTRA_URI)?.toUri()
        val part = intent.getIntExtra(SmsSender.EXTRA_PART, 0)
        val parts = intent.getIntExtra(SmsSender.EXTRA_PARTS, 1)
        val address = intent.getStringExtra(SmsSender.EXTRA_ADDRESS) ?: ""
        val code = resultCode
        async {
            when (intent.action) {
                SmsSender.ACTION_SENT -> {
                    if (code == Activity.RESULT_OK) {
                        if (uri != null && part == parts - 1) {
                            val failedAlready = runCatching {
                                context.contentResolver.query(uri, arrayOf(Telephony.Sms.TYPE), null, null, null)?.use {
                                    it.moveToFirst() && it.getInt(0) == Telephony.Sms.MESSAGE_TYPE_FAILED
                                }
                            }.getOrNull() == true
                            if (!failedAlready) SmsRepository.setType(context, uri, Telephony.Sms.MESSAGE_TYPE_SENT)
                        }
                    } else {
                        val reason = SmsSender.describeSendError(code)
                        android.util.Log.e(SmsSender.TAG, "Envío fallido a $address: código=$code ($reason)")
                        uri?.let { SmsRepository.setType(context, it, Telephony.Sms.MESSAGE_TYPE_FAILED, code) }
                        Notifications.showSendFailed(context, address, reason)
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            android.widget.Toast.makeText(context, "No se pudo enviar: $reason", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }
                SmsSender.ACTION_DELIVERED -> {
                    if (uri == null || part != parts - 1) return@async
                    val pdu = intent.getByteArrayExtra("pdu") ?: return@async
                    val format = intent.getStringExtra("format")
                    val status = runCatching { SmsMessage.createFromPdu(pdu, format).status }.getOrNull() ?: return@async
                    // TP-Status (3GPP 23.040): 0x00–0x1F entregado, 0x20–0x3F pendiente, 0x40+ fallido
                    val newStatus = when {
                        status < 0x20 -> Telephony.Sms.STATUS_COMPLETE
                        status < 0x40 -> Telephony.Sms.STATUS_PENDING
                        else -> Telephony.Sms.STATUS_FAILED
                    }
                    SmsRepository.setStatus(context, uri, newStatus)
                }
            }
        }
    }
}

/** Botones de la notificación: "Responder" (sin abrir la app) y "Marcar como leído". */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, -1)
        val address = intent.getStringExtra(Notifications.EXTRA_ADDRESS) ?: return
        when (intent.action) {
            Notifications.ACTION_REPLY -> {
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(Notifications.KEY_REPLY)?.toString()
                if (text.isNullOrBlank()) return
                async {
                    val done = java.util.concurrent.CountDownLatch(1)
                    SmsSender.send(context, address, text) { done.countDown() }
                    done.await(20, java.util.concurrent.TimeUnit.SECONDS)
                    SmsRepository.markThreadRead(context, threadId)
                    Notifications.cancel(context, threadId)
                }
            }
            Notifications.ACTION_MARK_READ -> async {
                SmsRepository.markThreadRead(context, threadId)
                Notifications.cancel(context, threadId)
            }
        }
    }
}

/** "Responder con un mensaje" al rechazar una llamada entrante. */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val data = intent?.data
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        if (data != null && !text.isNullOrBlank()) {
            val address = data.schemeSpecificPart.substringBefore('?')
            if (address.isNotBlank()) {
                SmsSender.send(this, PhoneUtils.clean(address), text) { stopSelf(startId) }
                return START_NOT_STICKY
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

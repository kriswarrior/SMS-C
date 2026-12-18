package com.smsc.app.sms

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.smsc.app.crypto.MessageCrypto
import com.smsc.app.crypto.PasswordStore
import com.smsc.app.data.PhoneUtils
import com.smsc.app.data.SmsRepository
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

object SmsSender {

    const val TAG = "SMSC"
    const val ACTION_SENT = "com.smsc.app.SMS_SENT"
    const val ACTION_DELIVERED = "com.smsc.app.SMS_DELIVERED"
    const val EXTRA_URI = "uri"
    const val EXTRA_PART = "part"
    const val EXTRA_PARTS = "parts"
    const val EXTRA_ADDRESS = "address"

    private val executor = Executors.newSingleThreadExecutor()
    private val requestCodes = AtomicInteger((System.currentTimeMillis() and 0xFFFFFF).toInt())
    private val main = Handler(Looper.getMainLooper())

    /**
     * Envía [text] a [address]. Si el chat tiene cifrado activado, el texto se cifra antes de salir
     * del teléfono; si no, se envía tal cual (100 % compatible con cualquier otra app).
     *
     * [onDone] se llama en el hilo principal con `null` si el envío se entregó a la red del teléfono,
     * o con un texto que explica el error.
     */
    fun send(context: Context, address: String, text: String, onDone: ((String?) -> Unit)? = null) {
        val app = context.applicationContext
        executor.execute {
            val error = try {
                val secret = PasswordStore.get(app).get(address)
                val body = if (secret != null) MessageCrypto.encrypt(text, secret.password, secret.salt) else text
                sendRaw(app, address, body)
            } catch (e: Exception) {
                Log.e(TAG, "Error preparando el mensaje", e)
                "error inesperado (${e.javaClass.simpleName})"
            }
            onDone?.let { cb -> main.post { cb(error) } }
        }
    }

    /** Reenvía un mensaje fallido tal cual estaba guardado (ya cifrado si lo estaba). */
    fun resend(context: Context, uri: Uri, onDone: ((String?) -> Unit)? = null) {
        val app = context.applicationContext
        executor.execute {
            val error = try {
                val (address, body) = SmsRepository.getSms(app, uri) ?: return@execute
                app.contentResolver.delete(uri, null, null)
                sendRaw(app, address, body)
            } catch (e: Exception) {
                Log.e(TAG, "Error reenviando", e)
                "error inesperado (${e.javaClass.simpleName})"
            }
            onDone?.let { cb -> main.post { cb(error) } }
        }
    }

    /**
     * Elige la SIM para enviar. Con dos SIM y la opción "Preguntar siempre" no hay SIM de SMS
     * predeterminada: entonces se usa la SIM predeterminada general del teléfono.
     */
    private fun smsManager(context: Context): SmsManager {
        var subId = SubscriptionManager.getDefaultSmsSubscriptionId()
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) subId = SubscriptionManager.getDefaultSubscriptionId()
        Log.d(TAG, "Enviando con subId=$subId")
        return if (Build.VERSION.SDK_INT >= 31) {
            val base = context.getSystemService(SmsManager::class.java)
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) base.createForSubscriptionId(subId) else base
        } else {
            @Suppress("DEPRECATION")
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) SmsManager.getSmsManagerForSubscriptionId(subId)
            else SmsManager.getDefault()
        }
    }

    /** @return null si se entregó a la red del teléfono, o la descripción del error. */
    private fun sendRaw(context: Context, address: String, body: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Sin permiso SEND_SMS")
            return "falta el permiso para enviar SMS"
        }
        val isDefault = PhoneUtils.isDefaultSmsApp(context)
        val subId = SubscriptionManager.getDefaultSmsSubscriptionId()
        // Si somos la app predeterminada, NOSOTROS guardamos el mensaje (Android no lo hace por la app
        // predeterminada). Se guarda ANTES de enviar para que aparezca al instante como "Enviando…".
        val uri = if (isDefault) {
            SmsRepository.insertOutgoing(context, address, body, SmsRepository.threadIdFor(context, address), subId)
                .also { if (it == null) Log.w(TAG, "No se pudo guardar el mensaje saliente en la base de datos") }
        } else null
        Log.d(TAG, "sendRaw default=$isDefault uri=$uri len=${body.length}")

        return try {
            val manager = smsManager(context)
            val parts = manager.divideMessage(body)
            val sent = ArrayList<PendingIntent>()
            val delivered = ArrayList<PendingIntent>()
            for (i in parts.indices) {
                sent += statusIntent(context, ACTION_SENT, uri, address, i, parts.size)
                delivered += statusIntent(context, ACTION_DELIVERED, uri, address, i, parts.size)
            }
            if (parts.size == 1) {
                manager.sendTextMessage(address, null, parts[0], sent[0], delivered[0])
            } else {
                manager.sendMultipartTextMessage(address, null, parts, sent, delivered)
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "SmsManager rechazó el envío", e)
            uri?.let { SmsRepository.setType(context, it, Telephony.Sms.MESSAGE_TYPE_FAILED) }
            "el teléfono rechazó el envío (${e.message ?: e.javaClass.simpleName})"
        }
    }

    private fun statusIntent(context: Context, action: String, uri: Uri?, address: String, part: Int, parts: Int): PendingIntent {
        val intent = Intent(context, SmsStatusReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_URI, uri?.toString())
            putExtra(EXTRA_ADDRESS, address)
            putExtra(EXTRA_PART, part)
            putExtra(EXTRA_PARTS, parts)
        }
        // MUTABLE: el sistema añade al intent el PDU del informe de entrega. El intent es explícito (seguro).
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, requestCodes.incrementAndGet(), intent, flags)
    }

    /** Traduce el código de resultado del envío a un motivo comprensible. */
    fun describeSendError(code: Int): String = when (code) {
        Activity.RESULT_OK -> "enviado"
        SmsManager.RESULT_ERROR_RADIO_OFF -> "la red móvil está desactivada (¿modo avión?)"
        SmsManager.RESULT_ERROR_NO_SERVICE -> "no hay señal ni servicio móvil"
        SmsManager.RESULT_ERROR_NULL_PDU -> "el mensaje no se pudo generar"
        SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "se superó el límite de envío de SMS"
        SmsManager.RESULT_ERROR_SHORT_CODE_NOT_ALLOWED,
        SmsManager.RESULT_ERROR_SHORT_CODE_NEVER_ALLOWED -> "no se permite enviar a números cortos"
        SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "el operador rechazó el mensaje (revisa saldo o plan de SMS)"
        else -> "error del sistema (código $code)"
    }
}

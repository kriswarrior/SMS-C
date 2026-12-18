package com.smsc.app.data

import android.net.Uri
import android.provider.Telephony

data class Conversation(
    val threadId: Long,
    val addresses: List<String>,
    val title: String,
    val snippet: String,
    val date: Long,
    val unreadCount: Int,
    val hasError: Boolean,
    val photoUri: Uri? = null,
) {
    val isGroup get() = addresses.size > 1
    val mainAddress get() = addresses.firstOrNull().orEmpty()
}

/** Estado de un mensaje según el proveedor de SMS de Android. */
enum class MessageState {
    RECEIVED, SENDING, SENT, DELIVERED, FAILED, DRAFT
}

data class Message(
    val id: Long,
    val isMms: Boolean,
    val threadId: Long,
    val address: String,
    /** Texto tal como está guardado (puede ser texto cifrado "SMSC:..."). */
    val body: String,
    /** Fecha en que se recibió/guardó en el teléfono. */
    val date: Long,
    /** Fecha en que lo envió el remitente (según la red), 0 si no se conoce. */
    val dateSent: Long,
    val incoming: Boolean,
    val state: MessageState,
    val read: Boolean,
    val seen: Boolean,
    val errorCode: Int,
    val images: List<Uri> = emptyList(),
    val otherAttachments: Int = 0,
    val subject: String? = null,
) {
    val uri: Uri
        get() = Uri.withAppendedPath(if (isMms) Telephony.Mms.CONTENT_URI else Telephony.Sms.CONTENT_URI, id.toString())
}

data class Contact(
    val name: String,
    val number: String,
    val type: String,
    val photoUri: Uri?,
)

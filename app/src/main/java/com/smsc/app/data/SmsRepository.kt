package com.smsc.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import androidx.core.net.toUri

/**
 * Acceso a la base de datos de SMS/MMS del sistema (la misma que usan todas las apps de mensajería).
 * Leer requiere READ_SMS; escribir solo funciona si SMS-C es la app de SMS predeterminada.
 */
object SmsRepository {

    private val CONVERSATIONS_URI = "content://mms-sms/conversations?simple=true".toUri()
    private val CANONICAL_URI = "content://mms-sms/canonical-addresses".toUri()

    // ---------------- Conversaciones ----------------

    fun loadConversations(context: Context): List<Conversation> {
        val cr = context.contentResolver
        val canonical = HashMap<Long, String>()
        runCatching {
            cr.query(CANONICAL_URI, arrayOf("_id", "address"), null, null, null)?.use { c ->
                while (c.moveToNext()) canonical[c.getLong(0)] = c.getString(1) ?: ""
            }
        }
        val unread = unreadCounts(context)

        val result = mutableListOf<Conversation>()
        val ok = runCatching {
            cr.query(
                CONVERSATIONS_URI,
                arrayOf("_id", "date", "recipient_ids", "snippet", "error", "message_count"),
                null, null, "date DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(5) == 0) continue
                    val threadId = c.getLong(0)
                    val addresses = (c.getString(2) ?: "").split(" ").mapNotNull { it.toLongOrNull()?.let(canonical::get) }
                        .filter { it.isNotBlank() }
                    if (addresses.isEmpty()) continue
                    result += buildConversation(
                        context, threadId, addresses, c.getString(3) ?: "", c.getLong(1),
                        unread[threadId] ?: 0, c.getInt(4) != 0
                    )
                }
            } != null
        }.getOrDefault(false)

        // Algunos fabricantes no exponen mms-sms/conversations: reconstruir a partir de los SMS.
        if (!ok || result.isEmpty()) return fallbackConversations(context, unread)
        return result
    }

    private fun buildConversation(
        context: Context, threadId: Long, addresses: List<String>, snippet: String, date: Long,
        unread: Int, error: Boolean,
    ): Conversation {
        val names = addresses.map { ContactsRepository.displayName(context, it) }
        val photo = if (addresses.size == 1) ContactsRepository.lookup(context, addresses[0]).photoUri else null
        return Conversation(threadId, addresses, names.joinToString(", "), snippet, date, unread, error, photo)
    }

    private fun fallbackConversations(context: Context, unread: Map<Long, Int>): List<Conversation> {
        val seen = LinkedHashMap<Long, Conversation>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE, Telephony.Sms.TYPE),
                null, null, Telephony.Sms.DATE + " DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val t = c.getLong(0)
                    if (seen.containsKey(t)) continue
                    val addr = c.getString(1) ?: continue
                    seen[t] = buildConversation(
                        context, t, listOf(addr), c.getString(2) ?: "", c.getLong(3),
                        unread[t] ?: 0, c.getInt(4) == Telephony.Sms.MESSAGE_TYPE_FAILED
                    )
                }
            }
        }
        return seen.values.toList()
    }

    private fun unreadCounts(context: Context): Map<Long, Int> {
        val map = HashMap<Long, Int>()
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.THREAD_ID),
                "${Telephony.Sms.READ} = 0 AND ${Telephony.Sms.TYPE} = ${Telephony.Sms.MESSAGE_TYPE_INBOX}", null, null
            )?.use { c -> while (c.moveToNext()) map.merge(c.getLong(0), 1, Int::plus) }
        }
        runCatching {
            context.contentResolver.query(
                Telephony.Mms.CONTENT_URI, arrayOf(Telephony.Mms.THREAD_ID),
                "${Telephony.Mms.READ} = 0 AND ${Telephony.Mms.MESSAGE_BOX} = ${Telephony.Mms.MESSAGE_BOX_INBOX}", null, null
            )?.use { c -> while (c.moveToNext()) map.merge(c.getLong(0), 1, Int::plus) }
        }
        return map
    }

    /**
     * Destinatarios de un chat. Consulta solo ESE hilo (antes se cargaban todas las conversaciones del
     * teléfono, con sus contactos, para quedarse con una: era lo que hacía lenta la apertura de chats).
     */
    fun addressesForThread(context: Context, threadId: Long): List<String> {
        val cr = context.contentResolver
        val ids = runCatching {
            cr.query(CONVERSATIONS_URI, arrayOf("recipient_ids"), "_id = ?", arrayOf(threadId.toString()), null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()?.split(" ")?.mapNotNull { it.toLongOrNull() }.orEmpty()
        if (ids.isNotEmpty()) {
            val found = runCatching {
                cr.query(
                    CANONICAL_URI, arrayOf("_id", "address"),
                    "_id IN (${ids.joinToString(",")})", null, null
                )?.use { c ->
                    val map = HashMap<Long, String>()
                    while (c.moveToNext()) map[c.getLong(0)] = c.getString(1) ?: ""
                    ids.mapNotNull { map[it] }.filter { it.isNotBlank() }
                }
            }.getOrNull().orEmpty()
            if (found.isNotEmpty()) return found
        }
        // Respaldo: dirección del primer SMS del hilo
        return runCatching {
            cr.query(
                Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.ADDRESS),
                "${Telephony.Sms.THREAD_ID} = ?", arrayOf(threadId.toString()), null
            )?.use { c -> if (c.moveToFirst()) listOfNotNull(c.getString(0)) else emptyList() }
        }.getOrNull().orEmpty()
    }

    fun threadIdFor(context: Context, address: String): Long =
        runCatching { Telephony.Threads.getOrCreateThreadId(context, address) }.getOrDefault(-1L)

    // ---------------- Mensajes ----------------

    fun loadMessages(context: Context, threadId: Long): List<Message> {
        val list = mutableListOf<Message>()
        val cr = context.contentResolver
        runCatching {
            cr.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(
                    Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE,
                    Telephony.Sms.DATE_SENT, Telephony.Sms.TYPE, Telephony.Sms.READ, Telephony.Sms.SEEN,
                    Telephony.Sms.STATUS, Telephony.Sms.ERROR_CODE,
                ),
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.TYPE} != ${Telephony.Sms.MESSAGE_TYPE_DRAFT}",
                arrayOf(threadId.toString()), Telephony.Sms.DATE + " ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val type = c.getInt(5)
                    val status = c.getInt(8)
                    list += Message(
                        id = c.getLong(0), isMms = false, threadId = threadId,
                        address = c.getString(1) ?: "", body = c.getString(2) ?: "",
                        date = c.getLong(3), dateSent = c.getLong(4),
                        incoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                        state = smsState(type, status),
                        read = c.getInt(6) != 0, seen = c.getInt(7) != 0, errorCode = c.getInt(9),
                    )
                }
            }
        }
        list += loadMms(context, threadId)
        list.sortBy { it.date }
        return list
    }

    private fun smsState(type: Int, status: Int): MessageState = when (type) {
        Telephony.Sms.MESSAGE_TYPE_INBOX -> MessageState.RECEIVED
        Telephony.Sms.MESSAGE_TYPE_SENT -> when {
            status == Telephony.Sms.STATUS_COMPLETE -> MessageState.DELIVERED
            status >= Telephony.Sms.STATUS_FAILED -> MessageState.FAILED
            else -> MessageState.SENT
        }
        Telephony.Sms.MESSAGE_TYPE_FAILED -> MessageState.FAILED
        Telephony.Sms.MESSAGE_TYPE_DRAFT -> MessageState.DRAFT
        else -> MessageState.SENDING // OUTBOX, QUEUED
    }

    /** Lectura de MMS (texto e imágenes) para mostrar el historial completo. */
    private fun loadMms(context: Context, threadId: Long): List<Message> {
        val out = mutableListOf<Message>()
        val cr = context.contentResolver
        runCatching {
            cr.query(
                Telephony.Mms.CONTENT_URI,
                arrayOf(
                    Telephony.Mms._ID, Telephony.Mms.DATE, Telephony.Mms.DATE_SENT, Telephony.Mms.MESSAGE_BOX,
                    Telephony.Mms.READ, Telephony.Mms.SEEN, Telephony.Mms.SUBJECT,
                ),
                "${Telephony.Mms.THREAD_ID} = ?", arrayOf(threadId.toString()), null
            )?.use { c ->
                if (c.count == 0) return@use
                val ids = ArrayList<Long>(c.count)
                while (c.moveToNext()) ids += c.getLong(0)
                c.moveToPosition(-1)
                val parts = loadMmsParts(context, ids)
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val box = c.getInt(3)
                    val incoming = box == Telephony.Mms.MESSAGE_BOX_INBOX
                    val text = StringBuilder()
                    val images = mutableListOf<Uri>()
                    var others = 0
                    for ((partId, ct, partText) in parts[id].orEmpty()) {
                        when {
                            ct == "text/plain" -> partText?.let { if (text.isNotEmpty()) text.append('\n'); text.append(it) }
                            ct.startsWith("image/") -> images += "content://mms/part/$partId".toUri()
                            ct == "application/smil" -> Unit
                            else -> others++
                        }
                    }
                    out += Message(
                        id = id, isMms = true, threadId = threadId,
                        address = if (incoming) mmsSender(context, id) else "",
                        body = text.toString(),
                        date = c.getLong(1) * 1000, dateSent = c.getLong(2) * 1000,
                        incoming = incoming,
                        state = when (box) {
                            Telephony.Mms.MESSAGE_BOX_INBOX -> MessageState.RECEIVED
                            Telephony.Mms.MESSAGE_BOX_SENT -> MessageState.SENT
                            Telephony.Mms.MESSAGE_BOX_FAILED -> MessageState.FAILED
                            else -> MessageState.SENDING
                        },
                        read = c.getInt(4) != 0, seen = c.getInt(5) != 0, errorCode = 0,
                        images = images, otherAttachments = others, subject = c.getString(6),
                    )
                }
            }
        }
        return out
    }

    private data class MmsPart(val id: Long, val ct: String, val text: String?)

    /** Partes (texto, imágenes) de varios MMS en una sola consulta, con respaldo de una consulta por MMS. */
    private fun loadMmsParts(context: Context, ids: List<Long>): Map<Long, List<MmsPart>> {
        val out = HashMap<Long, MutableList<MmsPart>>()
        val cr = context.contentResolver
        val batchOk = runCatching {
            ids.chunked(500).forEach { chunk ->
                cr.query(
                    "content://mms/part".toUri(), arrayOf("_id", "mid", "ct", "text"),
                    "mid IN (${chunk.joinToString(",")})", null, null
                )?.use { p ->
                    while (p.moveToNext()) {
                        out.getOrPut(p.getLong(1)) { mutableListOf() } += MmsPart(p.getLong(0), p.getString(2) ?: "", p.getString(3))
                    }
                } ?: error("sin cursor")
            }
        }.isSuccess
        if (batchOk && out.isNotEmpty()) return out
        out.clear()
        for (id in ids) runCatching {
            cr.query("content://mms/$id/part".toUri(), arrayOf("_id", "ct", "text"), null, null, null)?.use { p ->
                while (p.moveToNext()) {
                    out.getOrPut(id) { mutableListOf() } += MmsPart(p.getLong(0), p.getString(1) ?: "", p.getString(2))
                }
            }
        }
        return out
    }

    private fun mmsSender(context: Context, id: Long): String = runCatching {
        context.contentResolver.query(
            "content://mms/$id/addr".toUri(), arrayOf("address"), "type = 137", null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull() ?: ""

    // ---------------- Escritura (solo app predeterminada) ----------------

    fun insertIncoming(context: Context, address: String, body: String, dateSent: Long, subId: Int): Uri? = runCatching {
        val v = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.DATE_SENT, dateSent)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.SEEN, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            if (subId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
        }
        context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, v)
    }.getOrNull()

    fun insertOutgoing(context: Context, address: String, body: String, threadId: Long, subId: Int): Uri? = runCatching {
        val v = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, System.currentTimeMillis())
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_OUTBOX)
            put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING)
            if (threadId > 0) put(Telephony.Sms.THREAD_ID, threadId)
            if (subId >= 0) put(Telephony.Sms.SUBSCRIPTION_ID, subId)
        }
        context.contentResolver.insert(Telephony.Sms.Outbox.CONTENT_URI, v)
    }.getOrNull()

    fun setType(context: Context, uri: Uri, type: Int, errorCode: Int = 0) {
        runCatching {
            context.contentResolver.update(uri, ContentValues().apply {
                put(Telephony.Sms.TYPE, type)
                if (type == Telephony.Sms.MESSAGE_TYPE_SENT) put(Telephony.Sms.DATE_SENT, System.currentTimeMillis())
                if (errorCode != 0) put(Telephony.Sms.ERROR_CODE, errorCode)
            }, null, null)
        }
    }

    fun setStatus(context: Context, uri: Uri, status: Int) {
        runCatching {
            context.contentResolver.update(uri, ContentValues().apply { put(Telephony.Sms.STATUS, status) }, null, null)
        }
    }

    fun markThreadRead(context: Context, threadId: Long) {
        if (!PhoneUtils.isDefaultSmsApp(context)) return
        val values = ContentValues().apply {
            put(Telephony.Sms.READ, 1)
            put(Telephony.Sms.SEEN, 1)
        }
        runCatching {
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI, values,
                "${Telephony.Sms.THREAD_ID} = ? AND (${Telephony.Sms.READ} = 0 OR ${Telephony.Sms.SEEN} = 0)",
                arrayOf(threadId.toString())
            )
        }
        runCatching {
            context.contentResolver.update(
                Telephony.Mms.CONTENT_URI, values,
                "${Telephony.Mms.THREAD_ID} = ? AND (${Telephony.Mms.READ} = 0 OR ${Telephony.Mms.SEEN} = 0)",
                arrayOf(threadId.toString())
            )
        }
    }

    fun deleteMessage(context: Context, message: Message): Boolean =
        runCatching { context.contentResolver.delete(message.uri, null, null) > 0 }.getOrDefault(false)

    fun deleteThread(context: Context, threadId: Long): Boolean = runCatching {
        context.contentResolver.delete(
            Uri.withAppendedPath(Telephony.Threads.CONTENT_URI, threadId.toString()), null, null
        ) > 0
    }.getOrDefault(false)

    fun getSms(context: Context, uri: Uri): Pair<String, String>? = runCatching {
        context.contentResolver.query(uri, arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY), null, null, null)?.use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "") to (c.getString(1) ?: "") else null
        }
    }.getOrNull()
}

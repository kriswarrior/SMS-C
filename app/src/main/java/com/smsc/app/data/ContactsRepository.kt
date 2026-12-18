package com.smsc.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap

object ContactsRepository {

    data class Lookup(val name: String?, val photoUri: Uri?)

    private val cache = ConcurrentHashMap<String, Lookup>()

    fun clearCache() = cache.clear()

    private fun canRead(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun lookup(context: Context, address: String): Lookup {
        if (address.isBlank() || !canRead(context)) return Lookup(null, null)
        return cache.getOrPut(PhoneUtils.key(address)) {
            try {
                val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(address))
                context.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI),
                    null, null, null
                )?.use { c ->
                    if (c.moveToFirst()) Lookup(c.getString(0), c.getString(1)?.let(Uri::parse)) else Lookup(null, null)
                } ?: Lookup(null, null)
            } catch (_: Exception) {
                Lookup(null, null)
            }
        }
    }

    fun displayName(context: Context, address: String): String =
        lookup(context, address).name ?: PhoneUtils.format(address)

    /** Todos los números de teléfono de la agenda, para elegir destinatario. */
    fun allPhoneContacts(context: Context): List<Contact> {
        if (!canRead(context)) return emptyList()
        val out = mutableListOf<Contact>()
        val seen = HashSet<String>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.LABEL,
                    ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI,
                ),
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0) ?: continue
                    val number = c.getString(1) ?: continue
                    if (!seen.add(name + "|" + PhoneUtils.key(number))) continue
                    val type = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources, c.getInt(2), c.getString(3)
                    ).toString()
                    out += Contact(name, number, type, c.getString(4)?.let(Uri::parse))
                }
            }
        } catch (_: Exception) {
        }
        return out
    }
}

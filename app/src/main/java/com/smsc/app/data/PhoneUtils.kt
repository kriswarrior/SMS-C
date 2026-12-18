package com.smsc.app.data

import android.app.role.RoleManager
import android.content.Context
import android.os.Build
import android.provider.Telephony
import android.telephony.PhoneNumberUtils

object PhoneUtils {

    /**
     * Clave estable para identificar a un contacto aunque su número aparezca con o sin prefijo
     * internacional ("+52 55 1234 5678" y "5512345678" → misma clave). Usa los últimos 9 dígitos.
     * Los remitentes alfanuméricos (p. ej. "BANCO") se usan tal cual en minúsculas.
     */
    fun key(address: String): String {
        val digits = address.filter { it.isDigit() }
        if (digits.length < 5 || address.any { it.isLetter() }) return address.trim().lowercase()
        return if (digits.length > 9) digits.takeLast(9) else digits
    }

    fun same(a: String, b: String) = key(a) == key(b)

    /** Limpia lo que escribe el usuario para usarlo como destinatario. */
    fun clean(input: String): String {
        val t = input.trim()
        return if (t.any { it.isLetter() }) t else t.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    }

    fun looksLikeNumber(input: String): Boolean {
        val t = input.trim()
        return t.isNotEmpty() && t.all { it.isDigit() || it in "+-() *#" } && t.count { it.isDigit() } >= 3
    }

    @Suppress("DEPRECATION")
    fun format(address: String): String =
        try { PhoneNumberUtils.formatNumber(address) ?: address } catch (_: Exception) { address }

    /**
     * ¿Es SMS-C la app de SMS predeterminada?
     *
     * Desde Android 10 la fuente fiable es RoleManager (rol ROLE_SMS). Telephony.Sms.getDefaultSmsPackage()
     * puede devolver null u otro paquete en Android 11+ (visibilidad de paquetes) y en algunas capas de
     * fabricante aunque la app sí sea la predeterminada, así que solo se usa como respaldo.
     */
    fun isDefaultSmsApp(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val held = runCatching {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS)) rm.isRoleHeld(RoleManager.ROLE_SMS) else null
            }.getOrNull()
            if (held == true) return true
            if (held == false) return Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
        }
        return runCatching { Telephony.Sms.getDefaultSmsPackage(context) == context.packageName }.getOrDefault(false)
    }
}

package com.smsc.app.crypto

import android.util.Base64
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifrado de extremo a extremo de los mensajes SMS de SMS-C.
 *
 * Esquema:
 *  - Clave = PBKDF2-HMAC-SHA256(contraseña acordada, sal del remitente, 150 000 iteraciones) → 256 bits.
 *  - Cifrado = AES-256-GCM (confidencialidad + autenticidad: si el texto se altera o la clave no coincide, falla).
 *  - Cada remitente usa su propia sal aleatoria (8 bytes) que viaja en el mensaje, y cada mensaje un IV aleatorio.
 *
 * Formato del SMS (solo caracteres GSM-7, para no reducir la capacidad del SMS):
 *     "SMSC:" + Base64( versión[1] | sal[8] | iv[12] | texto cifrado + etiqueta GCM[16] )
 *
 * Los mensajes normales se envían tal cual, sin prefijos ni metadatos, para que sigan siendo
 * compatibles con cualquier otra app de mensajería.
 */
object MessageCrypto {

    const val PREFIX = "SMSC:"
    private const val VERSION: Byte = 1
    const val SALT_LEN = 8
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    internal const val ITERATIONS = 150_000
    private const val HEADER_LEN = 1 + SALT_LEN + IV_LEN
    private const val MIN_PAYLOAD = HEADER_LEN + TAG_BITS / 8

    private val random = SecureRandom()

    /** Codificador Base64 (intercambiable para poder probar este módulo fuera de Android). */
    internal var b64encode: (ByteArray) -> String = { Base64.encodeToString(it, Base64.NO_WRAP) }
    internal var b64decode: (String) -> ByteArray = { Base64.decode(it, Base64.DEFAULT) }

    /** Caché en memoria de claves derivadas (derivar es lento a propósito). */
    private val keyCache = ConcurrentHashMap<String, ByteArray>()

    fun newSalt(): ByteArray = ByteArray(SALT_LEN).also { random.nextBytes(it) }

    /** ¿Tiene este texto el formato de un mensaje cifrado de SMS-C? */
    fun isEncrypted(body: String?): Boolean = parse(body) != null

    fun encrypt(plainText: String, password: String, salt: ByteArray): String {
        val key = deriveKey(password, salt)
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }
        val header = byteArrayOf(VERSION) + salt + iv
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header) // la cabecera también queda autenticada
        val ct = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return PREFIX + b64encode(header + ct)
    }

    sealed interface Result {
        /** Mensaje normal, sin cifrar. */
        data class Plain(val text: String) : Result
        /** Mensaje cifrado descifrado correctamente. */
        data class Decrypted(val text: String) : Result
        /** Mensaje cifrado, pero este chat no tiene contraseña configurada. */
        data object NoPassword : Result
        /** Mensaje cifrado, pero ninguna contraseña del chat lo descifra. */
        data object WrongPassword : Result
    }

    /**
     * Intenta descifrar [body] con las contraseñas del chat (la actual primero y luego las anteriores,
     * para que los mensajes antiguos sigan legibles tras cambiar la contraseña).
     */
    fun open(body: String, passwords: List<String>): Result {
        val payload = parse(body) ?: return Result.Plain(body)
        if (passwords.isEmpty()) return Result.NoPassword
        val salt = payload.copyOfRange(1, 1 + SALT_LEN)
        val iv = payload.copyOfRange(1 + SALT_LEN, HEADER_LEN)
        val header = payload.copyOfRange(0, HEADER_LEN)
        val ct = payload.copyOfRange(HEADER_LEN, payload.size)
        for (pw in passwords) {
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(deriveKey(pw, salt), "AES"), GCMParameterSpec(TAG_BITS, iv))
                cipher.updateAAD(header)
                return Result.Decrypted(String(cipher.doFinal(ct), Charsets.UTF_8))
            } catch (_: AEADBadTagException) {
                // Contraseña incorrecta: probar la siguiente
            } catch (_: Exception) {
            }
        }
        return Result.WrongPassword
    }

    private fun parse(body: String?): ByteArray? {
        if (body == null || !body.startsWith(PREFIX)) return null
        val bytes = try {
            b64decode(body.substring(PREFIX.length).trim())
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (bytes.size < MIN_PAYLOAD || bytes[0] != VERSION) return null
        return bytes
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val cacheKey = sha256Hex(normalize(password)) + ":" + salt.joinToString("") { "%02x".format(it) }
        return keyCache.getOrPut(cacheKey) { pbkdf2(password, salt) }
    }

    /**
     * PBKDF2-HMAC-SHA256 (RFC 8018). Se implementa aquí en vez de usar SecretKeyFactory porque
     * "PBKDF2WithHmacSHA256" no existe en Android 6–7 y porque así la contraseña se codifica siempre
     * en UTF-8 (normalizada NFC): dos teléfonos con versiones distintas derivan exactamente la misma clave.
     */
    internal fun pbkdf2(password: String, salt: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(normalize(password).toByteArray(Charsets.UTF_8), "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1)) // un solo bloque: 32 bytes = 256 bits
        var u = mac.doFinal()
        val out = u.copyOf()
        repeat(ITERATIONS - 1) {
            u = mac.doFinal(u)
            for (i in out.indices) out[i] = (out[i].toInt() xor u[i].toInt()).toByte()
        }
        return out
    }

    /** Distintos teclados pueden escribir "á" de dos formas Unicode; NFC las unifica. */
    fun normalize(pw: String): String = java.text.Normalizer.normalize(pw, java.text.Normalizer.Form.NFC)

    private fun sha256Hex(s: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    // ---- Política de contraseñas ----

    data class PasswordCheck(
        val longEnough: Boolean,
        val hasLetter: Boolean,
        val hasDigit: Boolean,
        val hasSymbol: Boolean,
    ) {
        val ok get() = longEnough && hasLetter && hasDigit && hasSymbol
    }

    fun checkPassword(pw: String) = PasswordCheck(
        longEnough = pw.length >= 8,
        hasLetter = pw.any { it.isLetter() },
        hasDigit = pw.any { it.isDigit() },
        hasSymbol = pw.any { !it.isLetterOrDigit() && !it.isWhitespace() },
    )
}

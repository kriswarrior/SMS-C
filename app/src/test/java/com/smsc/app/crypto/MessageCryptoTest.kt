package com.smsc.app.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class MessageCryptoTest {

    companion object {
        @BeforeClass
        @JvmStatic
        fun setUp() {
            // android.util.Base64 no existe en la JVM: usar el equivalente estándar
            MessageCrypto.b64encode = { java.util.Base64.getEncoder().encodeToString(it) }
            MessageCrypto.b64decode = { java.util.Base64.getMimeDecoder().decode(it) }
        }
    }

    private val pw = "Clave#2026x"
    private val saltA = MessageCrypto.newSalt()

    @Test
    fun `PBKDF2 propio coincide con la implementación estándar de Java`() {
        val salt = "saltsalt".toByteArray()
        val ours = MessageCrypto.pbkdf2("Contraseña#1", salt)
        val spec = PBEKeySpec("Contraseña#1".toCharArray(), salt, MessageCrypto.ITERATIONS, 256)
        val std = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        assertTrue(ours.contentEquals(std))
    }

    @Test
    fun `cifrar y descifrar con la misma contraseña`() {
        val enc = MessageCrypto.encrypt("Hola Ana, ¿nos vemos a las 8? 😀", pw, saltA)
        assertTrue(enc.startsWith("SMSC:"))
        assertFalse(enc.contains("Hola"))
        assertEquals(MessageCrypto.Result.Decrypted("Hola Ana, ¿nos vemos a las 8? 😀"), MessageCrypto.open(enc, listOf(pw)))
    }

    @Test
    fun `el otro teléfono descifra con su propia copia de la contraseña`() {
        // A cifra con su sal; B solo tiene la contraseña (la sal viaja en el mensaje)
        val enc = MessageCrypto.encrypt("secreto", pw, saltA)
        val decodedByB = MessageCrypto.open(enc, listOf(String(pw.toCharArray())))
        assertEquals(MessageCrypto.Result.Decrypted("secreto"), decodedByB)
    }

    @Test
    fun `contraseña incorrecta no revela el texto`() {
        val enc = MessageCrypto.encrypt("secreto", pw, saltA)
        assertEquals(MessageCrypto.Result.WrongPassword, MessageCrypto.open(enc, listOf("Otra#clave1")))
    }

    @Test
    fun `chat sin contraseña indica que falta configurar el cifrado`() {
        val enc = MessageCrypto.encrypt("secreto", pw, saltA)
        assertEquals(MessageCrypto.Result.NoPassword, MessageCrypto.open(enc, emptyList()))
    }

    @Test
    fun `mensajes normales se muestran tal cual`() {
        assertEquals(MessageCrypto.Result.Plain("Hola, ¿qué tal?"), MessageCrypto.open("Hola, ¿qué tal?", listOf(pw)))
        // Un texto que casualmente empieza por SMSC: pero no es cifrado sigue siendo texto normal
        assertEquals(MessageCrypto.Result.Plain("SMSC: recordatorio"), MessageCrypto.open("SMSC: recordatorio", listOf(pw)))
    }

    @Test
    fun `mensaje alterado en tránsito se rechaza`() {
        val enc = MessageCrypto.encrypt("Transfiere 10", pw, saltA)
        val chars = enc.toCharArray()
        val i = chars.size - 10
        chars[i] = if (chars[i] == 'A') 'B' else 'A'
        assertEquals(MessageCrypto.Result.WrongPassword, MessageCrypto.open(String(chars), listOf(pw)))
    }

    @Test
    fun `mensajes antiguos siguen legibles tras cambiar la contraseña`() {
        val old = MessageCrypto.encrypt("mensaje viejo", pw, saltA)
        val result = MessageCrypto.open(old, listOf("Nueva#clave9", pw))
        assertEquals(MessageCrypto.Result.Decrypted("mensaje viejo"), result)
    }

    @Test
    fun `contraseñas con tildes escritas de distinta forma Unicode coinciden`() {
        val composed = "Canción#2026"                // "ó" como un solo carácter
        val decomposed = "Canción#2026"          // "o" + tilde combinada
        val enc = MessageCrypto.encrypt("hola", composed, saltA)
        assertEquals(MessageCrypto.Result.Decrypted("hola"), MessageCrypto.open(enc, listOf(decomposed)))
    }

    @Test
    fun `el texto cifrado solo usa caracteres GSM-7 para no encarecer el SMS`() {
        val enc = MessageCrypto.encrypt("ñandú €", pw, saltA)
        assertTrue(enc.all { it.isLetterOrDigit() && it.code < 128 || it in "+/=:" })
    }

    @Test
    fun `cada envío produce un texto cifrado distinto`() {
        assertFalse(MessageCrypto.encrypt("hola", pw, saltA) == MessageCrypto.encrypt("hola", pw, saltA))
    }

    @Test
    fun `política de contraseñas`() {
        assertFalse(MessageCrypto.checkPassword("corta1!").ok)
        assertFalse(MessageCrypto.checkPassword("sinnumeros!").ok)
        assertFalse(MessageCrypto.checkPassword("sinsimbolo1").ok)
        assertFalse(MessageCrypto.checkPassword("12345678!").ok)
        assertTrue(MessageCrypto.checkPassword("Clave#2026x").ok)
    }
}

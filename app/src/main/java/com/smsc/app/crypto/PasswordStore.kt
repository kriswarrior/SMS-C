package com.smsc.app.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.smsc.app.data.PhoneUtils
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda las contraseñas de cifrado de cada chat.
 *
 * Todo el contenido se cifra con una clave AES que vive en el Android Keystore (hardware seguro
 * cuando el teléfono lo tiene): la clave no se puede extraer del dispositivo y no se incluye
 * en copias de seguridad.
 */
class PasswordStore private constructor(context: Context) {

    data class ChatSecret(
        /** Contraseña actual (la que se usa para cifrar lo que enviamos). */
        val password: String,
        /** Sal propia para nuestros mensajes salientes. */
        val salt: ByteArray,
        /** Contraseñas anteriores, para seguir leyendo mensajes viejos tras un cambio. */
        val previous: List<String>,
        val since: Long,
    ) {
        val allPasswords get() = listOf(password) + previous
    }

    private val prefs = context.getSharedPreferences("chat_secrets", Context.MODE_PRIVATE)
    private val listeners = mutableSetOf<() -> Unit>()

    @Volatile
    private var cache: MutableMap<String, ChatSecret>? = null

    fun get(address: String): ChatSecret? = load()[PhoneUtils.key(address)]

    fun isEncrypted(address: String) = get(address) != null

    @Synchronized
    fun set(address: String, password: String) {
        val map = load()
        val k = PhoneUtils.key(address)
        val old = map[k]
        val pw = MessageCrypto.normalize(password)
        val previous = if (old == null) emptyList() else (listOf(old.password) + old.previous).filter { it != pw }.distinct().take(10)
        map[k] = ChatSecret(pw, MessageCrypto.newSalt(), previous, System.currentTimeMillis())
        save(map)
    }

    @Synchronized
    fun remove(address: String) {
        val map = load()
        map.remove(PhoneUtils.key(address))
        save(map)
    }

    fun addListener(l: () -> Unit) { synchronized(listeners) { listeners += l } }
    fun removeListener(l: () -> Unit) { synchronized(listeners) { listeners -= l } }

    // ---- Persistencia cifrada ----

    @Synchronized
    private fun load(): MutableMap<String, ChatSecret> {
        cache?.let { return it }
        val map = mutableMapOf<String, ChatSecret>()
        val blob = prefs.getString("data", null)
        if (blob != null) {
            try {
                val json = JSONObject(decrypt(blob))
                for (k in json.keys()) {
                    val o = json.getJSONObject(k)
                    val prev = o.optJSONArray("previous") ?: JSONArray()
                    map[k] = ChatSecret(
                        password = o.getString("password"),
                        salt = Base64.decode(o.getString("salt"), Base64.NO_WRAP),
                        previous = List(prev.length()) { prev.getString(it) },
                        since = o.optLong("since"),
                    )
                }
            } catch (_: Exception) {
                // Si la clave del Keystore se perdió (p. ej. tras restaurar el teléfono) no se puede recuperar.
            }
        }
        cache = map
        return map
    }

    private fun save(map: MutableMap<String, ChatSecret>) {
        val json = JSONObject()
        for ((k, v) in map) {
            json.put(k, JSONObject().apply {
                put("password", v.password)
                put("salt", Base64.encodeToString(v.salt, Base64.NO_WRAP))
                put("previous", JSONArray(v.previous))
                put("since", v.since)
            })
        }
        prefs.edit().putString("data", encrypt(json.toString())).apply()
        cache = map
        synchronized(listeners) { listeners.toList() }.forEach { it() }
    }

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + ct, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String): String {
        val bytes = Base64.decode(blob, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(128, bytes, 0, 12))
        return String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }

    companion object {
        private const val KEY_ALIAS = "smsc_chat_secrets"

        @Volatile
        private var instance: PasswordStore? = null

        fun get(context: Context): PasswordStore =
            instance ?: synchronized(this) {
                instance ?: PasswordStore(context.applicationContext).also { instance = it }
            }
    }
}

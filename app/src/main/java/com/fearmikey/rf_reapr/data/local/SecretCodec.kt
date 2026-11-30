package com.fearmikey.rf_reapr.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM envelope for secrets kept in SharedPreferences (API keys, the database
 * passphrase). Stored form: `enc:v1:` + Base64(12-byte IV || ciphertext+tag).
 *
 * The [slot] (the preference key the value is stored under) is bound as additional
 * authenticated data, so a ciphertext copied into another slot fails to decrypt.
 *
 * Pure JCE: production passes [KeystoreSecretKey.provider] (hardware-backed, never leaves
 * the device), unit tests pass an in-memory AES key.
 */
class SecretCodec(private val key: () -> SecretKey) {

    /** @throws java.security.GeneralSecurityException when the key is unavailable. */
    fun encrypt(slot: String, plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // No IV is supplied: the provider generates a fresh random one (the Android
        // Keystore refuses caller-chosen IVs for exactly this reason).
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(slot.toByteArray(Charsets.UTF_8))
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(cipher.iv + body)
    }

    /** The plaintext, or null when [stored] is not an envelope, is damaged, or the key is gone. */
    fun decrypt(slot: String, stored: String): String? {
        if (!isEncrypted(stored)) return null
        return try {
            val raw = Base64.getDecoder().decode(stored.removePrefix(PREFIX))
            if (raw.size <= IV_BYTES) return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
            cipher.updateAAD(slot.toByteArray(Charsets.UTF_8))
            cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES).toString(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val PREFIX = "enc:v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128

        fun isEncrypted(stored: String?): Boolean = stored != null && stored.startsWith(PREFIX)
    }
}

/** The app's settings key in the Android Keystore (created on first use, not exportable). */
object KeystoreSecretKey {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "rf_reapr_settings_v1"

    val provider: () -> SecretKey = ::getOrCreate

    @Synchronized
    private fun getOrCreate(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }
}

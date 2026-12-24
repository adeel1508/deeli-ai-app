package com.deeli.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** Android Keystore AES/GCM encrypted storage. Keys/passwords never plain text. */
object SecureKeyStore {
    private const val KEY_ALIAS = "deeli_ai_key"
    private const val PREFS_NAME = "deeli_ai_prefs"
    private const val KEY_STORE_NAME = "AndroidKeyStore"
    private const val PREF_KEY = "api_key"

    fun saveKey(context: Context, key: String) = saveEncrypted(context, PREF_KEY, key)
    fun getKey(context: Context): String? = getEncrypted(context, PREF_KEY)
    fun hasKey(context: Context): Boolean = !getKey(context).isNullOrBlank()

    fun saveEncrypted(context: Context, prefName: String, value: String) {
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val combined = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(prefName, Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
        } catch (_: Exception) {
        }
    }

    fun getEncrypted(context: Context, prefName: String): String? {
        return try {
            val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(prefName, null) ?: return null
            val combined = Base64.decode(stored, Base64.NO_WRAP)
            if (combined.size <= 12) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, getOrCreateKey(),
                GCMParameterSpec(128, combined.copyOfRange(0, 12))
            )
            String(cipher.doFinal(combined.copyOfRange(12, combined.size)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun removeEncrypted(context: Context, prefName: String) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .remove(prefName).apply()
        } catch (_: Exception) {
        }
    }

    private fun getOrCreateKey(): javax.crypto.SecretKey {
        val keyStore = KeyStore.getInstance(KEY_STORE_NAME).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE_NAME)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build()
        )
        return generator.generateKey()
    }
}

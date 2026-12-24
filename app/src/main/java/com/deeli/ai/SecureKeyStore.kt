package com.deeli.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

object SecureKeyStore {
    private const val KEY_ALIAS = "deeli_ai_key"
    private const val PREFS_NAME = "deeli_ai_prefs"
    private const val KEY_STORE_NAME = "AndroidKeyStore"
    private const val PREF_KEY = "api_key"

    fun saveKey(context: Context, key: String) {
        try {
            val keyStore = KeyStore.getInstance(KEY_STORE_NAME)
            keyStore.load(null)

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEY_STORE_NAME)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()

            keyGenerator.init(spec)
            keyGenerator.generateKey()

            val cipher = Cipher.getInstance(KeyProperties.KEY_ALGORITHM_AES + "/" + KeyProperties.BLOCK_MODE_GCM + "/" + KeyProperties.ENCRYPTION_PADDING_NONE)
            cipher.init(Cipher.ENCRYPT_MODE, keyStore.getEntry(KEY_ALIAS, null).let { it as KeyStore.SecretKeyEntry }.secretKey)

            val encrypted = cipher.doFinal(key.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            val combined = iv + encrypted
            val base64Combined = Base64.encodeToString(combined, Base64.NO_WRAP)

            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY, base64Combined)
                .apply()
        } catch (e: Exception) {
            // Silently fail
        }
    }

    fun getKey(context: Context): String? {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val base64Combined = prefs.getString(PREF_KEY, null) ?: return null

            val combined = Base64.decode(base64Combined, Base64.NO_WRAP)
            val iv = combined.copyOfRange(0, 12)
            val ciphertext = combined.copyOfRange(12, combined.size)

            val keyStore = KeyStore.getInstance(KEY_STORE_NAME)
            keyStore.load(null)
            val key = (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey

            val cipher = Cipher.getInstance(KeyProperties.KEY_ALGORITHM_AES + "/" + KeyProperties.BLOCK_MODE_GCM + "/" + KeyProperties.ENCRYPTION_PADDING_NONE)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))

            val decrypted = cipher.doFinal(ciphertext)
            return String(decrypted, Charsets.UTF_8)
        } catch (e: Exception) {
            return null
        }
    }

    fun hasKey(context: Context): Boolean {
        // Sirf maujoodgi nahi, asal decrypt ho kar key milna check karo
        // (backup restore par Keystore key nahi hoti, purani value bekaar hoti hai)
        return !getKey(context).isNullOrBlank()
    }
}

package com.deeli.ai

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.KeySpec
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Account(val email: String, val name: String)

object AccountStore {
    private const val PREFS_NAME = "deeli_accounts"
    private const val SESSION_EMAIL_KEY = "session_email"
    private const val GUEST_EMAIL = "guest"

    fun currentAccount(context: Context): Account? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val email = prefs.getString(SESSION_EMAIL_KEY, null) ?: return null
        if (email == GUEST_EMAIL) {
            return Account(GUEST_EMAIL, "Guest")
        }
        val name = prefs.getString("name_$email", null) ?: return null
        return Account(email, name)
    }

    fun register(context: Context, name: String, email: String, password: String): Result<Account> {
        val lowerEmail = email.trim().lowercase()
        if (name.isBlank()) return Result.failure(Exception("Please enter your name"))
        if (!lowerEmail.contains("@")) {
            return Result.failure(Exception("Invalid email address"))
        }
        if (password.length < 6) {
            return Result.failure(Exception("Password must be at least 6 characters"))
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains("salt_$lowerEmail")) {
            return Result.failure(Exception("Account already exists"))
        }

        val salt = generateSalt()
        val hash = hashPassword(password, salt)

        prefs.edit()
            .putString("salt_$lowerEmail", salt)
            .putString("hash_$lowerEmail", hash)
            .putString("name_$lowerEmail", name)
            .putString(SESSION_EMAIL_KEY, lowerEmail)
            .apply()

        return Result.success(Account(lowerEmail, name))
    }

    fun login(context: Context, email: String, password: String): Result<Account> {
        val lowerEmail = email.trim().lowercase()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val storedSalt = prefs.getString("salt_$lowerEmail", null)
        val storedHash = prefs.getString("hash_$lowerEmail", null)
        val storedName = prefs.getString("name_$lowerEmail", null)

        if (storedSalt == null || storedHash == null || storedName == null) {
            return Result.failure(Exception("Account not found"))
        }

        val inputHash = hashPassword(password, storedSalt)
        val inputBytes = Base64.decode(inputHash, Base64.DEFAULT)
        val storedBytes = Base64.decode(storedHash, Base64.DEFAULT)

        if (!MessageDigest.isEqual(inputBytes, storedBytes)) {
            return Result.failure(Exception("Incorrect password"))
        }

        prefs.edit().putString(SESSION_EMAIL_KEY, lowerEmail).apply()
        return Result.success(Account(lowerEmail, storedName))
    }

    /** Google sign-in session: identity verified by Google + our server, no local password. */
    fun loginWithGoogle(context: Context, name: String, email: String): Account {
        val lowerEmail = email.trim().lowercase()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("name_$lowerEmail", name.ifBlank { lowerEmail.substringBefore("@") })
            .putString(SESSION_EMAIL_KEY, lowerEmail)
            .apply()
        return Account(lowerEmail, name.ifBlank { lowerEmail.substringBefore("@") })
    }

    fun logout(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(SESSION_EMAIL_KEY)
            .apply()
    }

    fun saveAccountValue(context: Context, email: String, field: String, value: String) {
        val prefName = getPrefName(email, field)
        SecureKeyStore.saveEncrypted(context, prefName, value)
    }

    fun getAccountValue(context: Context, email: String, field: String): String? {
        val prefName = getPrefName(email, field)
        return SecureKeyStore.getEncrypted(context, prefName)
    }

    private fun getPrefName(email: String, field: String): String {
        val lowerEmail = email.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(lowerEmail.toByteArray(Charsets.UTF_8))
        val hashHex = hashBytes.joinToString("") { "%02x".format(it) }
        val shortHash = hashHex.take(16)
        return "acct_${shortHash}_$field"
    }

    private fun generateSalt(): String {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        return Base64.encodeToString(saltBytes, Base64.DEFAULT)
    }

    private fun hashPassword(password: String, saltBase64: String): String {
        val saltBytes = Base64.decode(saltBase64, Base64.DEFAULT)
        val spec: KeySpec = PBEKeySpec(password.toCharArray(), saltBytes, 100_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return Base64.encodeToString(keyBytes, Base64.DEFAULT)
    }
}

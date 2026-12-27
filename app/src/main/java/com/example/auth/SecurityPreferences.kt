package com.example.auth

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Per-account 2-Step Verification (6-digit PIN) preference store using
 * salted SHA-256 hashing so PINs are never persisted in plaintext.
 */
class SecurityPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val random = SecureRandom()

    fun isTwoStepEnabled(uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs.getBoolean(keyEnabled(uid), false) &&
            !prefs.getString(keyHash(uid), null).isNullOrBlank() &&
            !prefs.getString(keySalt(uid), null).isNullOrBlank()
    }

    fun enableTwoStep(uid: String, pin: String): Boolean {
        if (uid.isBlank() || !isValidPin(pin)) return false
        savePinHash(uid, pin)
        prefs.edit().putBoolean(keyEnabled(uid), true).apply()
        return true
    }

    fun updatePin(uid: String, newPin: String): Boolean {
        if (uid.isBlank() || !isValidPin(newPin)) return false
        savePinHash(uid, newPin)
        return true
    }

    fun verifyPin(uid: String, pin: String): Boolean {
        if (uid.isBlank() || !isValidPin(pin)) return false
        val saltHex = prefs.getString(keySalt(uid), null) ?: return false
        val expectedHashHex = prefs.getString(keyHash(uid), null) ?: return false
        val actualHashHex = hashPin(pin, saltHex)
        return MessageDigest.isEqual(
            expectedHashHex.toByteArray(Charsets.UTF_8),
            actualHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun disableTwoStep(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .remove(keyEnabled(uid))
            .remove(keySalt(uid))
            .remove(keyHash(uid))
            .apply()
    }

    private fun savePinHash(uid: String, pin: String) {
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        val saltHex = saltBytes.toHex()
        val hashHex = hashPin(pin, saltHex)
        prefs.edit()
            .putString(keySalt(uid), saltHex)
            .putString(keyHash(uid), hashHex)
            .apply()
    }

    private fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun keyEnabled(uid: String) = "2sv_enabled_$uid"
    private fun keySalt(uid: String) = "2sv_salt_$uid"
    private fun keyHash(uid: String) = "2sv_hash_$uid"

    companion object {
        private const val PREFS_NAME = "social_world_security_prefs"
        const val PIN_LENGTH = 6

        fun isValidPin(pin: String): Boolean =
            pin.length == PIN_LENGTH && pin.all { it.isDigit() }
    }
}

package com.sanzenkai.mangatracker.ui.secret

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SecretAreaSecurity(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )
    private val unlockedState = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = unlockedState.asStateFlow()

    val hasPin: Boolean
        get() = preferences.contains(SALT_KEY) && preferences.contains(HASH_KEY)

    fun createPin(pin: String): Boolean {
        if (hasPin || !isValidPin(pin)) return false
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val hash = deriveHash(pin, salt)
        val saved = preferences.edit()
            .putString(SALT_KEY, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(HASH_KEY, Base64.encodeToString(hash, Base64.NO_WRAP))
            .commit()
        if (saved) unlockedState.value = true
        return saved
    }

    fun unlock(pin: String): Boolean {
        val salt = decode(SALT_KEY) ?: return false
        val expectedHash = decode(HASH_KEY) ?: return false
        val matches = MessageDigest.isEqual(expectedHash, deriveHash(pin, salt))
        if (matches) unlockedState.value = true
        return matches
    }

    fun unlockWithBiometric(): Boolean {
        if (!hasPin) return false
        unlockedState.value = true
        return true
    }

    fun lock() {
        unlockedState.value = false
    }

    private fun decode(key: String): ByteArray? {
        val value = preferences.getString(key, null) ?: return null
        return try {
            Base64.decode(value, Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun deriveHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, HASH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun isValidPin(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    private companion object {
        const val PREFERENCES_NAME = "secret_area_security"
        const val SALT_KEY = "pin_salt"
        const val HASH_KEY = "pin_hash"
        const val PIN_LENGTH = 6
        const val SALT_BYTES = 16
        const val HASH_BITS = 256
        const val ITERATIONS = 150_000
    }
}

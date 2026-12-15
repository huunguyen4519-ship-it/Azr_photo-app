package com.azr.photo.security

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class UnlockResult { REAL, DECOY, DENIED }

/**
 * Quản lý PIN thật và PIN giả (Decoy). Chỉ lưu muối và hash PBKDF2, không lưu PIN dạng rõ.
 * PIN giả mở kho phụ, trông như một kho ảnh bình thường và không liên quan đến kho thật.
 */
class PinManager(context: Context) {

    private val prefs = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)

    fun isPinSet(): Boolean = prefs.contains(KEY_PIN_HASH)

    fun isDecoySet(): Boolean = prefs.contains(KEY_DECOY_HASH)

    fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC, false)

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    fun isValidPin(pin: String): Boolean = pin.length in 4..8 && pin.all { it.isDigit() }

    fun setPin(pin: String) {
        require(isValidPin(pin)) { "PIN phải từ 4 đến 8 chữ số" }
        store(KEY_PIN_SALT, KEY_PIN_HASH, pin)
    }

    fun setDecoyPin(pin: String) {
        require(isValidPin(pin)) { "PIN phải từ 4 đến 8 chữ số" }
        require(!matches(pin, KEY_PIN_SALT, KEY_PIN_HASH)) { "PIN giả phải khác PIN thật" }
        store(KEY_DECOY_SALT, KEY_DECOY_HASH, pin)
    }

    fun verify(pin: String): UnlockResult = when {
        matches(pin, KEY_PIN_SALT, KEY_PIN_HASH) -> UnlockResult.REAL
        matches(pin, KEY_DECOY_SALT, KEY_DECOY_HASH) -> UnlockResult.DECOY
        else -> UnlockResult.DENIED
    }

    private fun store(saltKey: String, hashKey: String, pin: String) {
        val salt = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        prefs.edit()
            .putString(saltKey, Base64.getEncoder().encodeToString(salt))
            .putString(hashKey, Base64.getEncoder().encodeToString(hash))
            .apply()
    }

    private fun matches(pin: String, saltKey: String, hashKey: String): Boolean {
        val salt = prefs.getString(saltKey, null) ?: return false
        val expected = prefs.getString(hashKey, null) ?: return false
        val actual = derive(pin, Base64.getDecoder().decode(salt))
        return MessageDigest.isEqual(actual, Base64.getDecoder().decode(expected))
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private companion object {
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_DECOY_SALT = "decoy_salt"
        const val KEY_DECOY_HASH = "decoy_hash"
        const val KEY_BIOMETRIC = "biometric_enabled"
        const val SALT_SIZE = 16
        const val ITERATIONS = 120_000
        const val KEY_BITS = 256
    }
}

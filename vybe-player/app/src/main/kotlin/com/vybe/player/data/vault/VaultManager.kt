package com.vybe.player.data.vault

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VYBE vault: PIN-gated access, with the PIN verified against a salted HMAC whose key
 * lives in the Android Keystore (hardware-backed where the device provides it).
 *
 * What this does and does not claim:
 *  - The PIN is never stored, in any form. We store `HMAC-SHA256(keystoreKey, salt||pin)`.
 *  - The verification key cannot be exported from the Keystore, so a database copy alone
 *    is not enough to brute-force offline on another device.
 *  - A 4-6 digit PIN remains brute-forceable by an attacker who controls the unlocked
 *    device and can call the Keystore. We therefore persist a failed-attempt counter and
 *    apply progressive lockout, and we do NOT claim the vault is encryption-grade
 *    protection against a determined local attacker.
 *  - Files are not moved or renamed to "hide" them; vault membership is a database flag
 *    plus a filter. True per-file encryption of media at rest is NOT implemented, and the
 *    UI says so.
 */
@Singleton
class VaultManager @Inject constructor(private val context: Context) {

    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("vybe_vault", Context.MODE_PRIVATE)

    data class State(
        val configured: Boolean = false,
        val unlocked: Boolean = false,
        val failedAttempts: Int = 0,
        val lockedOutUntil: Long = 0,
        val biometricEnabled: Boolean = false,
    )

    sealed interface Result {
        data object Ok : Result
        data class Error(val message: String) : Result
        data class LockedOut(val secondsRemaining: Long) : Result
    }

    fun state(): State {
        val attempts = prefs.getInt(KEY_ATTEMPTS, 0)
        return State(
            configured = prefs.contains(KEY_PIN_MAC),
            unlocked = unlockedFlag,
            failedAttempts = attempts,
            lockedOutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0),
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC, true),
        )
    }

    @Volatile private var unlockedFlag = false

    fun isLockedOut(now: Long = System.currentTimeMillis()): Long =
        (prefs.getLong(KEY_LOCKOUT_UNTIL, 0) - now).coerceAtLeast(0)

    suspend fun setPin(pin: String): Result = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!isPinWellFormed(pin)) return@withContext Result.Error("PIN must be 4–8 digits")
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val mac = computePinMac(pin, salt)
            prefs.edit()
                .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(KEY_PIN_MAC, Base64.encodeToString(mac, Base64.NO_WRAP))
                .putInt(KEY_ATTEMPTS, 0)
                .remove(KEY_LOCKOUT_UNTIL)
                .apply()
            unlockedFlag = true
            Result.Ok
        }
    }

    suspend fun verify(pin: String): Result = mutex.withLock {
        withContext(Dispatchers.IO) {
            val lockout = isLockedOut()
            if (lockout > 0) return@withContext Result.LockedOut(lockout / 1000)

            val saltB64 = prefs.getString(KEY_SALT, null) ?: return@withContext Result.Error("Vault not set up")
            val macB64 = prefs.getString(KEY_PIN_MAC, null) ?: return@withContext Result.Error("Vault not set up")
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expected = Base64.decode(macB64, Base64.NO_WRAP)
            val actual = computePinMac(pin, salt)

            if (constantTimeEquals(expected, actual)) {
                prefs.edit().putInt(KEY_ATTEMPTS, 0).remove(KEY_LOCKOUT_UNTIL).apply()
                unlockedFlag = true
                Result.Ok
            } else {
                val attempts = prefs.getInt(KEY_ATTEMPTS, 0) + 1
                // Progressive lockout: 30s per failure beyond the third, capped at 15 min.
                val delayMs = if (attempts >= MAX_FREE_ATTEMPTS) {
                    (30_000L * (attempts - MAX_FREE_ATTEMPTS + 1)).coerceAtMost(15 * 60_000L)
                } else 0L
                prefs.edit()
                    .putInt(KEY_ATTEMPTS, attempts)
                    .apply {
                        if (delayMs > 0) putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + delayMs)
                    }
                    .apply()
                if (delayMs > 0) Result.LockedOut(delayMs / 1000)
                else Result.Error("Incorrect PIN (${MAX_FREE_ATTEMPTS - attempts} attempts left)")
            }
        }
    }

    fun lock() { unlockedFlag = false }

    fun clear(): Result {
        if (!prefs.contains(KEY_PIN_MAC)) return Result.Error("Vault not configured")
        // The Keystore alias is deleted too, so a stale MAC cannot be replayed.
        runCatching {
            KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
        }
        prefs.edit().clear().apply()
        unlockedFlag = false
        return Result.Ok
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    private fun isPinWellFormed(pin: String): Boolean =
        pin.length in 4..8 && pin.all { it in '0'..'9' }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    /** HMAC-SHA256 keyed by a non-exportable Keystore secret. */
    private fun computePinMac(pin: String, salt: ByteArray): ByteArray {
        val key = keystoreHmacKey()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        mac.update(salt)
        return mac.doFinal(pin.toByteArray(Charsets.UTF_8))
    }

    private fun keystoreHmacKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            ).build()
        )
        val key = generator.generateKey()
        return key
    }

    /** AES-GCM helper used for any vault metadata that must be at rest encrypted. */
    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val key = aesKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return iv + body
    }

    fun decrypt(payload: ByteArray): ByteArray {
        require(payload.size > 12) { "Malformed ciphertext" }
        val iv = payload.copyOfRange(0, 12)
        val body = payload.copyOfRange(12, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(body)
    }

    private fun aesKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(AES_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                AES_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "vybe_vault_pin_key_v1"
        const val AES_ALIAS = "vybe_vault_aes_key_v1"
        const val KEY_SALT = "salt"
        const val KEY_PIN_MAC = "pin_mac"
        const val KEY_ATTEMPTS = "attempts"
        const val KEY_LOCKOUT_UNTIL = "lockout_until"
        const val KEY_BIOMETRIC = "biometric"
        const val MAX_FREE_ATTEMPTS = 3
    }
}

package com.example.core

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Security helper for NEXTRA SKILL's owner-only Admin Console.
 *
 * Security invariants:
 * - Access is strictly gated to the authorized owner Google account email.
 * - Admin PIN is NEVER hardcoded in source code, resources, or APK bytecode.
 * - Only a per-install random salt + PBKDF2WithHmacSHA256 hash is stored locally.
 * - Constant-time comparison prevents timing leaks.
 * - Failed attempts trigger a temporary lockout cooldown.
 */
object AdminSecurityManager {
    const val AUTHORIZED_ADMIN_EMAIL = "codewrites.kpdev@gmail.com"
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 60_000L
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFS_NAME = "nextra_admin_sec"
    private const val KEY_SALT = "pin_salt"
    private const val KEY_HASH = "pin_hash"
    private const val KEY_FAILED_COUNT = "failed_attempts"
    private const val KEY_LOCKED_UNTIL = "locked_until_ms"

    fun isAuthorizedAdminEmail(email: String?): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        return normalized.isNotEmpty() && normalized == AUTHORIZED_ADMIN_EMAIL.lowercase()
    }

    fun isValidPinFormat(pin: String): Boolean {
        val trimmed = pin.trim()
        return trimmed.length in 4..24 && !trimmed.contains(" ")
    }

    fun generateSaltBytes(): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return salt
    }

    fun hashPinBytes(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.trim().toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPinBytes(candidatePin: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
        if (candidatePin.isBlank() || salt.isEmpty() || expectedHash.isEmpty()) return false
        val computed = hashPinBytes(candidatePin, salt)
        return MessageDigest.isEqual(computed, expectedHash)
    }

    fun isPinConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_HASH, null).isNullOrBlank()
    }

    fun saveNewPin(context: Context, pin: String): Result<Unit> {
        val trimmed = pin.trim()
        if (!isValidPinFormat(trimmed)) {
            return Result.failure(IllegalArgumentException("PIN must be 4–24 characters without spaces."))
        }
        return runCatching {
            val salt = generateSaltBytes()
            val hash = hashPinBytes(trimmed, salt)
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
            val ok = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SALT, saltB64)
                .putString(KEY_HASH, hashB64)
                .putInt(KEY_FAILED_COUNT, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .commit()
            if (!ok) error("Could not persist encrypted PIN hash.")
        }
    }

    fun remainingLockoutMs(context: Context, nowMs: Long = System.currentTimeMillis()): Long {
        val lockedUntil = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LOCKED_UNTIL, 0L)
        return (lockedUntil - nowMs).coerceAtLeast(0L)
    }

    fun failedAttempts(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_FAILED_COUNT, 0)

    sealed interface VerifyOutcome {
        data object Success : VerifyOutcome
        data class WrongPin(val remainingAttempts: Int) : VerifyOutcome
        data class LockedOut(val remainingSeconds: Long) : VerifyOutcome
        data object NotConfigured : VerifyOutcome
    }

    fun verifyAndTrackPin(
        context: Context,
        candidatePin: String,
        nowMs: Long = System.currentTimeMillis()
    ): VerifyOutcome {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_SALT, null)
        val hashB64 = prefs.getString(KEY_HASH, null)
        if (saltB64.isNullOrBlank() || hashB64.isNullOrBlank()) {
            return VerifyOutcome.NotConfigured
        }

        val lockoutMs = remainingLockoutMs(context, nowMs)
        if (lockoutMs > 0L) {
            return VerifyOutcome.LockedOut(((lockoutMs + 999L) / 1000L).coerceAtLeast(1L))
        }

        val ok = runCatching {
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
            verifyPinBytes(candidatePin, salt, expectedHash)
        }.getOrDefault(false)

        return if (ok) {
            prefs.edit()
                .putInt(KEY_FAILED_COUNT, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .commit()
            VerifyOutcome.Success
        } else {
            val nextAttempts = prefs.getInt(KEY_FAILED_COUNT, 0) + 1
            if (nextAttempts >= MAX_FAILED_ATTEMPTS) {
                prefs.edit()
                    .putInt(KEY_FAILED_COUNT, 0)
                    .putLong(KEY_LOCKED_UNTIL, nowMs + LOCKOUT_DURATION_MS)
                    .commit()
                VerifyOutcome.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                prefs.edit().putInt(KEY_FAILED_COUNT, nextAttempts).commit()
                VerifyOutcome.WrongPin((MAX_FAILED_ATTEMPTS - nextAttempts).coerceAtLeast(0))
            }
        }
    }
}

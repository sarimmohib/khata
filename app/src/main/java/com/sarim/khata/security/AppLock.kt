package com.sarim.khata.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The PIN lock.
 *
 * The PIN is never stored. What is stored is a PBKDF2 hash with a per-install salt,
 * so a backup file or a database dump does not reveal it. Verification is
 * constant-time, so a wrong PIN cannot be found by timing.
 */
object AppLock {

    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    /** `salt$hash`, both base64. */
    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        return "${encode(salt)}$${encode(hash)}"
    }

    fun verifyPin(pin: String, stored: String): Boolean {
        if (stored.isBlank()) return false
        val parts = stored.split('$')
        if (parts.size != 2) return false
        val salt = runCatching { decode(parts[0]) }.getOrNull() ?: return false
        val expected = runCatching { decode(parts[1]) }.getOrNull() ?: return false
        val actual = derive(pin, salt)
        return constantTimeEquals(expected, actual)
    }

    fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }

    /** Rejects the PINs that are trivially guessed. */
    fun isWeakPin(pin: String): Boolean {
        if (!isValidPin(pin)) return true
        if (pin.toSet().size == 1) return true
        val ascending = pin.zipWithNext().all { (a, b) -> b - a == 1 }
        val descending = pin.zipWithNext().all { (a, b) -> a - b == 1 }
        if (ascending || descending) return true
        return pin in listOf("1234", "4321", "0000", "1111", "1212", "2024", "2025", "2026")
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)
}

/**
 * When the app should re-lock.
 *
 * [timeoutSeconds] of 0 means "as soon as the app leaves the foreground".
 */
object LockPolicy {

    const val IMMEDIATE = 0
    const val ONE_MINUTE = 60
    const val FIVE_MINUTES = 300
    const val FIFTEEN_MINUTES = 900

    val options = listOf(
        IMMEDIATE to "Immediately",
        ONE_MINUTE to "After 1 minute",
        FIVE_MINUTES to "After 5 minutes",
        FIFTEEN_MINUTES to "After 15 minutes",
    )

    fun shouldLock(
        lastInteractionAt: Long,
        lastBackgroundedAt: Long,
        now: Long,
        timeoutSeconds: Int,
        lockOnScreenOff: Boolean,
        screenWasOff: Boolean,
    ): Boolean {
        if (screenWasOff && lockOnScreenOff) return true
        val since = now - maxOf(lastInteractionAt, lastBackgroundedAt)
        return since >= timeoutSeconds * 1000L
    }
}

/** SharedPreferences flag for "the app is currently unlocked". */
class LockState(context: Context) {
    private val prefs = context.getSharedPreferences("khata_lock", Context.MODE_PRIVATE)

    var unlockedAt: Long
        get() = prefs.getLong("unlockedAt", 0L)
        set(value) = prefs.edit().putLong("unlockedAt", value).apply()

    var lastInteractionAt: Long
        get() = prefs.getLong("lastInteractionAt", 0L)
        set(value) = prefs.edit().putLong("lastInteractionAt", value).apply()

    var lastBackgroundedAt: Long
        get() = prefs.getLong("lastBackgroundedAt", 0L)
        set(value) = prefs.edit().putLong("lastBackgroundedAt", value).apply()
    /** Set by the activity when the screen turns off, cleared once the lock is shown. */
    var screenWasOff: Boolean
        get() = prefs.getBoolean("screenWasOff", false)
        set(value) = prefs.edit().putBoolean("screenWasOff", value).apply()

    fun markUnlocked(now: Long = System.currentTimeMillis()) {
        unlockedAt = now
        lastInteractionAt = now
    }

    fun touch(now: Long = System.currentTimeMillis()) {
        lastInteractionAt = now
    }

    fun clear() = prefs.edit().clear().apply()
}

/** Hashes arbitrary text with SHA-256, used for the checksum in exports. */
fun sha256(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

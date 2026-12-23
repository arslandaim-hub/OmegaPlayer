/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtils {

    private const val PBKDF2_PREFIX = "pbkdf2_v1:"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hashSecret(input: String): String {
        val salt = ByteArray(SALT_BYTES).apply { SecureRandom().nextBytes(this) }
        val hash = pbkdf2(input, salt)
        return "$PBKDF2_PREFIX${salt.toHex()}:${hash.toHex()}"
    }

    fun verifySecret(input: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return false
        return if (storedHash.startsWith(PBKDF2_PREFIX)) {
            val parts = storedHash.removePrefix(PBKDF2_PREFIX).split(":")
            if (parts.size != 2) return false
            val salt = parts[0].hexToBytes() ?: return false
            val expected = parts[1].hexToBytes() ?: return false
            val actual = pbkdf2(input, salt)
            MessageDigest.isEqual(actual, expected)
        } else {
            // Backward-compatibility with legacy unsalted SHA-256 hashes (v1.x)
            val legacy = legacySha256(input)
            MessageDigest.isEqual(legacy.toByteArray(), storedHash.toByteArray())
        }
    }

    fun needsRehash(storedHash: String): Boolean = !storedHash.startsWith(PBKDF2_PREFIX)

    fun normalizeSecurityAnswer(answer: String): String = answer.trim().lowercase()

    private fun pbkdf2(input: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(input.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacySha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}

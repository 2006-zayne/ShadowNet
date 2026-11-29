package com.shadownet.calculator.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.text.Charsets

/**
 * Salted PIN verifier. Only the derived hash, salt and KDF parameters are persisted;
 * the raw PIN is never stored.
 *
 * KDF: PBKDF2-HMAC-SHA256, [PinPolicy.KDF_ITERATIONS] iterations, 32-byte salt,
 * 32-byte output. PBKDF2 is a platform-reviewed JCA construction; no custom crypto.
 */
data class PinVerifier(
    val salt: ByteArray,
    val iterations: Int,
    val hash: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PinVerifier) return false
        return salt.contentEquals(other.salt) &&
            iterations == other.iterations &&
            hash.contentEquals(other.hash)
    }

    override fun hashCode(): Int =
        31 * salt.contentHashCode() + 31 * iterations + hash.contentHashCode()
}

object PinKdf {

    private val secureRandom = SecureRandom()

    fun newSalt(): ByteArray = ByteArray(PinPolicy.SALT_BYTES).also(secureRandom::nextBytes)

    fun derive(pin: String, salt: ByteArray, iterations: Int = PinPolicy.KDF_ITERATIONS): ByteArray {
        require(pin.isNotEmpty()) { "PIN must not be empty" }
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, PinPolicy.HASH_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance(PinPolicy.KDF_ALGORITHM)
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun createVerifier(pin: String, salt: ByteArray = newSalt()): PinVerifier =
        PinVerifier(
            salt = salt,
            iterations = PinPolicy.KDF_ITERATIONS,
            hash = derive(pin, salt)
        )

    /** Constant-time comparison of derived values. */
    fun verify(pin: String, verifier: PinVerifier): Boolean {
        val candidate = derive(pin, verifier.salt, verifier.iterations)
        return MessageDigest.isEqual(candidate, verifier.hash)
    }
}

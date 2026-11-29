package com.shadownet.calculator.core.security

/**
 * Frozen PIN policy for the Shadow Net academic prototype.
 *
 * Contract decisions (foundation freeze, do not renegotiate per-agent):
 * - User-created PIN only. No universal/default credential, no hardcoded verifier,
 *   no bypass path, no restored demonstration trigger.
 * - Numeric digits only, length between [MIN_PIN_LENGTH] and [MAX_PIN_LENGTH].
 * - PIN is entered twice during setup (create + confirm) and must match exactly.
 * - The raw PIN is never persisted, logged or placed in saved state.
 */
object PinPolicy {
    const val MIN_PIN_LENGTH = 6
    const val MAX_PIN_LENGTH = 8
    const val PIN_CHARSET = "0123456789"

    /** KDF parameters for the PIN verifier (PBKDF2-HMAC-SHA256). */
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val KDF_ITERATIONS = 120_000
    const val SALT_BYTES = 32
    const val HASH_BYTES = 32

    /** Attempt throttling policy. */
    const val MAX_ATTEMPTS_BEFORE_BACKOFF = 3
    const val BASE_BACKOFF_MS = 5_000L
    const val MAX_BACKOFF_MS = 300_000L // 5 minutes

    /** Protected-session lifecycle policy. */
    const val IDLE_LOCK_TIMEOUT_MS = 180_000L // 3 minutes of no interaction while foregrounded
    const val LOCK_ON_BACKGROUND = true

    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in PIN_CHARSET }

    fun pinsMatch(first: String, second: String): Boolean =
        isValidPin(first) && first == second
}

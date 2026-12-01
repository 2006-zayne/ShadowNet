package com.shadownet.calculator.core.security

import java.security.MessageDigest

/**
 * SNET-07.2 biometric authentication primitives.
 *
 * Design contract:
 * - The PIN remains the primary credential. Biometrics are an OPTIONAL,
 *   disabled-by-default convenience unlock layered on top of the same
 *   [SessionManager]; a successful biometric authentication produces exactly the
 *   same `sessionManager.unlock()` transition as a verified PIN. There is no
 *   separate session authority and no bypass.
 * - No fingerprint data and no PIN material is ever stored. What is stored is a
 *   random unlock token sealed under an Android Keystore key that is bound to
 *   BIOMETRIC_STRONG user authentication and invalidated by biometric enrollment
 *   changes. Successful decryption is itself the authentication proof.
 * - The sealed token is additionally bound to the enrolled PIN verifier via
 *   [pinVerifierFingerprint]; if the PIN credential changes (re-enrollment after
 *   a wipe, or any future PIN-change flow) the fingerprint no longer matches and
 *   biometric unlock is refused and auto-disabled.
 * - Only BIOMETRIC_STRONG is requested. DEVICE_CREDENTIAL fallback is never
 *   offered, so a biometric prompt cannot silently degrade to device PIN/pattern.
 */

/** Coarse hardware/enrollment state used to decide whether to offer biometrics. */
enum class BiometricAvailability {
    /** BIOMETRIC_STRONG hardware present and at least one strong biometric enrolled. */
    AVAILABLE,

    /** API level below the BIOMETRIC_STRONG contract (< 30). */
    UNSUPPORTED_API,

    /** No biometric hardware on this device. */
    NO_HARDWARE,

    /** Hardware exists but no strong biometric is enrolled. */
    NONE_ENROLLED,

    /** Hardware present but temporarily unable to authenticate. */
    HW_UNAVAILABLE,

    /** Status could not be determined; treat as unavailable. */
    UNKNOWN
}

/** Result of a single BiometricPrompt interaction. */
sealed interface BiometricPromptResult {
    /** Cipher-object authentication succeeded; the bound operation may proceed. */
    data object Authenticated : BiometricPromptResult

    /** User cancelled or dismissed the prompt. Not an error. */
    data object Cancelled : BiometricPromptResult

    /** Authentication failed (wrong biometric, lockout, hardware, etc.). */
    data class Failed(val reason: BiometricFailure) : BiometricPromptResult
}

enum class BiometricFailure {
    /** User or system cancelled (negative button, back, app backgrounded). */
    CANCELLED,

    /** Too many failed attempts; biometric sensor is locked out temporarily. */
    LOCKOUT,

    /** Permanent lockout — requires device credential change to clear. */
    LOCKOUT_PERMANENT,

    /** The Keystore key was invalidated (enrollment change, credential reset). */
    KEY_INVALIDATED,

    /** No strong biometric available right now. */
    UNAVAILABLE,

    /** Generic failure; caller should offer PIN fallback. */
    ERROR
}

/**
 * Stable, non-secret fingerprint of the enrolled PIN verifier.
 *
 * Derived from the verifier's stored hash bytes only — never the raw PIN.
 * Used solely to detect "the PIN credential changed since biometrics were
 * enabled" so biometric authorization is revoked automatically.
 */
object BiometricPinBinding {
    fun fingerprint(verifier: PinVerifier): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(verifier.hash).joinToString("") { "%02x".format(it) }
    }
}

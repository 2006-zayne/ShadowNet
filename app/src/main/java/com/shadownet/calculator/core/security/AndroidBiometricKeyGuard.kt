package com.shadownet.calculator.core.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Manages the Android Keystore key that cryptographically binds biometric
 * authentication (SNET-07.2).
 *
 * The key:
 * - is AES/GCM, created lazily on first biometric enrollment;
 * - requires user authentication for EVERY use
 *   (`setUserAuthenticationValidityDurationSeconds(-1)` on API 24–29,
 *   `setUserAuthenticationParameters(0, BIOMETRIC_STRONG)` on API 30+);
 * - is invalidated automatically when the user enrolls a new biometric or
 *   changes the device credential lock (`setInvalidatedByBiometricEnrollment`);
 * - never leaves the Keystore; only Cipher objects are handed out.
 *
 * BIOMETRIC_STRONG is only meaningful from API 30; callers must check
 * [BiometricAvailability] first — this class refuses to create a key below
 * API 30 so the strong-biometric contract is never silently weakened.
 */
class AndroidBiometricKeyGuard(
    private val keyAlias: String = DEFAULT_ALIAS
) : BiometricKeyGuard {

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    override val isSupportedApi: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** True when the bound key currently exists in the Keystore. */
    override fun hasKey(): Boolean = keyStore.containsAlias(keyAlias)

    /**
     * Creates the auth-bound key if absent. Returns false when the API level is
     * below the BIOMETRIC_STRONG contract or key generation fails — callers must
     * treat false as "biometrics unavailable" and keep PIN as the only path.
     */
    override fun ensureKey(): Boolean {
        if (!isSupportedApi) return false
        if (hasKey()) return true
        return runCatching {
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        setUserAuthenticationParameters(
                            0, KeyProperties.AUTH_BIOMETRIC_STRONG
                        )
                    }
                }
                .build()
            generator.init(spec)
            generator.generateKey()
            true
        }.getOrDefault(false)
    }

    /** Deletes the bound key. All previously sealed tokens become undecryptable. */
    override fun deleteKey() {
        runCatching { if (hasKey()) keyStore.deleteEntry(keyAlias) }
    }

    /**
     * Returns an ENCRYPT-mode cipher bound to the auth-required key. The caller
     * must pass it to BiometricPrompt as a CryptoObject; only after successful
     * authentication may [Cipher.doFinal] be invoked.
     */
    override fun newEncryptCipher(): Cipher {
        val key = requireKey()
        return Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
    }

    /**
     * Returns a DECRYPT-mode cipher for [sealedToken] (`iv || ciphertext || tag`).
     * Authentication is still required at `doFinal` time — constructing this
     * cipher does not authenticate.
     */
    override fun newDecryptCipher(sealedToken: ByteArray): Cipher {
        require(sealedToken.size > GCM_IV_LENGTH) { "Sealed token too short" }
        val key = requireKey()
        val iv = sealedToken.copyOfRange(0, GCM_IV_LENGTH)
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, spec)
        }
    }

    /** Extracts just the IV portion of a stored sealed token. */
    override fun ivOf(sealedToken: ByteArray): ByteArray =
        sealedToken.copyOfRange(0, GCM_IV_LENGTH)

    /** Ciphertext portion (everything after the IV) of a stored sealed token. */
    override fun ciphertextOf(sealedToken: ByteArray): ByteArray =
        sealedToken.copyOfRange(GCM_IV_LENGTH, sealedToken.size)

    private fun requireKey(): SecretKey {
        val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
            ?: throw IllegalStateException("Biometric key missing")
        return entry.secretKey
    }

    companion object {
        const val DEFAULT_ALIAS = "shadownet_biometric_unlock_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
    }
}

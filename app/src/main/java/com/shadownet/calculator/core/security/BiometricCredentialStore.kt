package com.shadownet.calculator.core.security

import android.content.Context
import android.util.Base64
import org.json.JSONObject

/**
 * Persistence boundary for optional biometric-unlock state (SNET-07.2).
 *
 * Stores ONLY:
 * - an `enabled` flag,
 * - the unlock token sealed under the auth-bound Keystore key
 *   (`iv || AES-GCM ciphertext || tag`, base64),
 * - the [BiometricPinBinding] fingerprint of the PIN verifier that was current
 *   when biometrics were enabled.
 *
 * It never stores fingerprint data, biometric templates, or PIN material. The
 * sealed token is useless without a fresh BIOMETRIC_STRONG authentication, and
 * the fingerprint check makes it useless after the PIN credential changes.
 */
interface BiometricCredentialStore {
    val isEnabled: Boolean
    fun save(sealedTokenBase64: String, pinFingerprint: String)
    fun load(): StoredToken?
    fun clear()

    data class StoredToken(
        val sealedTokenBase64: String,
        val pinFingerprint: String
    )
}

class SharedPreferencesBiometricCredentialStore(context: Context) :
    BiometricCredentialStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val isEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false) &&
            prefs.getString(KEY_SEALED_TOKEN, null) != null

    override fun save(sealedTokenBase64: String, pinFingerprint: String) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_SEALED_TOKEN, sealedTokenBase64)
            .putString(KEY_PIN_FINGERPRINT, pinFingerprint)
            .apply()
    }

    override fun load(): BiometricCredentialStore.StoredToken? {
        val token = prefs.getString(KEY_SEALED_TOKEN, null) ?: return null
        val fingerprint = prefs.getString(KEY_PIN_FINGERPRINT, null) ?: return null
        return BiometricCredentialStore.StoredToken(token, fingerprint)
    }

    override fun clear() {
        prefs.edit()
            .remove(KEY_ENABLED)
            .remove(KEY_SEALED_TOKEN)
            .remove(KEY_PIN_FINGERPRINT)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "shadownet_biometric"
        const val KEY_ENABLED = "biometric_unlock_enabled"
        const val KEY_SEALED_TOKEN = "biometric_unlock_token_sealed"
        const val KEY_PIN_FINGERPRINT = "biometric_pin_fingerprint"
    }
}

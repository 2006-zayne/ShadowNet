package com.shadownet.calculator.core.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import org.json.JSONObject

/**
 * Persistence boundary for the enrolled PIN verifier.
 *
 * Implementations must store only the sealed verifier blob (salt, KDF parameters and
 * derived hash wrapped by [PinBlobProtector]). They must never persist the raw PIN.
 * All operations are expected to be fast; call off the main thread if needed.
 */
interface PinCredentialStore {
    val isEnrolled: Boolean
    fun saveVerifier(verifier: PinVerifier)
    fun loadVerifier(): PinVerifier?
    fun clear()
}

/**
 * SharedPreferences-backed [PinCredentialStore]. The verifier JSON is sealed with a
 * Keystore-backed AES-GCM key before it touches disk. A tampered or undecryptable blob
 * is treated as "no credential" (fail closed) rather than crashing or bypassing.
 */
class SharedPreferencesPinCredentialStore(
    context: Context,
    private val protector: PinBlobProtector = AndroidKeystoreAesProtector()
) : PinCredentialStore {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val isEnrolled: Boolean
        get() = prefs.contains(KEY_SEALED_VERIFIER)

    override fun saveVerifier(verifier: PinVerifier) {
        val json = JSONObject()
            .put("salt", Base64.encodeToString(verifier.salt, Base64.NO_WRAP))
            .put("iterations", verifier.iterations)
            .put("hash", Base64.encodeToString(verifier.hash, Base64.NO_WRAP))
            .toString()
        val sealed = protector.seal(json.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_SEALED_VERIFIER, Base64.encodeToString(sealed, Base64.NO_WRAP))
            .apply()
    }

    override fun loadVerifier(): PinVerifier? {
        val encoded = prefs.getString(KEY_SEALED_VERIFIER, null) ?: return null
        return try {
            val sealed = Base64.decode(encoded, Base64.NO_WRAP)
            val json = JSONObject(String(protector.open(sealed), Charsets.UTF_8))
            PinVerifier(
                salt = Base64.decode(json.getString("salt"), Base64.NO_WRAP),
                iterations = json.getInt("iterations"),
                hash = Base64.decode(json.getString("hash"), Base64.NO_WRAP)
            )
        } catch (_: Exception) {
            // Corrupt/tampered credential material fails closed: behave as unenrolled.
            null
        }
    }

    override fun clear() {
        prefs.edit().remove(KEY_SEALED_VERIFIER).apply()
    }

    private companion object {
        const val PREFS_NAME = "shadownet_secure_credentials"
        const val KEY_SEALED_VERIFIER = "pin_verifier_sealed_v1"
    }
}

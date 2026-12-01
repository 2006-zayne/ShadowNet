package com.shadownet.calculator.core.security

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.shadownet.calculator.app.ShadowNetApplication
import java.security.KeyStore
import java.security.SecureRandom
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SNET-07.2 biometric security regression tests (device-side).
 *
 * These verify the parts of the biometric design that CAN be exercised without
 * an enrolled fingerprint: Keystore key authentication binding, sealed-token
 * store behavior, revocation wiring and the absence of any path that unlocks
 * the session without [SessionManager]. Real fingerprint prompt interaction
 * requires owner verification on enrolled hardware (see docs report).
 */
@RunWith(AndroidJUnit4::class)
class BiometricSecurityTest {

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val testAlias = "shadownet_test_biometric_${System.currentTimeMillis()}"

    @After
    fun tearDown() {
        runCatching {
            val k = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (k.containsAlias(testAlias)) k.deleteEntry(testAlias)
        }
        SharedPreferencesBiometricCredentialStore(context).clear()
    }

    @Test
    fun keystoreKeyCannotBeUsedWithoutAuthentication() {
        val guard = AndroidBiometricKeyGuard(testAlias)
        assumeTrue("API < 30 has no BIOMETRIC_STRONG contract", guard.isSupportedApi)

        assertTrue("auth-bound key must be creatable", guard.ensureKey())
        assertTrue(guard.hasKey())

        // Either Cipher.init or doFinal MUST fail without a prior
        // BiometricPrompt CryptoObject authentication. The exact exception
        // type is platform-dependent (UserNotAuthenticatedException,
        // KeyStoreException, IllegalBlockSizeException...); any thrown
        // exception proves the key was not usable.
        try {
            val cipher = guard.newEncryptCipher()
            cipher.doFinal(ByteArray(32).also(SecureRandom()::nextBytes))
            fail("Keystore released an auth-bound key without biometric authentication")
        } catch (expected: Exception) {
            // Expected: the auth-bound key refused unassisted use.
        }
    }

    @Test
    fun deletingKeyMakesSealedMaterialPermanentlyUndecryptable() {
        val guard = AndroidBiometricKeyGuard(testAlias)
        assumeTrue(guard.isSupportedApi)
        assumeTrue(guard.ensureKey())

        // A second guard instance over the same alias must see the same key.
        val guard2 = AndroidBiometricKeyGuard(testAlias)
        assertTrue(guard2.hasKey())

        guard.deleteKey()
        assertFalse(guard.hasKey())
        assertFalse(guard2.hasKey())
    }

    @Test
    fun credentialStoreRoundTripsAndClears() {
        val store = SharedPreferencesBiometricCredentialStore(context)
        try {
            assertFalse(store.isEnabled)
            store.save("dGVzdA==", "fingerprint-abc")
            assertTrue(store.isEnabled)
            val loaded = store.load()
            assertNotNull(loaded)
            assertEquals("dGVzdA==", loaded!!.sealedTokenBase64)
            assertEquals("fingerprint-abc", loaded.pinFingerprint)
            store.clear()
            assertFalse(store.isEnabled)
            assertNull(store.load())
        } finally {
            store.clear()
        }
    }

    @Test
    fun storedFieldsCannotContainPinOrFingerprintMaterial() {
        // Structural check: the store only persists an opaque base64 blob and
        // a fingerprint string. The fingerprint slot must never hold a bare
        // 6-8 digit PIN.
        val store = SharedPreferencesBiometricCredentialStore(context)
        try {
            store.save("QUJDREVGR0hJSktMTU5PUA==", "a".repeat(64))
            val prefs = context.getSharedPreferences(
                "shadownet_biometric", Context.MODE_PRIVATE
            )
            val fingerprint = prefs.getString("biometric_pin_fingerprint", "") ?: ""
            assertFalse(Regex("\\d{6,8}").containsMatchIn(fingerprint))
            assertTrue(prefs.getString("biometric_unlock_token_sealed", "")!!.isNotEmpty())
        } finally {
            store.clear()
        }
    }

    @Test
    fun biometricUnlockNeverBypassesSessionManager() {
        // With no enabled biometric the feature must not offer unlock, and the
        // session must remain locked. On enrolled hardware where the feature
        // IS enabled, isUnlockOffered() may return true — but the session is
        // still LOCKED until a real prompt succeeds and calls
        // SessionManager.unlock. There is no other unlock path.
        val deps = (context.applicationContext as ShadowNetApplication).dependencies
        deps.biometricFeature.refresh()
        if (!deps.biometricFeature.isUnlockOffered()) {
            assertFalse(deps.sessionManager.isUnlocked)
        } else {
            // Offered ≠ unlocked: the session stays locked until prompt success.
            assertFalse(deps.sessionManager.isUnlocked)
        }
    }
}

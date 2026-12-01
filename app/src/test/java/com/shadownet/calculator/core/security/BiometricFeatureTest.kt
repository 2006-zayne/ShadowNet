package com.shadownet.calculator.core.security

import java.security.InvalidKeyException
import java.security.SecureRandom
import javax.crypto.Cipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** In-memory fakes; no Android framework dependencies. */
private class FakeBiometricStore : BiometricCredentialStore {
    var token: BiometricCredentialStore.StoredToken? = null
    var clearCount = 0

    override val isEnabled: Boolean get() = token != null

    override fun save(sealedTokenBase64: String, pinFingerprint: String) {
        token = BiometricCredentialStore.StoredToken(sealedTokenBase64, pinFingerprint)
    }

    override fun load(): BiometricCredentialStore.StoredToken? = token

    override fun clear() {
        token = null
        clearCount++
    }
}

private class FakeKeyGuard : BiometricKeyGuard {
    var keyExists = false
    var deleteCount = 0
    var ensureResult = true

    override val isSupportedApi: Boolean get() = true
    override fun hasKey(): Boolean = keyExists
    override fun ensureKey(): Boolean {
        if (ensureResult) keyExists = true
        return ensureResult
    }

    override fun deleteKey() {
        keyExists = false
        deleteCount++
    }

    override fun newEncryptCipher(): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding")

    override fun newDecryptCipher(sealedToken: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding")

    override fun ivOf(sealedToken: ByteArray): ByteArray =
        sealedToken.copyOfRange(0, AndroidBiometricKeyGuard.GCM_IV_LENGTH)

    override fun ciphertextOf(sealedToken: ByteArray): ByteArray =
        sealedToken.copyOfRange(AndroidBiometricKeyGuard.GCM_IV_LENGTH, sealedToken.size)
}

private class FakePinStore(var verifier: PinVerifier?) : PinCredentialStore {
    override val isEnrolled: Boolean get() = verifier != null
    override fun saveVerifier(verifier: PinVerifier) { this.verifier = verifier }
    override fun loadVerifier(): PinVerifier? = verifier
    override fun clear() { verifier = null }
}

class BiometricFeatureTest {

    private val testPin = "135790"
    private lateinit var store: FakeBiometricStore
    private lateinit var keyGuard: FakeKeyGuard
    private lateinit var pinStore: FakePinStore
    private lateinit var sessionManager: SessionManager
    private var availability = BiometricAvailability.AVAILABLE
    private lateinit var feature: BiometricFeature

    @Before
    fun setUp() {
        store = FakeBiometricStore()
        keyGuard = FakeKeyGuard()
        pinStore = FakePinStore(PinKdf.createVerifier(testPin))
        sessionManager = SessionManager(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )
        availability = BiometricAvailability.AVAILABLE
        feature = BiometricFeature(
            store = store,
            keyGuard = keyGuard,
            pinCredentialStore = pinStore,
            sessionManager = sessionManager,
            availabilityProbe = { availability },
            secureRandom = SecureRandom(),
            ioDispatcher = Dispatchers.Unconfined
        )
    }

    /** Simulates a completed enrollment: store record bound to current PIN. */
    private fun enableBound() {
        val fingerprint = BiometricPinBinding.fingerprint(pinStore.verifier!!)
        store.save("aXY+aXY+aXY=", fingerprint)
        feature.refresh()
    }

    @Test
    fun disabledByDefaultAndNeverOffered() {
        feature.refresh()
        assertFalse(feature.uiState.value.enabled)
        assertFalse(feature.isUnlockOffered())
    }

    @Test
    fun boundCredentialIsOfferedOnlyWhenLockedAndAvailable() {
        enableBound()
        assertTrue(feature.uiState.value.enabled)
        assertTrue(feature.isUnlockOffered())

        sessionManager.unlock()
        assertFalse(feature.isUnlockOffered())
        sessionManager.lock()
        assertTrue(feature.isUnlockOffered())
    }

    @Test
    fun unavailableHardwareNeverOffersUnlock() {
        enableBound()
        availability = BiometricAvailability.NONE_ENROLLED
        assertFalse(feature.isUnlockOffered())
        availability = BiometricAvailability.NO_HARDWARE
        assertFalse(feature.isUnlockOffered())
        availability = BiometricAvailability.UNSUPPORTED_API
        assertFalse(feature.isUnlockOffered())
    }

    @Test
    fun pinChangeRevokesStoredAuthorization() {
        enableBound()
        assertTrue(feature.isUnlockOffered())

        // Simulate re-enrollment / PIN reset: verifier bytes change.
        pinStore.verifier = PinKdf.createVerifier("999999")
        feature.refresh()

        assertFalse(feature.uiState.value.enabled)
        assertFalse(feature.isUnlockOffered())
        assertNull(store.load())
        assertTrue(keyGuard.deleteCount >= 1)
        assertNotNull(feature.uiState.value.notice)
    }

    @Test
    fun missingVerifierRevokesStoredAuthorization() {
        enableBound()
        pinStore.verifier = null
        feature.refresh()
        assertFalse(feature.isUnlockOffered())
        assertNull(store.load())
    }

    @Test
    fun privateDataWipeRevokesEverything() {
        enableBound()
        feature.onPrivateDataWiped()
        assertFalse(feature.uiState.value.enabled)
        assertNull(store.load())
        assertFalse(keyGuard.hasKey())
        assertFalse(feature.isUnlockOffered())
    }

    @Test
    fun explicitDisableRevokesEverything() {
        enableBound()
        feature.disable()
        assertFalse(feature.uiState.value.enabled)
        assertNull(store.load())
        assertFalse(keyGuard.hasKey())
    }

    @Test
    fun verifyPinForEnableRequiresCorrectPin() = runBlocking {
        assertTrue(feature.verifyPinForEnable(testPin))
        assertFalse(feature.verifyPinForEnable("000000"))
        assertFalse(feature.verifyPinForEnable("123"))
        pinStore.verifier = null
        assertFalse(feature.verifyPinForEnable(testPin))
    }

    @Test
    fun pinFingerprintIsStableAndVerifierBound() {
        val v1 = PinKdf.createVerifier("111111")
        val v1again = PinKdf.createVerifier("111111", salt = v1.salt)
        val v2 = PinKdf.createVerifier("222222")

        val f1 = BiometricPinBinding.fingerprint(v1)
        assertEquals(f1, BiometricPinBinding.fingerprint(v1again))
        assertNotEquals(f1, BiometricPinBinding.fingerprint(v2))
        assertEquals(64, f1.length) // SHA-256 hex
    }

    @Test
    fun keyInvalidationDetectionCoversKeystoreFailures() {
        assertTrue(BiometricKeyGuard.isKeyInvalidated(InvalidKeyException("bad")))
        assertTrue(
            BiometricKeyGuard.isKeyInvalidated(
                RuntimeException(InvalidKeyException("nested"))
            )
        )
        assertFalse(BiometricKeyGuard.isKeyInvalidated(IllegalStateException("x")))
    }

    @Test
    fun revocationInvalidatesInFlightAttemptCounter() {
        // revoke() bumps attemptSeq; a second revoke still leaves disabled state.
        enableBound()
        feature.disable()
        feature.disable()
        assertFalse(feature.uiState.value.enabled)
        assertEquals(2, store.clearCount)
    }
}

package com.shadownet.calculator.feature.auth.presentation

import com.shadownet.calculator.core.security.AuthThrottlePolicy
import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.PinKdf
import com.shadownet.calculator.core.security.PinPolicy
import com.shadownet.calculator.core.security.PinVerifier
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.core.security.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** In-memory fakes; no Android dependencies required. */
private class FakePinCredentialStore(
    var enrolledVerifier: PinVerifier? = null,
    var corruptOnLoad: Boolean = false
) : PinCredentialStore {
    override val isEnrolled: Boolean get() = enrolledVerifier != null

    override fun saveVerifier(verifier: PinVerifier) {
        enrolledVerifier = verifier
    }

    override fun loadVerifier(): PinVerifier? =
        if (corruptOnLoad) null else enrolledVerifier

    override fun clear() {
        enrolledVerifier = null
    }
}

private class FakeAuthThrottleStore : AuthThrottleStore {
    override var consecutiveFailures: Int = 0
    override var lockoutUntilElapsedMs: Long = 0L

    override fun recordFailure(nowElapsedMs: Long) {
        consecutiveFailures += 1
        if (consecutiveFailures >= PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF) {
            lockoutUntilElapsedMs = nowElapsedMs +
                AuthThrottlePolicy.backoffMs(consecutiveFailures)
        }
    }

    override fun recordSuccess() {
        consecutiveFailures = 0
        lockoutUntilElapsedMs = 0L
    }

    override fun isLockedOut(nowElapsedMs: Long): Boolean =
        lockoutUntilElapsedMs > nowElapsedMs
}

class PinSetupViewModelTest {

    private lateinit var store: FakePinCredentialStore
    private lateinit var viewModel: PinSetupViewModel

    @Before
    fun setUp() {
        store = FakePinCredentialStore()
        viewModel = PinSetupViewModel(store)
    }

    private fun enterPin(pin: String) {
        pin.forEach { viewModel.onDigitEntered(it.toString()) }
    }

    @Test
    fun invalidLengthShowsInlineErrorAndStaysOnCreate() {
        enterPin("12345")
        viewModel.onContinuePressed()

        val state = viewModel.uiState.value
        assertEquals(PinSetupStep.CREATE, state.step)
        assertNotNull(state.errorMessage)
        assertNull(store.enrolledVerifier)
    }

    @Test
    fun mismatchedConfirmationRecoversToCreateWithError() {
        enterPin("123456")
        viewModel.onContinuePressed()
        assertEquals(PinSetupStep.CONFIRM, viewModel.uiState.value.step)

        enterPin("123457")
        viewModel.onContinuePressed()

        val state = viewModel.uiState.value
        assertEquals(PinSetupStep.CREATE, state.step)
        assertEquals("", state.entry)
        assertNotNull(state.errorMessage)
        assertNull(store.enrolledVerifier)
    }

    @Test
    fun successfulEnrollmentStoresVerifierNotRawPin() {
        enterPin("246810")
        viewModel.onContinuePressed()
        enterPin("246810")
        viewModel.onContinuePressed()

        // KDF runs on a background dispatcher; poll briefly for completion.
        val deadline = System.currentTimeMillis() + 10_000
        while (viewModel.uiState.value.step != PinSetupStep.DONE &&
            System.currentTimeMillis() < deadline
        ) {
            Thread.sleep(25)
        }

        assertEquals(PinSetupStep.DONE, viewModel.uiState.value.step)
        val verifier = store.enrolledVerifier
        assertNotNull(verifier)
        assertEquals(PinPolicy.KDF_ITERATIONS, verifier!!.iterations)
        assertEquals(PinPolicy.HASH_BYTES, verifier.hash.size)
        // The stored verifier must not contain the raw PIN anywhere.
        assertFalse(verifier.hash.contentEquals("246810".toByteArray()))
    }

    @Test
    fun entryIsCappedAtMaxPinLength() {
        "1234567890123".forEach { viewModel.onDigitEntered(it.toString()) }
        assertEquals(PinPolicy.MAX_PIN_LENGTH, viewModel.uiState.value.entry.length)
    }

    @Test
    fun alreadyEnrolledBlocksNewSetup() {
        store.enrolledVerifier = PinKdf.createVerifier("999999")
        val vm = PinSetupViewModel(store)
        vm.onDigitEntered("1")
        assertEquals("", vm.uiState.value.entry)
        assertNotNull(vm.uiState.value.errorMessage)
    }
}

class PinEntryViewModelTest {

    private val testPin = "135790"

    private lateinit var credentialStore: FakePinCredentialStore
    private lateinit var throttleStore: FakeAuthThrottleStore
    private lateinit var sessionManager: SessionManager
    private var nowMs: Long = 1_000_000L

    private fun viewModel(
        verify: suspend (String, PinVerifier) -> Boolean = { pin, verifier ->
            PinKdf.verify(pin, verifier)
        }
    ): PinEntryViewModel = PinEntryViewModel(
        pinCredentialStore = credentialStore,
        authThrottleStore = throttleStore,
        sessionManager = sessionManager,
        elapsedRealtimeMs = { nowMs },
        ioDispatcher = Dispatchers.Unconfined,
        lockoutTickMs = 5L,
        verifyCredential = verify
    )

    @Before
    fun setUp() {
        credentialStore = FakePinCredentialStore(
            enrolledVerifier = PinKdf.createVerifier(testPin)
        )
        throttleStore = FakeAuthThrottleStore()
        sessionManager = SessionManager(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )
        nowMs = 1_000_000L
    }

    private fun PinEntryViewModel.enterPin(pin: String) {
        pin.forEach { onDigitEntered(it.toString()) }
    }

    private fun await(timeoutMs: Long = 10_000, predicate: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        return predicate()
    }

    @Test
    fun correctPinUnlocksSessionAndClearsThrottle() {
        val vm = viewModel()
        throttleStore.recordFailure(nowMs) // pre-existing failure count
        throttleStore.recordFailure(nowMs)

        vm.enterPin(testPin)
        vm.onVerifyPressed()

        assertTrue(await { sessionManager.state.value == SessionState.UNLOCKED })
        assertEquals(0, throttleStore.consecutiveFailures)
        // Success keeps the digits briefly so the green feedback is visible.
        assertEquals(PinEntryFeedback.SUCCESS, vm.uiState.value.feedback)
        assertNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun incorrectPinShowsGenericErrorAndClearsEntry() {
        val vm = viewModel()
        vm.enterPin("000000")
        vm.onVerifyPressed()

        assertTrue(await { vm.uiState.value.errorMessage == "Incorrect PIN." })
        // The red feedback holds the entry briefly, then it clears for retry.
        assertTrue(await { vm.uiState.value.entry == "" })
        assertEquals(PinEntryFeedback.NONE, vm.uiState.value.feedback)
        assertEquals(SessionState.LOCKED, sessionManager.state.value)
        assertEquals(1, throttleStore.consecutiveFailures)
    }

    @Test
    fun completePinAutoVerifiesWithoutButtonPress() {
        val vm = viewModel()
        vm.enterPin(testPin)
        // No onVerifyPressed(): the 6-digit entry auto-submits after the pause.
        assertTrue(await { sessionManager.state.value == SessionState.UNLOCKED })
        assertEquals(PinEntryFeedback.SUCCESS, vm.uiState.value.feedback)
    }

    @Test
    fun repeatedFailuresTriggerPersistentLockoutWithCountdown() {
        val vm = viewModel()

        repeat(PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF) {
            vm.enterPin("000000")
            vm.onVerifyPressed()
            assertTrue(await { !vm.uiState.value.isVerifying })
        }

        val state = vm.uiState.value
        assertTrue(state.isLockedOut)
        assertTrue(state.lockoutSecondsRemaining > 0)
        // Persisted lockout survives a fresh ViewModel (process-death equivalent).
        val restarted = viewModel()
        assertTrue(restarted.uiState.value.isLockedOut)

        // Advancing the clock past the backoff clears the lockout.
        nowMs += AuthThrottlePolicy.backoffMs(PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF) + 1_000
        val afterExpiry = viewModel()
        assertFalse(afterExpiry.uiState.value.isLockedOut)
    }

    @Test
    fun verifyRejectedWhileLockedOut() {
        val vm = viewModel()
        repeat(PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF + 1) {
            vm.enterPin("000000")
            vm.onVerifyPressed()
            assertTrue(await { !vm.uiState.value.isVerifying })
        }
        val failuresBefore = throttleStore.consecutiveFailures
        vm.enterPin(testPin)
        vm.onVerifyPressed()
        // Locked out: submission is a no-op; failure count must not grow.
        assertEquals(failuresBefore, throttleStore.consecutiveFailures)
    }

    @Test
    fun corruptCredentialIsBlockedRecoveryState() {
        credentialStore.corruptOnLoad = true
        val vm = viewModel()

        assertFalse(vm.credentialReady.value)
        assertNotNull(vm.uiState.value.errorMessage)
        vm.enterPin(testPin)
        vm.onVerifyPressed()
        // No verification attempted, session stays locked.
        assertEquals(SessionState.LOCKED, sessionManager.state.value)
        assertEquals(0, throttleStore.consecutiveFailures)
    }

    @Test
    fun unenrolledShowsBlockedState() {
        credentialStore.enrolledVerifier = null
        val vm = viewModel()
        assertFalse(vm.credentialReady.value)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun shortPinRejectedBeforeVerification() {
        val vm = viewModel()
        vm.enterPin("123")
        vm.onVerifyPressed()
        assertNotNull(vm.uiState.value.errorMessage)
        assertEquals(0, throttleStore.consecutiveFailures)
    }
}

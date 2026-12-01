package com.shadownet.calculator.feature.auth.presentation

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import com.shadownet.calculator.core.security.AuthThrottlePolicy
import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.PinKdf
import com.shadownet.calculator.core.security.PinPolicy
import com.shadownet.calculator.core.security.PinVerifier
import com.shadownet.calculator.core.security.SessionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pause after the 6th/7th digit before auto-verifying (allows 7–8 digit PINs). */
private const val AUTO_VERIFY_DELAY_MS = 700L

/** How long the red failure feedback stays visible before the entry clears. */
private const val FAILURE_FEEDBACK_MS = 900L

/**
 * ViewModel for PIN authentication (route `auth`).
 *
 * Security contract:
 * - Verifies the entered PIN against the sealed [PinVerifier] via [PinKdf]; the
 *   expensive PBKDF2 derivation runs on [ioDispatcher], off the UI thread.
 * - Failures are recorded in [AuthThrottleStore] (persistent exponential backoff);
 *   the UI shows a generic "Incorrect PIN" message and a lockout countdown.
 * - Success calls `recordSuccess()` and `sessionManager.unlock()`; navigation is
 *   driven by the screen observing [SessionManager.state].
 * - Corrupt or unreadable credentials are a locked recovery condition: the screen
 *   explains the state and offers only "Return to calculator". Re-enrollment is
 *   never offered silently because it could orphan existing private data.
 * - Duplicate submissions are rejected while a verification is in flight, and
 *   stale results are discarded via a generation counter.
 */
class PinEntryViewModel(
    private val pinCredentialStore: PinCredentialStore,
    private val authThrottleStore: AuthThrottleStore,
    private val sessionManager: SessionManager,
    private val elapsedRealtimeMs: () -> Long = { SystemClock.elapsedRealtime() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val lockoutTickMs: Long = 1_000L,
    private val verifyCredential: suspend (String, PinVerifier) -> Boolean = { pin, verifier ->
        PinKdf.verify(pin, verifier)
    }
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _uiState = MutableStateFlow(PinEntryUiState())
    val uiState: StateFlow<PinEntryUiState> = _uiState.asStateFlow()

    /**
     * False while credentials are missing/corrupt so the pad can be disabled.
     * Lockout and in-flight verification are already exposed via [uiState].
     */
    private val _credentialReady = MutableStateFlow(false)
    val credentialReady: StateFlow<Boolean> = _credentialReady.asStateFlow()

    private var verifier: PinVerifier? = null
    private var credentialBlockedMessage: String? = null
    private var verifyJob: Job? = null
    private var verifyGeneration = 0
    private var lockoutJob: Job? = null
    private var autoVerifyJob: Job? = null

    init {
        when {
            !pinCredentialStore.isEnrolled -> {
                credentialBlockedMessage =
                    "No private PIN is set up on this device."
            }
            else -> {
                verifier = pinCredentialStore.loadVerifier()
                if (verifier == null) {
                    credentialBlockedMessage =
                        "Your private PIN could not be read on this device. " +
                            "Your private data has not been deleted, but it cannot be opened right now."
                } else {
                    _credentialReady.value = true
                }
            }
        }
        if (credentialBlockedMessage != null) {
            _uiState.update { it.copy(errorMessage = credentialBlockedMessage) }
        }
        refreshLockoutState()
    }

    fun onDigitEntered(digit: String) {
        val state = _uiState.value
        if (!canAcceptInput(state)) return
        // A fresh keystroke during the red failure flash starts a new attempt.
        val base = if (state.feedback == PinEntryFeedback.FAILURE) {
            ""
        } else {
            state.entry
        }
        if (base.length >= PinPolicy.MAX_PIN_LENGTH) return
        _uiState.update {
            it.copy(
                entry = base + digit,
                errorMessage = null,
                feedback = PinEntryFeedback.NONE
            )
        }
        scheduleAutoVerify()
    }

    fun onDeletePressed() {
        val state = _uiState.value
        if (!canAcceptInput(state)) return
        autoVerifyJob?.cancel()
        autoVerifyJob = null
        if (state.feedback == PinEntryFeedback.FAILURE) {
            _uiState.update {
                it.copy(entry = "", feedback = PinEntryFeedback.NONE)
            }
            return
        }
        if (state.entry.isEmpty()) return
        _uiState.update {
            it.copy(entry = it.entry.dropLast(1), errorMessage = null)
        }
    }

    /**
     * Auto-submits once the entry is a complete PIN. Eight digits verify
     * immediately; 6–7 digits verify after a short pause so users can keep
     * typing toward the maximum length. The pause re-checks that the entry is
     * unchanged so extra digits cancel the pending attempt.
     */
    private fun scheduleAutoVerify() {
        autoVerifyJob?.cancel()
        autoVerifyJob = null
        val state = _uiState.value
        if (!canAcceptInput(state)) return
        when (state.entry.length) {
            PinPolicy.MAX_PIN_LENGTH -> submitPin()
            in PinPolicy.MIN_PIN_LENGTH until PinPolicy.MAX_PIN_LENGTH -> {
                val snapshot = state.entry
                autoVerifyJob = scope.launch {
                    delay(AUTO_VERIFY_DELAY_MS)
                    val current = _uiState.value
                    if (current.entry == snapshot &&
                        current.feedback == PinEntryFeedback.NONE &&
                        canAcceptInput(current)
                    ) {
                        submitPin()
                    }
                }
            }
        }
    }

    /** Explicit verify action (button). Rejects duplicates and locked-out submissions. */
    fun onVerifyPressed() {
        autoVerifyJob?.cancel()
        autoVerifyJob = null
        submitPin()
    }

    private fun submitPin() {
        val state = _uiState.value
        val currentVerifier = verifier
        if (currentVerifier == null || credentialBlockedMessage != null) return
        if (state.isVerifying) return
        if (state.isLockedOut) {
            refreshLockoutState()
            return
        }
        val pin = state.entry
        if (!PinPolicy.isValidPin(pin)) {
            _uiState.update {
                it.copy(errorMessage = "Enter your ${PinPolicy.MIN_PIN_LENGTH} to ${PinPolicy.MAX_PIN_LENGTH} digit PIN.")
            }
            return
        }

        val generation = ++verifyGeneration
        _uiState.update { it.copy(isVerifying = true, errorMessage = null, feedback = PinEntryFeedback.NONE) }
        verifyJob = scope.launch {
            val correct = try {
                verifyCredential(pin, currentVerifier)
            } catch (_: Exception) {
                false
            }
            if (generation != verifyGeneration) return@launch
            if (correct) {
                authThrottleStore.recordSuccess()
                sessionManager.unlock()
                // Keep the digits so the green feedback is visible during navigation.
                _uiState.update {
                    it.copy(isVerifying = false, feedback = PinEntryFeedback.SUCCESS)
                }
            } else {
                authThrottleStore.recordFailure(elapsedRealtimeMs())
                val lockedOut = authThrottleStore.isLockedOut(elapsedRealtimeMs())
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        feedback = PinEntryFeedback.FAILURE,
                        errorMessage = "Incorrect PIN.",
                        isLockedOut = lockedOut,
                        lockoutSecondsRemaining = if (lockedOut) {
                            secondsRemaining()
                        } else {
                            0
                        }
                    )
                }
                if (lockedOut) startLockoutTicker()
                // Clear the red entry shortly after so it does not linger.
                scope.launch {
                    delay(FAILURE_FEEDBACK_MS)
                    _uiState.update { current ->
                        if (current.feedback == PinEntryFeedback.FAILURE &&
                            !current.isLockedOut
                        ) {
                            current.copy(entry = "", feedback = PinEntryFeedback.NONE)
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    private fun canAcceptInput(state: PinEntryUiState): Boolean =
        _credentialReady.value &&
            !state.isVerifying &&
            !state.isLockedOut

    private fun secondsRemaining(): Int {
        val remainingMs = AuthThrottlePolicy.remainingLockoutMs(
            authThrottleStore.lockoutUntilElapsedMs,
            elapsedRealtimeMs()
        )
        return ((remainingMs + 999L) / 1_000L).toInt()
    }

    private fun refreshLockoutState() {
        val lockedOut = authThrottleStore.isLockedOut(elapsedRealtimeMs())
        _uiState.update {
            it.copy(
                isLockedOut = lockedOut,
                lockoutSecondsRemaining = if (lockedOut) secondsRemaining() else 0
            )
        }
        if (lockedOut) startLockoutTicker()
    }

    /**
     * Ticks the visible countdown once per [lockoutTickMs] until the persisted
     * lockout expires. Bounded by the initial remaining time so a frozen test clock
     * cannot spin forever; re-checks the store each tick for correctness.
     */
    private fun startLockoutTicker() {
        if (lockoutJob?.isActive == true) return
        val initialRemainingMs = AuthThrottlePolicy.remainingLockoutMs(
            authThrottleStore.lockoutUntilElapsedMs,
            elapsedRealtimeMs()
        )
        if (initialRemainingMs <= 0L) return
        val maxTicks = (initialRemainingMs / lockoutTickMs).toInt() + 2
        lockoutJob = scope.launch {
            var ticks = 0
            while (ticks < maxTicks) {
                delay(lockoutTickMs)
                ticks++
                val remainingMs = AuthThrottlePolicy.remainingLockoutMs(
                    authThrottleStore.lockoutUntilElapsedMs,
                    elapsedRealtimeMs()
                )
                if (remainingMs <= 0L) {
                    _uiState.update {
                        it.copy(isLockedOut = false, lockoutSecondsRemaining = 0)
                    }
                    return@launch
                }
                _uiState.update {
                    it.copy(lockoutSecondsRemaining = ((remainingMs + 999L) / 1_000L).toInt())
                }
            }
        }
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}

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
        if (state.entry.length >= PinPolicy.MAX_PIN_LENGTH) return
        _uiState.update {
            it.copy(entry = it.entry + digit, errorMessage = null)
        }
    }

    fun onDeletePressed() {
        val state = _uiState.value
        if (!canAcceptInput(state)) return
        if (state.entry.isEmpty()) return
        _uiState.update {
            it.copy(entry = it.entry.dropLast(1), errorMessage = null)
        }
    }

    /** Explicit verify action. Rejects duplicates and locked-out submissions. */
    fun onVerifyPressed() {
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
        _uiState.update { it.copy(isVerifying = true, errorMessage = null) }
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
                _uiState.update { it.copy(isVerifying = false, entry = "") }
            } else {
                authThrottleStore.recordFailure(elapsedRealtimeMs())
                val lockedOut = authThrottleStore.isLockedOut(elapsedRealtimeMs())
                _uiState.update {
                    it.copy(
                        isVerifying = false,
                        entry = "",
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

package com.shadownet.calculator.core.security

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Protected-session state. This is the single authority for "is the private area
 * unlocked". Navigation guards and data access must consult this, never UI flags.
 */
enum class SessionState {
    /** No authenticated session. Protected content must not be composed. */
    LOCKED,

    /** An authenticated session is active. */
    UNLOCKED
}

/**
 * Host-level session authority.
 *
 * Lifecycle contract (frozen):
 * - Starts LOCKED on every process start.
 * - [unlock] transitions to UNLOCKED after a successful PIN verification (callers must
 *   verify the PIN first; this class does not verify credentials itself).
 * - [lock] returns to LOCKED immediately and cancels the idle timer.
 * - [onAppBackgrounded] locks immediately when [PinPolicy.LOCK_ON_BACKGROUND] is true.
 * - [onAppForegrounded] does not auto-unlock; the user must re-authenticate.
 * - [noteUserInteraction] resets the idle timer; after
 *   [PinPolicy.IDLE_LOCK_TIMEOUT_MS] without interaction the session locks.
 *
 * The session manager holds no PIN, verifier or protected content.
 */
class SessionManager(
    private val scope: CoroutineScope,
    private val policy: SessionPolicy = SessionPolicy()
) {

    data class SessionPolicy(
        val idleLockTimeoutMs: Long = PinPolicy.IDLE_LOCK_TIMEOUT_MS,
        val lockOnBackground: Boolean = PinPolicy.LOCK_ON_BACKGROUND
    )

    private val _state = MutableStateFlow(SessionState.LOCKED)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private var idleJob: Job? = null

    val isUnlocked: Boolean get() = _state.value == SessionState.UNLOCKED

    /** Call only after credential verification has succeeded. */
    fun unlock() {
        _state.value = SessionState.UNLOCKED
        resetIdleTimer()
    }

    fun lock() {
        idleJob?.cancel()
        idleJob = null
        _state.value = SessionState.LOCKED
    }

    fun onAppBackgrounded() {
        if (policy.lockOnBackground) lock()
    }

    fun onAppForegrounded() {
        // Intentionally does not unlock. If a session survived (lockOnBackground=false
        // configurations), the idle timer resumes.
        if (isUnlocked) resetIdleTimer()
    }

    fun noteUserInteraction() {
        if (isUnlocked) resetIdleTimer()
    }

    private fun resetIdleTimer() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(policy.idleLockTimeoutMs)
            lock()
        }
    }
}

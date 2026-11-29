package com.shadownet.calculator.core.security

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistence boundary for failed-authentication throttling state.
 * Values are non-secret counters/timestamps and may be stored in plain preferences.
 */
interface AuthThrottleStore {
    var consecutiveFailures: Int
    var lockoutUntilElapsedMs: Long

    fun recordFailure(nowElapsedMs: Long)
    fun recordSuccess()
    fun isLockedOut(nowElapsedMs: Long): Boolean
}

/**
 * SharedPreferences-backed throttle state. Survives process death so throttling cannot
 * be reset by killing the app.
 */
class SharedPreferencesAuthThrottleStore(context: Context) : AuthThrottleStore {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var consecutiveFailures: Int
        get() = prefs.getInt(KEY_FAILURES, 0)
        set(value) = prefs.edit().putInt(KEY_FAILURES, value).apply()

    override var lockoutUntilElapsedMs: Long
        get() = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        set(value) = prefs.edit().putLong(KEY_LOCKOUT_UNTIL, value).apply()

    override fun recordFailure(nowElapsedMs: Long) {
        consecutiveFailures += 1
        if (consecutiveFailures >= PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF) {
            val delay = AuthThrottlePolicy.backoffMs(consecutiveFailures)
            lockoutUntilElapsedMs = nowElapsedMs + delay
        }
    }

    override fun recordSuccess() {
        consecutiveFailures = 0
        lockoutUntilElapsedMs = 0L
    }

    override fun isLockedOut(nowElapsedMs: Long): Boolean =
        lockoutUntilElapsedMs > nowElapsedMs

    private companion object {
        const val PREFS_NAME = "shadownet_auth_throttle"
        const val KEY_FAILURES = "consecutive_failures"
        const val KEY_LOCKOUT_UNTIL = "lockout_until_elapsed_ms"
    }
}

/**
 * Pure backoff computation, JVM-testable.
 * Delay grows exponentially from [PinPolicy.BASE_BACKOFF_MS] and is capped at
 * [PinPolicy.MAX_BACKOFF_MS].
 */
object AuthThrottlePolicy {
    fun backoffMs(failureCount: Int): Long {
        if (failureCount < PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF) return 0L
        val exponent = (failureCount - PinPolicy.MAX_ATTEMPTS_BEFORE_BACKOFF).coerceAtMost(16)
        val raw = PinPolicy.BASE_BACKOFF_MS shl exponent
        return raw.coerceAtMost(PinPolicy.MAX_BACKOFF_MS)
    }

    /** Remaining lockout in ms, or 0 when not locked out. */
    fun remainingLockoutMs(lockoutUntilElapsedMs: Long, nowElapsedMs: Long): Long =
        (lockoutUntilElapsedMs - nowElapsedMs).coerceAtLeast(0L)
}

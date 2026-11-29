package com.shadownet.calculator.feature.auth.presentation

import com.shadownet.calculator.core.security.PinPolicy

/** Steps of the PIN creation flow (Agent 02). */
enum class PinSetupStep { CREATE, CONFIRM, DONE }

/** UI state for PIN creation + confirmation (single ViewModel, two routes). */
data class PinSetupUiState(
    val step: PinSetupStep = PinSetupStep.CREATE,
    /** Current digits entered on the active step. Never logged or persisted raw. */
    val entry: String = "",
    val isSubmitting: Boolean = false,
    /** Inline, non-sensitive error text (e.g. "PINs did not match"). */
    val errorMessage: String? = null
) {
    /** True when entry length reached PIN length; UI may auto-advance. */
    val isEntryComplete: Boolean
        get() = entry.length >= PinPolicy.MIN_PIN_LENGTH
}

/** UI state for PIN authentication (Agent 02). */
data class PinEntryUiState(
    val entry: String = "",
    val isVerifying: Boolean = false,
    val isLockedOut: Boolean = false,
    /** Seconds remaining when locked out; 0 when not locked out. */
    val lockoutSecondsRemaining: Int = 0,
    /** Generic failure text. Must never reveal whether a PIN exists or partial correctness. */
    val errorMessage: String? = null
) {
    val isEntryComplete: Boolean
        get() = entry.length >= PinPolicy.MIN_PIN_LENGTH
}

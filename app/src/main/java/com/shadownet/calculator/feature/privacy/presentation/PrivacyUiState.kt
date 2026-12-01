package com.shadownet.calculator.feature.privacy.presentation

import com.shadownet.calculator.core.designsystem.theme.ThemeMode

/** UI state for the privacy settings screen (Agent 05). */
data class PrivacySettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Whether the PIN credential is enrolled (always true inside protected area). */
    val isPinEnrolled: Boolean = true,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val deletionConfirmed: Boolean = false,
    /** SNET-07.2: biometric PIN-confirmation dialog is visible. */
    val biometricPinConfirmVisible: Boolean = false,
    /**
     * Monotonic nonce; increments each time the PIN gate passes so the screen
     * can launch the BiometricPrompt enrollment exactly once per verification.
     */
    val biometricPromptRequestNonce: Int = 0,
    /** Inline error for the biometric PIN dialog (never reveals correctness detail). */
    val biometricPinError: String? = null
)

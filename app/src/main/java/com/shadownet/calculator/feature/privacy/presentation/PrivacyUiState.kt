package com.shadownet.calculator.feature.privacy.presentation

import com.shadownet.calculator.core.designsystem.theme.ThemeMode

/** UI state for the privacy settings screen (Agent 05). */
data class PrivacySettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Whether the PIN credential is enrolled (always true inside protected area). */
    val isPinEnrolled: Boolean = true,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val deletionConfirmed: Boolean = false
)

package com.shadownet.calculator.feature.alerts.presentation

import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.domain.TrustedContact

/** UI state for alert setup (recipient + message composition). */
data class AlertSetupUiState(
    val isLoading: Boolean = true,
    val contacts: List<TrustedContact> = emptyList(),
    val selectedContactIds: Set<String> = emptySet(),
    val message: String = "",
    val validationError: String? = null
) {
    val selectedContacts: List<TrustedContact>
        get() = contacts.filter { it.id in selectedContactIds }

    val canProceed: Boolean
        get() = selectedContactIds.isNotEmpty() &&
            message.isNotBlank() &&
            message.length <= com.shadownet.calculator.feature.alerts.domain.AlertMessage.MAX_LENGTH
}

/** UI state for the alert confirmation screen. */
data class AlertConfirmUiState(
    val recipients: List<TrustedContact> = emptyList(),
    val message: String = "",
    val isSending: Boolean = false
)

/** UI state for delivery/status display. */
data class AlertStatusUiState(
    val latestRecord: AlertRecord? = null,
    val history: List<AlertRecord> = emptyList(),
    val isLoading: Boolean = true
) {
    /** Human-readable, honest status text. Must always mark simulation as simulation. */
    val statusLabel: String
        get() = when (latestRecord?.state) {
            AlertState.DRAFT -> "Draft"
            AlertState.PREPARING -> "Preparing"
            AlertState.QUEUED -> "Queued — will send when you confirm"
            AlertState.SENDING -> "Sending (simulated)"
            AlertState.SIMULATED_DELIVERED -> "Simulated delivery completed — no real alert was sent"
            AlertState.FAILED -> "Failed — ${latestRecord?.lastError ?: "unknown error"}"
            AlertState.CANCELLED -> "Cancelled"
            null -> "No alerts yet"
        }
}

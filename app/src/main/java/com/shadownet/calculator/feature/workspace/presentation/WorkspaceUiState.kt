package com.shadownet.calculator.feature.workspace.presentation

/**
 * Dashboard snapshot for the private workspace (Agent 03 renders; data is assembled
 * by the workspace ViewModel from the feature repositories).
 */
data class WorkspaceUiState(
    val isLoading: Boolean = true,
    val trustedContactCount: Int = 0,
    val journalEntryCount: Int = 0,
    val pendingAlertCount: Int = 0,
    val lastAlertStateLabel: String? = null,
    val errorMessage: String? = null,
    /** SNET-07: encrypted vault item count. */
    val evidenceCount: Int = 0,
    /** SNET-07: total encrypted vault bytes. */
    val evidenceBytes: Long = 0
)

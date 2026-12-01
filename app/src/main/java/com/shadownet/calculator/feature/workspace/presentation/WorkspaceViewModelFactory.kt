package com.shadownet.calculator.feature.workspace.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository

/**
 * Factory for [WorkspaceViewModel].
 *
 * The three repository interfaces are owned by other features (contacts = Agent 04,
 * journal/resources = Agent 05, alerts = Agent 04). The integration agent supplies
 * concrete instances — typically backed by [com.shadownet.calculator.core.security.SecureStore]
 * — at the navigation destination. This factory deliberately lives in the workspace
 * package so feature boundaries stay clean: the workspace never imports another
 * feature's presentation or data-implementation code.
 */
class WorkspaceViewModelFactory(
    private val trustedContactRepository: TrustedContactRepository,
    private val incidentJournalRepository: IncidentJournalRepository,
    private val pendingAlertStore: PendingAlertStore,
    private val evidenceRepository: EvidenceRepository? = null
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(WorkspaceViewModel::class.java)) {
            "Unsupported ViewModel class: ${modelClass.name}"
        }
        @Suppress("UNCHECKED_CAST")
        return WorkspaceViewModel(
            trustedContactRepository,
            incidentJournalRepository,
            pendingAlertStore,
            evidenceRepository = evidenceRepository
        ) as T
    }
}

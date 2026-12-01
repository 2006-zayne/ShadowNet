package com.shadownet.calculator.feature.journal.presentation

import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.journal.domain.EntryValidation
import com.shadownet.calculator.feature.journal.domain.IncidentEntry

/** UI state for the journal list screen. */
data class JournalUiState(
    val isLoading: Boolean = true,
    val entries: List<IncidentEntry> = emptyList(),
    val errorMessage: String? = null
) {
    val isEmpty: Boolean get() = !isLoading && entries.isEmpty()
}

/** UI state for create/edit entry. `entryId == null` means create mode. */
data class EntryEditorUiState(
    val entryId: String? = null,
    val title: String = "",
    val notes: String = "",
    /** Epoch millis chosen via date/time picker; 0 until chosen. */
    val occurredAtEpochMs: Long = 0L,
    val validation: EntryValidation = EntryValidation.Valid,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val isSaved: Boolean = false,
    /** Vault evidence available for attachment (existing entries only). */
    val vaultEvidence: List<EvidenceItem> = emptyList(),
    /** Evidence IDs currently associated with this entry. */
    val attachedEvidenceIds: Set<String> = emptySet(),
    val showAttachDialog: Boolean = false
)

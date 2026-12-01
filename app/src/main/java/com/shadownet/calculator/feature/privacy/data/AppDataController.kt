package com.shadownet.calculator.feature.privacy.data

/**
 * Boundary for privacy controls and private-data deletion (Agent 05).
 *
 * Implementations must perform REAL deletion — not UI-only clearing. Deleting all
 * private data removes: trusted contacts, alert records/queue, journal entries,
 * the PIN credential (forcing re-enrollment), throttle state, and secure-store
 * contents. The calculator history and theme preference are public-surface data and
 * are handled separately (see contract doc 11).
 */
interface AppDataController {

    /** What a full private-data wipe covers, for confirmation dialogs. */
    data class DeletionSummary(
        val contactCount: Int,
        val alertCount: Int,
        val journalCount: Int,
        val evidenceCount: Int = 0
    )

    suspend fun deletionSummary(): DeletionSummary

    /** Deletes all private data and locks the session. Returns after completion. */
    suspend fun deleteAllPrivateData()

    /** Deletes only the journal entries. */
    suspend fun deleteAllJournalEntries()
}

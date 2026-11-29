package com.shadownet.calculator.feature.journal.data

import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.flow.Flow

/**
 * Persistence boundary for the private incident journal.
 *
 * Implementation (Agent 05): serialize entries as JSON into the shared
 * [com.shadownet.calculator.core.security.SecureStore] (encrypted at rest,
 * Keystore-wrapped key). Entries must never appear in plaintext preferences,
 * logs, backups or exported files. The store must fail closed on decrypt errors.
 *
 * Deletion semantics: [delete] and [deleteAll] must remove ciphertext permanently
 * (no tombstones retained).
 */
interface IncidentJournalRepository {
    fun observeEntries(): Flow<List<IncidentEntry>>
    suspend fun get(id: String): IncidentEntry?
    suspend fun upsert(entry: IncidentEntry)
    suspend fun delete(id: String)
    suspend fun deleteAll()
}

package com.shadownet.calculator.feature.evidence.data

import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.EvidenceUsage
import com.shadownet.calculator.feature.evidence.domain.IntegrityVerification
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow

/** Input for committing new plaintext content into the encrypted vault. */
data class EvidenceStoreRequest(
    val type: EvidenceType,
    val source: EvidenceSource,
    val title: String,
    val description: String = "",
    val originalFileName: String? = null,
    val mimeType: String,
    /** Wall-clock capture/record time for camera/mic sources (ms). */
    val eventAtEpochMs: Long = System.currentTimeMillis(),
    /** Provider-supplied timestamp for imports, when available (ms). */
    val sourceTimestampEpochMs: Long? = null,
    val durationMs: Long? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val journalEntryIds: List<String> = emptyList(),
    /**
     * Plaintext source. Exactly one of [inputStream] or [plaintextFile] must
     * be set. When [plaintextFile] is set the repository deletes it after a
     * successful commit (it is an app-private staging temp, never user data).
     */
    val inputStream: InputStream? = null,
    val plaintextFile: File? = null
)

/**
 * Persistence boundary for the encrypted evidence vault.
 *
 * Contract highlights:
 * - All mutating/reading operations except [deleteAll] require an unlocked
 *   protected session when a [com.shadownet.calculator.core.security.SessionManager]
 *   is wired; they fail closed otherwise.
 * - [storeEvidence] is atomic: plaintext is streamed through the authenticated
 *   container into staging, fsynced, atomically renamed, and only then is the
 *   encrypted metadata committed. Interruption at any point leaves either no
 *   record or an orphan that startup cleanup removes — never a half-saved item.
 * - [materialize] returns an app-private plaintext temp file for playback /
 *   preview. Callers MUST release it via [releaseMaterialized] (or rely on
 *   session-lock cleanup) — plaintext playback files are never persistent.
 * - [delete] removes ciphertext + metadata and all journal associations.
 *   [deleteAll] is the privacy-wipe path and additionally destroys the vault
 *   key wrap and cancels in-flight operations.
 */
interface EvidenceRepository {

    /** Live inventory, sorted newest-first. Empty until first load. */
    fun observeInventory(): Flow<List<EvidenceItem>>

    suspend fun get(id: String): EvidenceItem?

    suspend fun usage(): EvidenceUsage

    /** Commits new evidence. Throws on IO/crypto failure; nothing partial persists. */
    suspend fun storeEvidence(request: EvidenceStoreRequest): EvidenceItem

    suspend fun updateDetails(id: String, title: String, description: String)

    /** Adds/removes a journal-entry association on the evidence record. */
    suspend fun attachToJournal(evidenceId: String, journalEntryId: String)
    suspend fun detachFromJournal(evidenceId: String, journalEntryId: String)

    /** Journal entries (by id) currently associated with [evidenceId]. */
    suspend fun journalAssociations(evidenceId: String): List<String>

    /** Full authenticated decrypt-and-hash pass; updates stored integrity state. */
    suspend fun verifyIntegrity(id: String): IntegrityVerification

    /**
     * Decrypts the blob to an app-private temp file and returns it. The caller
     * owns cleanup via [releaseMaterialized]. Fails if the session is locked or
     * the ciphertext does not authenticate.
     */
    suspend fun materialize(id: String): File

    fun releaseMaterialized(file: File)

    /** Streams decrypted plaintext to [out] (explicit user-initiated export). */
    suspend fun export(id: String, out: OutputStream)

    suspend fun delete(id: String)

    /** Privacy-wipe path: cancels in-flight ops, deletes everything, destroys key wrap. */
    suspend fun deleteAll()

    /** Number of in-flight commit/materialize/export operations (tests/diagnostics). */
    fun activeOperationCount(): Int

    /** Drops the in-memory inventory snapshot after an external secure-store wipe. */
    fun invalidateCache()
}

package com.shadownet.calculator.feature.privacy.data

import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import kotlinx.coroutines.flow.first

/**
 * Real [AppDataController] implementation.
 *
 * Deletion coverage for [deleteAllPrivateData]:
 * 1. Session is locked FIRST so the protected area is invalidated immediately.
 * 2. Agent 04's alert pipeline is asked to cancel/invalidate pending operations via
 *    the optional [alertCancellation] hook (wired by the composition root).
 * 3. Journal entries are deleted through [IncidentJournalRepository.deleteAll],
 *    which also arms the repository's stale-write guard.
 * 4. Trusted contacts are removed one-by-one (the repository contract has no
 *    bulk delete) and alert records are cleared via [PendingAlertStore.clear].
 * 5. The PIN credential and auth-throttle state are reset.
 * 6. [SecureStore.clear] removes every remaining encrypted record as a catch-all.
 * 7. Observable repository state is re-read and verified empty; any failure is
 *    reported — success is never claimed when a required step failed.
 *
 * Calculator history and theme preference are public-surface data and are NOT
 * touched here.
 */
class SecureStoreAppDataController(
    private val secureStore: SecureStore,
    private val sessionManager: SessionManager,
    private val pinCredentialStore: PinCredentialStore,
    private val authThrottleStore: AuthThrottleStore,
    private val journalRepository: IncidentJournalRepository,
    private val trustedContactRepository: TrustedContactRepository? = null,
    private val pendingAlertStore: PendingAlertStore? = null,
    /**
     * Evidence vault (SNET-07). [deleteAll] cancels in-flight capture/import/
     * playback operations, deletes encrypted blobs + metadata + playback temps
     * and destroys the vault key wrap. Optional so older wirings still compile.
     */
    private val evidenceRepository: EvidenceRepository? = null,
    /**
     * Optional hook for Agent 04's alert workflow to cancel or invalidate pending
     * alert operations before records are cleared. Invoked once per wipe.
     */
    private val alertCancellation: (suspend () -> Unit)? = null,
    /**
     * Optional hook invoked after [SecureStore.clear] so repository instances
     * shared with feature screens drop their in-memory snapshots (e.g.
     * `SecureStoreTrustedContactRepository.invalidate()`,
     * `SecureStorePendingAlertStore.invalidate()`). Without it, a live
     * repository could keep emitting pre-wipe state or rewrite wiped keys.
     */
    private val cacheInvalidation: (suspend () -> Unit)? = null,
    /**
     * Optional hook for additional private-data teardown that is not part of
     * [SecureStore] or the credential stores — e.g. SNET-07.2 biometric
     * authorization (sealed unlock token + auth-bound Keystore key). Invoked
     * once per wipe after the credential stores are cleared.
     */
    private val privateDataCleanup: (suspend () -> Unit)? = null
) : AppDataController {

    override suspend fun deletionSummary(): AppDataController.DeletionSummary {
        val contacts = runCatching {
            trustedContactRepository?.observeContacts()?.first()?.size ?: 0
        }.getOrDefault(0)
        val alerts = runCatching {
            pendingAlertStore?.observeRecords()?.first()?.size ?: 0
        }.getOrDefault(0)
        val journal = runCatching {
            journalRepository.observeEntries().first().size
        }.getOrDefault(0)
        val evidence = runCatching {
            evidenceRepository?.usage()?.itemCount ?: 0
        }.getOrDefault(0)
        return AppDataController.DeletionSummary(
            contactCount = contacts,
            alertCount = alerts,
            journalCount = journal,
            evidenceCount = evidence
        )
    }

    override suspend fun deleteAllJournalEntries() {
        journalRepository.deleteAll()
    }

    override suspend fun deleteAllPrivateData() {
        val failures = mutableListOf<Throwable>()

        // 1. Invalidate the protected session immediately.
        try {
            sessionManager.lock()
        } catch (t: Throwable) {
            failures += t
        }

        // 2. Let Agent 04's alert pipeline cancel pending work.
        alertCancellation?.let { cancel ->
            try {
                cancel()
            } catch (t: Throwable) {
                failures += t
            }
        }

        // 3-6. Delete every private store. Best effort: attempt all, report all.
        try {
            journalRepository.deleteAll()
        } catch (t: Throwable) {
            failures += t
        }

        trustedContactRepository?.let { repo ->
            try {
                repo.observeContacts().first().forEach { repo.remove(it.id) }
            } catch (t: Throwable) {
                failures += t
            }
        }

        pendingAlertStore?.let { store ->
            try {
                store.clear()
            } catch (t: Throwable) {
                failures += t
            }
        }

        // Evidence vault: blobs, encrypted metadata, playback/capture temps and
        // the wrapped vault key. Runs before secureStore.clear() so the index
        // key is removed through the repository's own path first.
        evidenceRepository?.let { repo ->
            try {
                repo.deleteAll()
            } catch (t: Throwable) {
                failures += t
            }
        }

        try {
            pinCredentialStore.clear()
        } catch (t: Throwable) {
            failures += t
        }

        try {
            authThrottleStore.consecutiveFailures = 0
            authThrottleStore.lockoutUntilElapsedMs = 0L
        } catch (t: Throwable) {
            failures += t
        }

        try {
            secureStore.clear()
        } catch (t: Throwable) {
            failures += t
        }

        privateDataCleanup?.let { cleanup ->
            try {
                cleanup()
            } catch (t: Throwable) {
                failures += t
            }
        }

        // Drop stale in-memory repository snapshots so live observers cannot
        // resurrect or re-emit wiped records.
        cacheInvalidation?.let { invalidate ->
            try {
                invalidate()
            } catch (t: Throwable) {
                failures += t
            }
        }

        // 7. Verify observable state is actually cleared.
        verifyCleared(failures)

        if (failures.isNotEmpty()) {
            throw PrivateDataDeletionException(
                "Private data deletion incomplete: ${failures.size} step(s) failed",
                failures.first()
            )
        }
    }

    private suspend fun verifyCleared(failures: MutableList<Throwable>) {
        if (journalRepository.observeEntries().first().isNotEmpty()) {
            failures += IllegalStateException("Journal entries remain after deletion")
        }
        trustedContactRepository?.let { repo ->
            runCatching {
                if (repo.observeContacts().first().isNotEmpty()) {
                    failures += IllegalStateException("Trusted contacts remain after deletion")
                }
            }.onFailure { failures += it }
        }
        pendingAlertStore?.let { store ->
            runCatching {
                if (store.pendingRecords().isNotEmpty()) {
                    failures += IllegalStateException("Alert records remain after deletion")
                }
            }.onFailure { failures += it }
        }
        if (pinCredentialStore.isEnrolled) {
            failures += IllegalStateException("PIN credential remains after deletion")
        }
        evidenceRepository?.let { repo ->
            runCatching {
                if (repo.usage().itemCount != 0) {
                    failures += IllegalStateException("Evidence items remain after deletion")
                }
            }.onFailure { failures += it }
        }
    }
}

class PrivateDataDeletionException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

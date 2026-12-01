package com.shadownet.calculator.feature.workspace.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the private workspace dashboard.
 *
 * Assembles live counts from the feature repository interfaces
 * ([TrustedContactRepository], [IncidentJournalRepository], [PendingAlertStore])
 * injected by the host. It never fabricates data: counts reflect actual repository
 * emissions, and a repository failure surfaces as [WorkspaceUiState.errorMessage]
 * while successful sources keep reporting.
 *
 * The alert summary only ever describes demonstration-transport records; labels
 * produced here are honest about simulation (see [describeAlertState]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    private val trustedContactRepository: TrustedContactRepository,
    private val incidentJournalRepository: IncidentJournalRepository,
    private val pendingAlertStore: PendingAlertStore,
    /**
     * Coroutine scope for repository observation. Defaults to [viewModelScope];
     * tests inject a test dispatcher scope. Do not pass a scope that outlives
     * the ViewModel in production wiring.
     */
    private val observationScope: CoroutineScope? = null,
    /** Evidence vault (SNET-07); optional so pre-existing wirings still work. */
    private val evidenceRepository: EvidenceRepository? = null
) : ViewModel() {

    private val collectScope: CoroutineScope get() = observationScope ?: viewModelScope

    private val _uiState = MutableStateFlow(WorkspaceUiState(isLoading = true))
    val uiState = _uiState

    /** Incremented by [refresh] to re-subscribe all repository flows. */
    private val refreshTrigger = MutableStateFlow(0)

    init {
        observeSources()
    }

    /** Re-subscribes to all repository flows (used by the error state's retry). */
    fun refresh() {
        refreshTrigger.update { it + 1 }
    }

    private fun observeSources() {
        collectScope.launch {
            refreshTrigger
                .flatMapLatest {
                    combine(
                        trustedContactRepository.observeContacts().asResult(),
                        incidentJournalRepository.observeEntries().asResult(),
                        pendingAlertStore.observeRecords().asResult(),
                        evidenceUsageFlow().asResult()
                    ) { contacts, entries, records, evidence ->
                        WorkspaceSnapshot(contacts, entries, records, evidence)
                    }
                }
                .collect { snapshot ->
                    _uiState.update { current ->
                        current.copy(
                            isLoading = false,
                            trustedContactCount = snapshot.contactCount,
                            journalEntryCount = snapshot.journalCount,
                            pendingAlertCount = snapshot.pendingAlertCount,
                            evidenceCount = snapshot.evidenceCount,
                            evidenceBytes = snapshot.evidenceBytes,
                            lastAlertStateLabel = snapshot.latestRecord
                                ?.let { describeAlertState(it) },
                            errorMessage = snapshot.firstError
                        )
                    }
                }
        }
    }

    private fun <T> Flow<T>.asResult(): Flow<SourceResult<T>> =
        map { SourceResult.Success(it) as SourceResult<T> }
            .catch { emit(SourceResult.Failure) }

    /** Emits (count, encryptedBytes) for the vault; empty pair when unwired. */
    private fun evidenceUsageFlow(): Flow<Pair<Int, Long>> {
        val repo = evidenceRepository ?: return kotlinx.coroutines.flow.flowOf(0 to 0L)
        return repo.observeInventory()
            .map { items -> items.size to items.sumOf { it.encryptedSizeBytes } }
            .catch { emit(0 to 0L) }
    }

    private sealed interface SourceResult<out T> {
        data class Success<T>(val value: T) : SourceResult<T>
        data object Failure : SourceResult<Nothing>
    }

    private data class WorkspaceSnapshot(
        val contacts: SourceResult<List<TrustedContact>>,
        val entries: SourceResult<List<IncidentEntry>>,
        val records: SourceResult<List<AlertRecord>>,
        val evidence: SourceResult<Pair<Int, Long>> = SourceResult.Success(0 to 0L)
    ) {
        val firstError: String?
            get() = if (contacts is SourceResult.Failure ||
                entries is SourceResult.Failure ||
                records is SourceResult.Failure
            ) {
                "Some workspace information could not be loaded. Try again."
            } else {
                null
            }

        val contactCount: Int
            get() = (contacts as? SourceResult.Success)?.value?.size ?: 0

        val journalCount: Int
            get() = (entries as? SourceResult.Success)?.value?.size ?: 0

        val pendingAlertCount: Int
            get() = (records as? SourceResult.Success)?.value
                ?.count { it.state == AlertState.QUEUED || it.state == AlertState.SENDING }
                ?: 0

        val evidenceCount: Int
            get() = (evidence as? SourceResult.Success)?.value?.first ?: 0

        val evidenceBytes: Long
            get() = (evidence as? SourceResult.Success)?.value?.second ?: 0L

        val latestRecord: AlertRecord?
            get() = (records as? SourceResult.Success)?.value
                ?.maxByOrNull { it.updatedAtEpochMs }
    }

    companion object {
        /**
         * Honest, screen-reader-friendly label for the most recent alert record.
         * Mirrors the alert-status contract: simulated outcomes are always named
         * as simulated; nothing here implies real emergency dispatch.
         */
        internal fun describeAlertState(record: AlertRecord): String = when (record.state) {
            AlertState.DRAFT -> "Alert draft"
            AlertState.PREPARING -> "Alert preparing"
            AlertState.QUEUED -> "Alert queued (demonstration)"
            AlertState.SENDING -> "Alert sending (simulated)"
            AlertState.SIMULATED_DELIVERED ->
                "Simulated alert delivery — no real alert was sent"
            AlertState.FAILED -> "Alert failed — ${record.lastError ?: "unknown error"}"
            AlertState.CANCELLED -> "Alert cancelled"
        }
    }
}

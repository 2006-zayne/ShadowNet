package com.shadownet.calculator.feature.journal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.EntryValidation
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel for the journal list screen ([JournalScreen]). */
class JournalViewModel(
    private val repository: IncidentJournalRepository,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(JournalUiState())
    val uiState: StateFlow<JournalUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.observeEntries()
                .catch { e ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = e.message ?: "Could not load journal")
                    }
                }
                .collect { entries ->
                    _uiState.update {
                        it.copy(isLoading = false, entries = entries, errorMessage = null)
                    }
                }
        }
    }

    fun deleteEntry(id: String) {
        scope.launch {
            try {
                repository.delete(id)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Could not delete entry")
                }
            }
        }
    }

    companion object {
        fun factory(repository: IncidentJournalRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { JournalViewModel(repository) } }
    }
}

/**
 * ViewModel for the entry create/edit screen ([EntryEditorScreen]).
 *
 * @param entryId `null` creates a new entry; a non-null id loads the existing entry
 * for editing (missing entries surface a [EntryEditorUiState.saveError]).
 */
class EntryEditorViewModel(
    private val entryId: String?,
    private val repository: IncidentJournalRepository,
    private val nowEpochMs: () -> Long = { System.currentTimeMillis() },
    private val workScope: CoroutineScope? = null,
    /**
     * Evidence vault (SNET-07). When present AND [entryId] is non-null, the
     * editor can attach existing vault evidence or import new evidence; new
     * (unsaved) entries must be saved before attachments are possible because
     * associations key off the stable entry ID.
     */
    private val evidenceRepository: EvidenceRepository? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(EntryEditorUiState(entryId = entryId))
    val uiState: StateFlow<EntryEditorUiState> = _uiState.asStateFlow()

    init {
        if (entryId != null) {
            scope.launch {
                val existing = repository.get(entryId)
                if (existing == null) {
                    _uiState.update {
                        it.copy(saveError = "This entry could not be found")
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            title = existing.title,
                            notes = existing.notes,
                            occurredAtEpochMs = existing.occurredAtEpochMs
                        )
                    }
                }
            }
            evidenceRepository?.let { repo ->
                scope.launch {
                    repo.observeInventory().collect { items ->
                        _uiState.update {
                            it.copy(
                                vaultEvidence = items,
                                attachedEvidenceIds = items
                                    .filter { e -> entryId in e.journalEntryIds }
                                    .map { e -> e.id }
                                    .toSet()
                            )
                        }
                    }
                }
            }
        } else {
            // Sensible default: "now". The user can still change it via pickers.
            _uiState.update { it.copy(occurredAtEpochMs = nowEpochMs()) }
        }
    }

    fun onTitleChange(value: String) {
        _uiState.update { it.copy(title = value, validation = EntryValidation.Valid, saveError = null) }
    }

    fun onNotesChange(value: String) {
        _uiState.update { it.copy(notes = value, validation = EntryValidation.Valid, saveError = null) }
    }

    fun onOccurredAtChange(epochMs: Long) {
        _uiState.update { it.copy(occurredAtEpochMs = epochMs) }
    }

    fun setShowAttachDialog(show: Boolean) {
        _uiState.update { it.copy(showAttachDialog = show) }
    }

    /** Toggles the pending association; applied to the vault on save. */
    fun toggleEvidenceAttachment(evidenceId: String) {
        _uiState.update { s ->
            s.copy(
                attachedEvidenceIds = if (evidenceId in s.attachedEvidenceIds) {
                    s.attachedEvidenceIds - evidenceId
                } else {
                    s.attachedEvidenceIds + evidenceId
                }
            )
        }
    }

    /**
     * Commits an imported file directly into the vault already associated with
     * this entry (entry must exist). Used by the editor's import action.
     */
    fun importEvidence(request: EvidenceStoreRequest, onResult: (Boolean) -> Unit) {
        val repo = evidenceRepository ?: run { onResult(false); return }
        val eid = entryId
        if (eid == null) { onResult(false); return }
        scope.launch {
            try {
                repo.storeEvidence(
                    request.copy(journalEntryIds = request.journalEntryIds + eid)
                )
                onResult(true)
            } catch (e: Exception) {
                onResult(false)
            }
        }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isSaved) return

        if (state.occurredAtEpochMs <= 0L) {
            _uiState.update { it.copy(saveError = "Choose the date and time of the event") }
            return
        }

        when (val v = IncidentEntry.validate(state.title, state.notes)) {
            is EntryValidation.Invalid -> {
                _uiState.update { it.copy(validation = v, saveError = v.message) }
                return
            }
            EntryValidation.Valid -> Unit
        }

        scope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null) }
            try {
                val now = nowEpochMs()
                val existing = entryId?.let { repository.get(it) }
                val entry = IncidentEntry(
                    id = existing?.id ?: entryId ?: "",
                    title = state.title.trim(),
                    notes = state.notes.trim(),
                    occurredAtEpochMs = state.occurredAtEpochMs,
                    createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                    updatedAtEpochMs = now
                )
                repository.upsert(entry)
                // Apply pending evidence associations now that the entry ID is
                // stable. Associations live on the evidence records; detach
                // removes the link only — the evidence itself is untouched.
                evidenceRepository?.let { repo ->
                    if (entryId != null) {
                        val desired = _uiState.value.attachedEvidenceIds
                        repo.observeInventory().first().forEach { item ->
                            val shouldAttach = item.id in desired
                            val isAttached = entryId in item.journalEntryIds
                            if (shouldAttach && !isAttached) {
                                repo.attachToJournal(item.id, entryId)
                            } else if (!shouldAttach && isAttached) {
                                repo.detachFromJournal(item.id, entryId)
                            }
                        }
                    }
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, saveError = "Could not save entry. Try again.")
                }
            }
        }
    }

    companion object {
        fun factory(
            entryId: String?,
            repository: IncidentJournalRepository,
            evidenceRepository: EvidenceRepository? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { EntryEditorViewModel(entryId, repository, evidenceRepository = evidenceRepository) }
        }
    }
}

/** UI state for the read-only entry detail screen ([JournalDetailScreen]). */
data class JournalDetailUiState(
    val isLoading: Boolean = true,
    val entry: IncidentEntry? = null,
    val errorMessage: String? = null,
    /** Vault evidence attached to this entry (SNET-07). */
    val attachments: List<EvidenceItem> = emptyList()
)

/** ViewModel for the read-only detail screen. */
class JournalDetailViewModel(
    private val entryId: String,
    private val repository: IncidentJournalRepository,
    private val workScope: CoroutineScope? = null,
    private val evidenceRepository: EvidenceRepository? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(JournalDetailUiState())
    val uiState: StateFlow<JournalDetailUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.observeEntries().collect { entries ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    entry = entries.firstOrNull { it.id == entryId }
                )
            }
        }
        evidenceRepository?.let { repo ->
            scope.launch {
                repo.observeInventory().catch { emit(emptyList()) }.collect { items ->
                    _uiState.value = _uiState.value.copy(
                        attachments = items.filter { entryId in it.journalEntryIds }
                    )
                }
            }
        }
    }

    /** Removes the journal association only; the evidence item is kept. */
    fun detachEvidence(evidenceId: String) {
        val repo = evidenceRepository ?: return
        scope.launch {
            try {
                repo.detachFromJournal(evidenceId, entryId)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not update attachment"
                )
            }
        }
    }

    fun deleteEntry(onDeleted: () -> Unit) {
        scope.launch {
            try {
                repository.delete(entryId)
                onDeleted()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not delete entry"
                )
            }
        }
    }

    companion object {
        fun factory(
            entryId: String,
            repository: IncidentJournalRepository,
            evidenceRepository: EvidenceRepository? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { JournalDetailViewModel(entryId, repository, evidenceRepository = evidenceRepository) }
        }
    }
}

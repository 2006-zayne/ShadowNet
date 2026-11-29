package com.shadownet.calculator.feature.journal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.EntryValidation
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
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
    private val workScope: CoroutineScope? = null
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
            repository: IncidentJournalRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { EntryEditorViewModel(entryId, repository) }
        }
    }
}

/** UI state for the read-only entry detail screen ([JournalDetailScreen]). */
data class JournalDetailUiState(
    val isLoading: Boolean = true,
    val entry: IncidentEntry? = null,
    val errorMessage: String? = null
)

/** ViewModel for the read-only detail screen. */
class JournalDetailViewModel(
    private val entryId: String,
    private val repository: IncidentJournalRepository,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(JournalDetailUiState())
    val uiState: StateFlow<JournalDetailUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.observeEntries().collect { entries ->
                _uiState.value = JournalDetailUiState(
                    isLoading = false,
                    entry = entries.firstOrNull { it.id == entryId }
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
            repository: IncidentJournalRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { JournalDetailViewModel(entryId, repository) }
        }
    }
}

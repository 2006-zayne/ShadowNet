package com.shadownet.calculator.feature.evidence.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreException
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.IntegrityVerification
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EvidenceDetailUiState(
    val isLoading: Boolean = true,
    val item: EvidenceItem? = null,
    val journalEntries: List<IncidentEntry> = emptyList(),
    val showAttachDialog: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val showExportWarning: Boolean = false,
    val showEditDialog: Boolean = false,
    val isBusy: Boolean = false,
    val notice: String? = null,
    val errorMessage: String? = null
)

/**
 * ViewModel for the evidence detail screen. Preview/playback composables call
 * [EvidenceRepository.materialize] directly; this VM owns metadata editing,
 * journal association, verification, export and deletion.
 */
class EvidenceDetailViewModel(
    private val evidenceId: String,
    private val repository: EvidenceRepository,
    private val journalRepository: IncidentJournalRepository,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(EvidenceDetailUiState())
    val uiState: StateFlow<EvidenceDetailUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.observeInventory()
                .catch { emit(emptyList()) }
                .collect { items ->
                    val item = items.firstOrNull { it.id == evidenceId }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            item = item,
                            errorMessage = if (item == null && !it.isLoading) {
                                "This evidence item is no longer in the vault."
                            } else null
                        )
                    }
                }
        }
        scope.launch {
            journalRepository.observeEntries()
                .catch { emit(emptyList()) }
                .collect { entries ->
                    _uiState.update { it.copy(journalEntries = entries) }
                }
        }
    }

    private fun currentItem(): EvidenceItem? = _uiState.value.item

    fun setShowAttachDialog(show: Boolean) =
        _uiState.update { it.copy(showAttachDialog = show) }

    fun setShowDeleteConfirm(show: Boolean) =
        _uiState.update { it.copy(showDeleteConfirm = show) }

    fun setShowExportWarning(show: Boolean) =
        _uiState.update { it.copy(showExportWarning = show) }

    fun setShowEditDialog(show: Boolean) =
        _uiState.update { it.copy(showEditDialog = show) }

    fun dismissNotice() = _uiState.update { it.copy(notice = null) }

    fun saveDetails(title: String, description: String) {
        scope.launch {
            try {
                repository.updateDetails(evidenceId, title, description)
                _uiState.update {
                    it.copy(showEditDialog = false, notice = "Details updated")
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(errorMessage = "Could not update details. Try again.")
                }
            }
        }
    }

    fun toggleJournalAssociation(entryId: String) {
        val item = currentItem() ?: return
        val attached = entryId in item.journalEntryIds
        scope.launch {
            try {
                if (attached) {
                    repository.detachFromJournal(evidenceId, entryId)
                } else {
                    repository.attachToJournal(evidenceId, entryId)
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(errorMessage = "Could not update the journal link. Try again.")
                }
            }
        }
    }

    fun verifyIntegrity() {
        scope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val result = repository.verifyIntegrity(evidenceId)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    notice = when (result) {
                        IntegrityVerification.VERIFIED ->
                            "Integrity verified — content matches its stored fingerprint."
                        IntegrityVerification.FAILED ->
                            "Verification failed — the stored content may be corrupted."
                        IntegrityVerification.UNAVAILABLE ->
                            "This evidence is no longer available."
                    }
                )
            }
        }
    }

    /** Streams decrypted content to [out]; caller owns the destination Uri. */
    suspend fun exportTo(out: OutputStream): Boolean = try {
        repository.export(evidenceId, out)
        true
    } catch (t: Throwable) {
        _uiState.update {
            it.copy(errorMessage = "Export failed. Check available space and try again.")
        }
        false
    }

    fun deleteEvidence(onDeleted: () -> Unit) {
        scope.launch {
            try {
                repository.delete(evidenceId)
                onDeleted()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        showDeleteConfirm = false,
                        errorMessage = "Deletion failed. The evidence may still be stored — try again."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            evidenceId: String,
            repository: EvidenceRepository,
            journalRepository: IncidentJournalRepository
        ): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EvidenceDetailViewModel(evidenceId, repository, journalRepository) as T
            }
    }
}

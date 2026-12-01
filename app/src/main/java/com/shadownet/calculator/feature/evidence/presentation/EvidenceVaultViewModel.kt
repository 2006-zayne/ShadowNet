package com.shadownet.calculator.feature.evidence.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreException
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.EvidenceUsage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EvidenceSort { NEWEST_FIRST, OLDEST_FIRST }

data class EvidenceVaultUiState(
    val isLoading: Boolean = true,
    val items: List<EvidenceItem> = emptyList(),
    val usage: EvidenceUsage = EvidenceUsage(),
    val query: String = "",
    val typeFilter: EvidenceType? = null,
    val sort: EvidenceSort = EvidenceSort.NEWEST_FIRST,
    val isCommitting: Boolean = false,
    val errorMessage: String? = null,
    val noticeMessage: String? = null
) {
    val filteredItems: List<EvidenceItem>
        get() {
            val q = query.trim().lowercase()
            val filtered = items.filter { item ->
                (typeFilter == null || item.type == typeFilter) &&
                    (q.isEmpty() || item.title.lowercase().contains(q) ||
                        item.description.lowercase().contains(q))
            }
            return if (sort == EvidenceSort.NEWEST_FIRST) {
                filtered.sortedByDescending { it.eventAtEpochMs }
            } else {
                filtered.sortedBy { it.eventAtEpochMs }
            }
        }
}

/**
 * ViewModel for the Evidence Vault screen. All persistence goes through
 * [EvidenceRepository]; the UI never touches files or crypto.
 */
class EvidenceVaultViewModel(
    private val repository: EvidenceRepository,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(EvidenceVaultUiState())
    val uiState: StateFlow<EvidenceVaultUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.observeInventory()
                .catch { emit(emptyList()) }
                .collect { items ->
                    val usage = runCatching { repository.usage() }
                        .getOrDefault(EvidenceUsage(itemCount = items.size))
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            items = items,
                            usage = usage,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    fun setQuery(query: String) = _uiState.update { it.copy(query = query) }

    fun setTypeFilter(type: EvidenceType?) = _uiState.update { it.copy(typeFilter = type) }

    fun toggleSort() = _uiState.update {
        it.copy(
            sort = if (it.sort == EvidenceSort.NEWEST_FIRST) {
                EvidenceSort.OLDEST_FIRST
            } else {
                EvidenceSort.NEWEST_FIRST
            }
        )
    }

    fun dismissNotice() = _uiState.update { it.copy(noticeMessage = null) }

    /** Commits already-prepared plaintext (capture temp file or import stream). */
    fun commitEvidence(request: EvidenceStoreRequest, onDone: (EvidenceItem?) -> Unit = {}) {
        if (_uiState.value.isCommitting) return
        _uiState.update { it.copy(isCommitting = true, errorMessage = null) }
        scope.launch {
            try {
                val item = repository.storeEvidence(request)
                _uiState.update {
                    it.copy(
                        isCommitting = false,
                        noticeMessage = "Saved to encrypted vault: ${item.title}"
                    )
                }
                onDone(item)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isCommitting = false,
                        errorMessage = friendlyError(t)
                    )
                }
                onDone(null)
            }
        }
    }

    internal fun friendlyError(t: Throwable): String = when (t) {
        is EvidenceStoreException -> t.message ?: "Could not save evidence"
        is SecurityException -> "The protected session is no longer active."
        is java.io.IOException -> "Storage error. Check available space and try again."
        else -> "Something went wrong. Your existing evidence is unchanged."
    }
}

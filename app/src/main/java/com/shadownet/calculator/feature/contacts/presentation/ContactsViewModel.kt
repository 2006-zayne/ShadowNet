package com.shadownet.calculator.feature.contacts.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the trusted-contacts list screen.
 *
 * Constructor (integration contract):
 * `ContactsViewModel(repository: TrustedContactRepository)`.
 * [ioDispatcher] is injectable for JVM tests; production wiring uses the
 * default. The scope is cancelled in [onCleared].
 */
class ContactsViewModel(
    private val repository: TrustedContactRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var observeJob: Job? = null

    private val _uiState = MutableStateFlow(ContactsUiState())
    val uiState: StateFlow<ContactsUiState> = _uiState.asStateFlow()

    init {
        startObserving()
    }

    fun refresh() = startObserving()

    private fun startObserving() {
        observeJob?.cancel()
        observeJob = scope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                repository.observeContacts().collect { contacts ->
                    _uiState.update {
                        it.copy(isLoading = false, contacts = contacts, errorMessage = null)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Could not load contacts")
                }
            }
        }
    }

    /** Deletes a contact. The UI must confirm via [com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog] first. */
    fun deleteContact(contactId: String) {
        scope.launch {
            try {
                repository.remove(contactId)
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Could not delete the contact. Try again.")
                }
            }
        }
    }

    fun consumeError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        scope.coroutineContext[Job]?.cancel()
    }
}

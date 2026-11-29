package com.shadownet.calculator.feature.alerts.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.domain.AlertMessage
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * ViewModel for alert composition (recipient selection + message).
 *
 * "Review alert" persists a DRAFT [AlertRecord] (recipient snapshots + full
 * message, which also enables faithful retry later) and reports its id via
 * [reviewAlert]'s callback so the host can navigate to the confirm screen.
 * Re-entering with the same draft id restores the composition — this is the
 * "Back to edit" path and survives process death.
 *
 * Constructor (integration contract):
 * ```
 * AlertSetupViewModel(
 *     trustedContacts = trustedContactRepository,
 *     alertStore = pendingAlertStore,
 *     draftAlertId = navArgs[NavArgs.ALERT_ID]   // optional, for edit mode
 * )
 * ```
 */
class AlertSetupViewModel(
    private val trustedContacts: TrustedContactRepository,
    private val alertStore: PendingAlertStore,
    private val draftAlertId: String? = null,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _uiState = MutableStateFlow(
        AlertSetupUiState(message = AlertMessage.DEFAULT_BODY)
    )
    val uiState: StateFlow<AlertSetupUiState> = _uiState.asStateFlow()

    private val _isPreparing = MutableStateFlow(false)
    val isPreparing: StateFlow<Boolean> = _isPreparing.asStateFlow()

    private var existingDraft: AlertRecord? = null

    init {
        scope.launch {
            try {
                trustedContacts.observeContacts().collect { contacts ->
                    _uiState.update {
                        it.copy(isLoading = false, contacts = contacts)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, validationError = "Could not load contacts")
                }
            }
        }
        if (draftAlertId != null) {
            scope.launch { restoreDraft(draftAlertId) }
        }
    }

    private suspend fun restoreDraft(alertId: String) {
        val record = try {
            alertStore.observeRecords().first().firstOrNull { it.alertId == alertId }
        } catch (_: Exception) {
            null
        } ?: return
        if (record.state != AlertState.DRAFT) return
        existingDraft = record
        _uiState.update {
            it.copy(
                selectedContactIds = record.recipients.map { r -> r.contactId }.toSet(),
                message = record.messagePreview
            )
        }
    }

    fun toggleContact(contactId: String) {
        _uiState.update { state ->
            val updated = if (contactId in state.selectedContactIds) {
                state.selectedContactIds - contactId
            } else {
                state.selectedContactIds + contactId
            }
            state.copy(selectedContactIds = updated, validationError = null)
        }
    }

    fun onMessageChange(value: String) {
        _uiState.update {
            it.copy(
                message = value.take(AlertMessage.MAX_LENGTH),
                validationError = null
            )
        }
    }

    /**
     * Validates the composition and persists/updates the DRAFT record, then
     * invokes [onDraftReady] with its id for navigation. Validation failures
     * surface via [AlertSetupUiState.validationError]; nothing is persisted.
     */
    fun reviewAlert(onDraftReady: (alertId: String) -> Unit) {
        val state = _uiState.value
        if (_isPreparing.value) return
        val error = when {
            state.selectedContactIds.isEmpty() -> "Select at least one recipient"
            state.message.isBlank() -> "Message cannot be empty"
            state.message.length > AlertMessage.MAX_LENGTH ->
                "Message is too long (max ${AlertMessage.MAX_LENGTH} characters)"
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(validationError = error) }
            return
        }

        val recipientsById = state.selectedContacts.associateBy { it.id }
        val recipients = state.selectedContactIds.mapNotNull { id ->
            recipientsById[id]?.let { contact ->
                AlertRecipient(
                    contactId = contact.id,
                    name = contact.name,
                    phone = contact.phone
                )
            }
        }
        // A selected contact that vanished between snapshot and save is skipped;
        // if that empties the list we abort rather than persist an empty draft.
        if (recipients.isEmpty()) {
            _uiState.update {
                it.copy(validationError = "Selected contacts are no longer available")
            }
            return
        }

        val now = System.currentTimeMillis()
        val record = AlertRecord(
            alertId = existingDraft?.alertId ?: draftAlertId ?: UUID.randomUUID().toString(),
            state = AlertState.DRAFT,
            recipients = recipients,
            messagePreview = state.message,
            createdAtEpochMs = existingDraft?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )

        scope.launch {
            _isPreparing.value = true
            try {
                alertStore.save(record)
                existingDraft = record
                _uiState.update { it.copy(validationError = null) }
                onDraftReady(record.alertId)
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(validationError = "Could not prepare the alert. Try again.")
                }
            } finally {
                _isPreparing.value = false
            }
        }
    }

    override fun onCleared() {
        scope.coroutineContext[Job]?.cancel()
    }
}

package com.shadownet.calculator.feature.alerts.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.alerts.data.AlertTransport
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.alerts.domain.AlertWorkflow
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the read-only alert review/confirmation screen.
 *
 * Loads the DRAFT record created by [AlertSetupViewModel] and, on
 * "Send (simulated)", drives it through the [AlertWorkflow] state machine.
 * The callback fires only after the workflow reaches a terminal state (or the
 * record becomes unavailable), so the host can navigate to the status screen.
 *
 * Constructor (integration contract):
 * ```
 * AlertConfirmViewModel(
 *     alertId = navArgs.getString(NavArgs.ALERT_ID)!!,
 *     alertStore = pendingAlertStore,
 *     transport = SimulatedAlertTransport()   // default; tests may inject
 * )
 * ```
 */
class AlertConfirmViewModel(
    val alertId: String,
    private val alertStore: PendingAlertStore,
    transport: AlertTransport = SimulatedAlertTransport(),
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /**
     * Optional shared workflow owner. Production wiring passes the
     * application-scoped instance from `AppDependencies` so in-flight dispatch
     * tracking is coordinated across screens; tests may omit it.
     */
    workflow: AlertWorkflow? = null
) : ViewModel() {

    private val workflow = workflow ?: AlertWorkflow(alertStore, transport)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _uiState = MutableStateFlow(AlertConfirmUiState())
    val uiState: StateFlow<AlertConfirmUiState> = _uiState.asStateFlow()

    /** Latest persisted state of the record; null while loading or if missing. */
    private val _recordState = MutableStateFlow<AlertState?>(null)
    val recordState: StateFlow<AlertState?> = _recordState.asStateFlow()

    /** True when no record exists for [alertId] (e.g. wiped or bad nav arg). */
    private val _isMissing = MutableStateFlow(false)
    val isMissing: StateFlow<Boolean> = _isMissing.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var dispatchJob: Job? = null

    init {
        scope.launch {
            try {
                alertStore.observeRecords().collect { records ->
                    val record = records.firstOrNull { it.alertId == alertId }
                    if (record == null) {
                        _isMissing.value = true
                    } else {
                        _isMissing.value = false
                        _recordState.value = record.state
                        _uiState.update {
                            it.copy(
                                recipients = record.recipients.map { r ->
                                    TrustedContact(
                                        id = r.contactId,
                                        name = r.name,
                                        phone = r.phone,
                                        createdAtEpochMs = record.createdAtEpochMs
                                    )
                                },
                                message = record.messagePreview,
                                isSending = record.state in IN_FLIGHT_STATES ||
                                    this@AlertConfirmViewModel.workflow.isDispatching(alertId)
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _isMissing.value = true
            }
        }
    }

    /**
     * "Send (simulated)". Guarded against duplicate submission: a second call
     * while a dispatch is running or the record is already terminal is ignored.
     * [onFinished] is invoked on the caller's dispatcher after the workflow
     * reaches a terminal state.
     */
    fun sendSimulated(onFinished: () -> Unit) {
        val state = _recordState.value
        if (state == null || state in TERMINAL_STATES || state in IN_FLIGHT_STATES) return
        if (workflow.isDispatching(alertId) || dispatchJob?.isActive == true) return

        dispatchJob = scope.launch {
            try {
                workflow.dispatch(alertId)
            } catch (_: Exception) {
                _actionError.value = "Could not complete the simulated send. Try again."
            }
            onFinished()
        }
    }

    /** "Cancel alert" before dispatch completes. */
    fun cancelAlert(onCancelled: () -> Unit) {
        scope.launch {
            try {
                workflow.cancel(alertId)
            } catch (_: Exception) {
                _actionError.value = "Could not cancel the alert. Try again."
            }
            onCancelled()
        }
    }

    fun consumeActionError() {
        _actionError.value = null
    }

    private companion object {
        // QUEUED is deliberately excluded: a queued record is dispatchable
        // (explicit retry), so "Send (simulated)" stays available for it.
        val IN_FLIGHT_STATES = setOf(
            AlertState.PREPARING,
            AlertState.SENDING
        )
        // FAILED is intentionally NOT terminal here: "Send (simulated)" doubles
        // as an explicit retry for a failed record. SIMULATED_DELIVERED and
        // CANCELLED cannot be re-dispatched (workflow rejects both).
        val TERMINAL_STATES = setOf(
            AlertState.SIMULATED_DELIVERED,
            AlertState.CANCELLED
        )
    }

    override fun onCleared() {
        scope.coroutineContext[Job]?.cancel()
    }
}

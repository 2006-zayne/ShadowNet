package com.shadownet.calculator.feature.alerts.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.alerts.data.AlertTransport
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.alerts.domain.AlertWorkflow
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
 * ViewModel for the alert delivery-status screen.
 *
 * Shows the record identified by [alertId] (or the most recently updated
 * record when null) plus full history. Retry and cancel go through
 * [AlertWorkflow]; "retry queued" is an explicit user action that drains
 * persisted QUEUED records — nothing dispatches automatically.
 *
 * Constructor (integration contract):
 * `AlertStatusViewModel(alertId: String?, alertStore: PendingAlertStore)`.
 */
class AlertStatusViewModel(
    private val alertId: String?,
    private val alertStore: PendingAlertStore,
    transport: AlertTransport = SimulatedAlertTransport(),
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /**
     * Optional shared workflow owner (see [AlertConfirmViewModel]). Production
     * wiring passes the application-scoped instance from `AppDependencies`.
     */
    workflow: AlertWorkflow? = null
) : ViewModel() {

    private val workflow = workflow ?: AlertWorkflow(alertStore, transport)
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _uiState = MutableStateFlow(AlertStatusUiState())
    val uiState: StateFlow<AlertStatusUiState> = _uiState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private var actionJob: Job? = null

    init {
        scope.launch {
            try {
                alertStore.observeRecords().collect { records ->
                    val sorted = records.sortedByDescending { it.updatedAtEpochMs }
                    val latest = alertId?.let { id ->
                        records.firstOrNull { it.alertId == id }
                    } ?: sorted.firstOrNull()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            latestRecord = latest,
                            history = sorted
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false)
                }
            }
        }
    }

    private val _queuedCount = MutableStateFlow(0)

    /** Number of persisted QUEUED records awaiting explicit retry. */
    val queuedCount: StateFlow<Int> = _queuedCount.asStateFlow()

    init {
        scope.launch {
            alertStore.observeRecords().collect { records ->
                _queuedCount.value = records.count { it.state == AlertState.QUEUED }
            }
        }
    }

    /** Retries a FAILED or QUEUED record (explicit user action). */
    fun retry(targetAlertId: String) {
        runAction {
            workflow.retry(targetAlertId)
        }
    }

    /** Cancels a non-terminal record. */
    fun cancel(targetAlertId: String) {
        runAction {
            workflow.cancel(targetAlertId)
        }
    }

    /** Explicitly drains the persisted queue through the simulated transport. */
    fun resumeQueued() {
        runAction {
            workflow.resumeQueued()
        }
    }

    fun consumeActionError() {
        _actionError.value = null
    }

    private fun runAction(block: suspend () -> Any?) {
        if (actionJob?.isActive == true) return
        actionJob = scope.launch {
            _isBusy.value = true
            try {
                block()
            } catch (_: Exception) {
                _actionError.value = "The action could not be completed. Try again."
            } finally {
                _isBusy.value = false
            }
        }
    }

    override fun onCleared() {
        scope.coroutineContext[Job]?.cancel()
    }
}

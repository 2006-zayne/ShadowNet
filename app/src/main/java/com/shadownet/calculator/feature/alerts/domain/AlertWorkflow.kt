package com.shadownet.calculator.feature.alerts.domain

import com.shadownet.calculator.feature.alerts.data.AlertDeliveryException
import com.shadownet.calculator.feature.alerts.data.AlertTransport
import com.shadownet.calculator.feature.alerts.data.AtomicAlertStore
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Alert delivery workflow — the single place that drives the frozen
 * [AlertState] machine:
 *
 * ```text
 * DRAFT → PREPARING → QUEUED → SENDING → SIMULATED_DELIVERED | FAILED
 * any non-terminal → CANCELLED (user cancel)
 * FAILED | QUEUED → dispatch again only via explicit retry/resumeQueued()
 * ```
 *
 * Guarantees:
 * - Every transition is persisted through [PendingAlertStore] before the next
 *   step, so a process death at any point leaves an honest record. QUEUED is
 *   the crash-safe point: a record found QUEUED/SENDING after restart is
 *   reconciled by the store (SENDING→FAILED "interrupted") and never
 *   auto-dispatched.
 * - Duplicate dispatch is prevented twice: an in-process in-flight set, and
 *   atomic compare-and-set transitions in [AtomicAlertStore] (falls back to
 *   read-check-write for stores that don't implement it).
 * - Cancellation races completion safely: terminal transitions only apply
 *   from SENDING, so a CANCELLED record is never overwritten by a late
 *   transport result.
 * - A receipt with `simulated=false` is treated as a failure — this build has
 *   no real-delivered state and must never fabricate one.
 *
 * Constructor (integration contract):
 * `AlertWorkflow(store: PendingAlertStore, transport: AlertTransport)`.
 */
class AlertWorkflow(
    private val store: PendingAlertStore,
    private val transport: AlertTransport
) {

    private val dispatchMutex = Mutex()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    /** States from which an explicit dispatch/retry is allowed. */
    private val dispatchableStates = setOf(
        AlertState.DRAFT,
        AlertState.QUEUED,
        AlertState.FAILED
    )

    private val cancellableStates = setOf(
        AlertState.DRAFT,
        AlertState.PREPARING,
        AlertState.QUEUED,
        AlertState.SENDING
    )

    /** True while [dispatch] is running for [alertId] in this process. */
    fun isDispatching(alertId: String): Boolean = alertId in inFlight

    /**
     * Drives a record through PREPARING → QUEUED → SENDING → terminal state.
     *
     * Returns the final [AlertRecord] (or the unchanged record when the call
     * was a suppressed duplicate / illegal transition). Returns null when no
     * record exists for [alertId]. This suspends until the transport call
     * completes — call it from a ViewModel scope, not the main thread.
     */
    suspend fun dispatch(alertId: String): AlertRecord? {
        val initial = record(alertId) ?: return null
        if (initial.state !in dispatchableStates) return initial
        if (!inFlight.add(alertId)) return record(alertId)

        try {
            dispatchMutex.withLock {
                // Re-check under the dispatch mutex: another dispatch may have
                // started between the first read and now.
                val current = record(alertId) ?: return null
                if (current.state !in dispatchableStates) return current

                if (!transition(alertId, setOf(current.state), AlertState.PREPARING)) {
                    return record(alertId)
                }
                if (!transition(alertId, setOf(AlertState.PREPARING), AlertState.QUEUED)) {
                    return record(alertId)
                }
                if (!transition(alertId, setOf(AlertState.QUEUED), AlertState.SENDING)) {
                    return record(alertId)
                }

                val sending = record(alertId) ?: return null
                val request = AlertRequest(
                    alertId = alertId,
                    recipients = sending.recipients,
                    message = AlertMessage(sending.messagePreview),
                    createdAtEpochMs = sending.createdAtEpochMs
                )

                try {
                    val receipt = transport.deliver(request)
                    if (receipt.simulated) {
                        transition(
                            alertId,
                            setOf(AlertState.SENDING),
                            AlertState.SIMULATED_DELIVERED
                        )
                    } else {
                        transition(
                            alertId,
                            setOf(AlertState.SENDING),
                            AlertState.FAILED,
                            lastError = "Transport returned a non-simulated receipt"
                        )
                    }
                } catch (e: AlertDeliveryException) {
                    transition(
                        alertId,
                        setOf(AlertState.SENDING),
                        AlertState.FAILED,
                        lastError = e.message ?: "Delivery failed"
                    )
                } catch (e: CancellationException) {
                    // The caller's scope died (e.g. ViewModel cleared). Put the
                    // record back to QUEUED so it can be explicitly retried —
                    // never leave it SENDING and never auto-resume. If the user
                    // cancelled concurrently the record is already CANCELLED and
                    // this transition is a no-op.
                    withContext(NonCancellable) {
                        transition(
                            alertId,
                            setOf(AlertState.SENDING),
                            AlertState.QUEUED,
                            lastError = "Dispatch interrupted — explicit retry required"
                        )
                    }
                    throw e
                } catch (_: Exception) {
                    transition(
                        alertId,
                        setOf(AlertState.SENDING),
                        AlertState.FAILED,
                        lastError = "Unexpected delivery error"
                    )
                }
            }
        } finally {
            inFlight.remove(alertId)
        }
        return record(alertId)
    }

    /**
     * Explicit retry: re-dispatches a FAILED or QUEUED record. Terminal and
     * in-flight records are ignored. Returns the resulting record.
     */
    suspend fun retry(alertId: String): AlertRecord? = dispatch(alertId)

    /**
     * User/system cancellation before or during dispatch. Applies to
     * DRAFT/PREPARING/QUEUED/SENDING; terminal states are untouched. A late
     * transport completion cannot overwrite CANCELLED.
     */
    suspend fun cancel(alertId: String): Boolean =
        transition(alertId, cancellableStates, AlertState.CANCELLED)

    /**
     * Cancels every record in a cancellable state (DRAFT/PREPARING/QUEUED/SENDING).
     * Used by the privacy "delete all private data" flow so no pending simulated
     * dispatch can complete against records that are about to be wiped. Returns
     * the number of records transitioned to CANCELLED. In-flight transport calls
     * cannot resurrect a record: terminal transitions only apply from SENDING and
     * the store is cleared immediately afterwards by the caller.
     */
    suspend fun cancelAllPending(): Int {
        val cancellable = store.observeRecords().first()
            .filter { it.state in cancellableStates }
        var cancelled = 0
        cancellable.forEach { record ->
            if (cancel(record.alertId)) cancelled++
        }
        return cancelled
    }

    /**
     * Explicit foreground/retry action that drains the persisted queue.
     * Dispatches every QUEUED record through the (simulated) transport.
     * Returns the number of records attempted. Never called automatically.
     */
    suspend fun resumeQueued(): Int {
        val queued = store.pendingRecords().filter { it.state == AlertState.QUEUED }
        queued.forEach { dispatch(it.alertId) }
        return queued.size
    }

    /** Current persisted record for [alertId], or null. */
    suspend fun record(alertId: String): AlertRecord? =
        store.observeRecords().first().firstOrNull { it.alertId == alertId }

    private suspend fun transition(
        alertId: String,
        expectedStates: Set<AlertState>,
        next: AlertState,
        lastError: String? = null
    ): Boolean {
        val pendingStore = store
        return if (pendingStore is AtomicAlertStore) {
            pendingStore.transitionState(alertId, expectedStates, next, lastError)
        } else {
            val current = pendingStore.observeRecords().first()
                .firstOrNull { it.alertId == alertId } ?: return false
            if (current.state !in expectedStates) return false
            pendingStore.updateState(alertId, next, lastError)
            true
        }
    }
}

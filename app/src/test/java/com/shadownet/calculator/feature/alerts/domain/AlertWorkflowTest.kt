package com.shadownet.calculator.feature.alerts.domain

import com.shadownet.calculator.feature.alerts.data.AlertDeliveryException
import com.shadownet.calculator.feature.alerts.data.AlertTransport
import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.alerts.data.SecureStorePendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Controllable transport for deterministic workflow tests. */
private class FakeTransport(
    private val gate: CompletableDeferred<Unit>? = null,
    private val error: Throwable? = null,
    private val simulated: Boolean = true
) : AlertTransport {
    val calls = mutableListOf<AlertRequest>()
    override val transportId = "fake"
    override val isSimulation = true

    override suspend fun deliver(request: AlertRequest): AlertReceipt {
        calls += request
        gate?.await()
        error?.let { throw it }
        return AlertReceipt(
            alertId = request.alertId,
            simulated = simulated,
            recipientCount = request.recipients.size
        )
    }
}

class AlertWorkflowTest {

    private fun newStore(fake: FakeSecureStore = FakeSecureStore()) =
        SecureStorePendingAlertStore(fake, Dispatchers.Unconfined)

    private fun draftRecord(alertId: String = "a1") = AlertRecord(
        alertId = alertId,
        state = AlertState.DRAFT,
        recipients = listOf(AlertRecipient("c1", "Amina", "+255 700 000 001")),
        messagePreview = "Demo alert body",
        createdAtEpochMs = 1_000L,
        updatedAtEpochMs = 1_000L
    )

    @Test
    fun draftToSimulatedDelivered() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val transport = FakeTransport()
        val workflow = AlertWorkflow(store, transport)

        val result = workflow.dispatch("a1")
        assertEquals(AlertState.SIMULATED_DELIVERED, result?.state)
        assertEquals(1, transport.calls.size)
        assertEquals("Demo alert body", transport.calls.single().message.body)
        assertEquals(1, transport.calls.single().recipients.size)
    }

    @Test
    fun failureThenRetry() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val failing = FakeTransport(error = AlertDeliveryException("no route"))
        val workflow = AlertWorkflow(store, failing)

        val failed = workflow.dispatch("a1")
        assertEquals(AlertState.FAILED, failed?.state)
        assertEquals("no route", failed?.lastError)

        // Retry through a healthy transport.
        val healthy = FakeTransport()
        val retryWorkflow = AlertWorkflow(store, healthy)
        val retried = retryWorkflow.retry("a1")
        assertEquals(AlertState.SIMULATED_DELIVERED, retried?.state)
        assertEquals(1, healthy.calls.size)
    }

    @Test
    fun nonSimulatedReceiptIsTreatedAsFailure() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val transport = FakeTransport(simulated = false)
        val workflow = AlertWorkflow(store, transport)
        val result = workflow.dispatch("a1")
        assertEquals(AlertState.FAILED, result?.state)
    }

    @Test
    fun duplicateDispatchIsSuppressed() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val gate = CompletableDeferred<Unit>()
        val transport = FakeTransport(gate = gate)
        val workflow = AlertWorkflow(store, transport)

        val first = async { workflow.dispatch("a1") }
        // Wait until the record reaches SENDING.
        withTimeout(5_000) {
            while (store.observeRecords().first().single().state != AlertState.SENDING) {
                delay(1)
            }
        }
        workflow.dispatch("a1") // suppressed duplicate
        gate.complete(Unit)
        first.await()

        assertEquals(1, transport.calls.size)
        assertEquals(
            AlertState.SIMULATED_DELIVERED,
            store.observeRecords().first().single().state
        )
    }

    @Test
    fun cancelDuringSendingWinsOverLateCompletion() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val gate = CompletableDeferred<Unit>()
        val transport = FakeTransport(gate = gate)
        val workflow = AlertWorkflow(store, transport)

        val job = async { workflow.dispatch("a1") }
        withTimeout(5_000) {
            while (store.observeRecords().first().single().state != AlertState.SENDING) {
                delay(1)
            }
        }
        assertTrue(workflow.cancel("a1"))
        gate.complete(Unit) // transport "completes" after cancel
        job.await()

        val final = store.observeRecords().first().single()
        assertEquals(AlertState.CANCELLED, final.state)
    }

    @Test
    fun cancelledDispatchLeavesNoDeliveryClaim() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val gate = CompletableDeferred<Unit>()
        val transport = FakeTransport(gate = gate)
        val workflow = AlertWorkflow(store, transport)

        val job = async { workflow.dispatch("a1") }
        withTimeout(5_000) {
            while (store.observeRecords().first().single().state != AlertState.SENDING) {
                delay(1)
            }
        }
        job.cancel() // simulate scope death / user leaving
        gate.complete(Unit)
        try { job.await() } catch (_: kotlinx.coroutines.CancellationException) { }

        // Interrupted dispatch returns the record to QUEUED for explicit retry.
        val state = store.observeRecords().first().single().state
        assertTrue(state == AlertState.QUEUED || state == AlertState.CANCELLED)
        assertTrue(state != AlertState.SIMULATED_DELIVERED)
    }

    @Test
    fun queuedRecordsNeverAutoResume() = runBlocking {
        val fake = FakeSecureStore()
        val first = newStore(fake)
        first.save(draftRecord().copy(state = AlertState.QUEUED))

        // Simulate process restart: new store + workflow, healthy transport.
        val transport = FakeTransport()
        val workflow = AlertWorkflow(newStore(fake), transport)
        // Merely observing must not dispatch anything.
        val record = workflow.record("a1")
        assertEquals(AlertState.QUEUED, record?.state)
        assertTrue(transport.calls.isEmpty())

        // Explicit resume drains the queue.
        assertEquals(1, workflow.resumeQueued())
        assertEquals(AlertState.SIMULATED_DELIVERED, workflow.record("a1")?.state)
        assertEquals(1, transport.calls.size)
    }

    @Test
    fun terminalRecordsCannotBeRedispatched() = runBlocking {
        val store = newStore()
        store.save(draftRecord().copy(state = AlertState.SIMULATED_DELIVERED))
        val transport = FakeTransport()
        val workflow = AlertWorkflow(store, transport)
        val result = workflow.dispatch("a1")
        assertEquals(AlertState.SIMULATED_DELIVERED, result?.state)
        assertTrue(transport.calls.isEmpty())
    }

    @Test
    fun cancelAllPendingCancelsCancellableLeavesTerminal() = runBlocking {
        val store = newStore()
        store.save(draftRecord("draft"))
        store.save(draftRecord("queued").copy(state = AlertState.QUEUED))
        store.save(draftRecord("done").copy(state = AlertState.SIMULATED_DELIVERED))
        store.save(draftRecord("failed").copy(state = AlertState.FAILED))
        val workflow = AlertWorkflow(store, FakeTransport())

        val cancelled = workflow.cancelAllPending()

        assertEquals(2, cancelled)
        val states = store.observeRecords().first().associate { it.alertId to it.state }
        assertEquals(AlertState.CANCELLED, states["draft"])
        assertEquals(AlertState.CANCELLED, states["queued"])
        assertEquals(AlertState.SIMULATED_DELIVERED, states["done"])
        assertEquals(AlertState.FAILED, states["failed"])
    }

    @Test
    fun cancelAllPendingOnEmptyStoreIsNoOp() = runBlocking {
        val workflow = AlertWorkflow(newStore(), FakeTransport())
        assertEquals(0, workflow.cancelAllPending())
    }

    @Test
    fun simulatedTransportEndToEnd() = runBlocking {
        val store = newStore()
        store.save(draftRecord())
        val workflow = AlertWorkflow(
            store,
            SimulatedAlertTransport(deliveryDelayMs = 0)
        )
        val result = workflow.dispatch("a1")
        assertEquals(AlertState.SIMULATED_DELIVERED, result?.state)
        assertEquals(null, result?.lastError)
    }
}

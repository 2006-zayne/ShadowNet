package com.shadownet.calculator.feature.alerts.presentation

import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.alerts.data.SecureStorePendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertStatusViewModelTest {

    private fun newVm(
        fake: FakeSecureStore = FakeSecureStore(),
        alertId: String? = null
    ): Pair<AlertStatusViewModel, SecureStorePendingAlertStore> {
        val store = SecureStorePendingAlertStore(fake, Dispatchers.Unconfined)
        val vm = AlertStatusViewModel(
            alertId,
            store,
            SimulatedAlertTransport(deliveryDelayMs = 0, ioDispatcher = Dispatchers.Unconfined),
            Dispatchers.Unconfined
        )
        return vm to store
    }

    private fun record(
        alertId: String,
        state: AlertState,
        createdAt: Long = 1_000L
    ) = AlertRecord(
        alertId = alertId,
        state = state,
        recipients = listOf(AlertRecipient("c1", "Amina", "+255 700 000 001")),
        messagePreview = "body",
        createdAtEpochMs = createdAt,
        updatedAtEpochMs = createdAt
    )

    @Test
    fun showsLatestRecordAndHonestLabel() = runBlocking {
        val (vm, store) = newVm()
        store.save(record("a1", AlertState.SIMULATED_DELIVERED, createdAt = 2_000L))
        store.save(record("a0", AlertState.CANCELLED, createdAt = 1_000L))

        val state = vm.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals("a1", state.latestRecord?.alertId)
        assertEquals(2, state.history.size)
        assertEquals(
            "Simulated delivery completed — no real alert was sent",
            state.statusLabel
        )
    }

    @Test
    fun neverClaimsRealDelivery() = runBlocking {
        val (vm, store) = newVm()
        store.save(record("a1", AlertState.SIMULATED_DELIVERED))
        val label = vm.uiState.value.statusLabel
        assertTrue(label.contains("Simulated"))
        assertTrue(!label.contains("help is coming", ignoreCase = true))
        assertTrue(!label.contains("responder", ignoreCase = true))
        assertTrue(!label.contains("delivered.", ignoreCase = true) ||
            label.contains("no real alert"))
    }

    @Test
    fun targetedAlertIdSelectsThatRecord() = runBlocking {
        val (vm, store) = newVm(alertId = "a0")
        store.save(record("a1", AlertState.SIMULATED_DELIVERED, createdAt = 2_000L))
        store.save(record("a0", AlertState.FAILED, createdAt = 1_000L))

        assertEquals("a0", vm.uiState.value.latestRecord?.alertId)
        assertTrue(vm.uiState.value.statusLabel.contains("Failed"))
    }

    @Test
    fun retryFailedRecord() = runBlocking {
        val (vm, store) = newVm(alertId = "a1")
        store.save(record("a1", AlertState.FAILED))
        vm.retry("a1")
        assertEquals(
            AlertState.SIMULATED_DELIVERED,
            store.observeRecords().first().single().state
        )
    }

    @Test
    fun cancelQueuedRecord() = runBlocking {
        val (vm, store) = newVm(alertId = "a1")
        store.save(record("a1", AlertState.QUEUED))
        vm.cancel("a1")
        assertEquals(
            AlertState.CANCELLED,
            store.observeRecords().first().single().state
        )
    }

    @Test
    fun resumeQueuedIsExplicitOnly() = runBlocking {
        val (vm, store) = newVm()
        store.save(record("a1", AlertState.QUEUED))
        // Nothing dispatched just by observing.
        assertEquals(AlertState.QUEUED, vm.uiState.value.latestRecord?.state)
        assertEquals(1, vm.queuedCount.value)

        vm.resumeQueued()
        assertEquals(
            AlertState.SIMULATED_DELIVERED,
            store.observeRecords().first().single().state
        )
        assertEquals(0, vm.queuedCount.value)
    }

    @Test
    fun emptyHistoryShowsNoAlerts() = runBlocking {
        val (vm, _) = newVm()
        val state = vm.uiState.value
        assertEquals(null, state.latestRecord)
        assertTrue(state.history.isEmpty())
        assertEquals("No alerts yet", state.statusLabel)
    }
}

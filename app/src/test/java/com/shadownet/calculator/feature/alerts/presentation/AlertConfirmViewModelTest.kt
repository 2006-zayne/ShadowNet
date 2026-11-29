package com.shadownet.calculator.feature.alerts.presentation

import com.shadownet.calculator.feature.alerts.data.AlertTransport
import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.alerts.data.SecureStorePendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertReceipt
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertRequest
import com.shadownet.calculator.feature.alerts.domain.AlertState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class CountingTransport : AlertTransport {
    var calls = 0
    override val transportId = "counting"
    override val isSimulation = true
    override suspend fun deliver(request: AlertRequest): AlertReceipt {
        calls++
        return AlertReceipt(request.alertId, simulated = true, recipientCount = request.recipients.size)
    }
}

class AlertConfirmViewModelTest {

    private fun draftStore(fake: FakeSecureStore = FakeSecureStore()) =
        SecureStorePendingAlertStore(fake, Dispatchers.Unconfined)

    private fun seedDraft(store: SecureStorePendingAlertStore, alertId: String = "a1") =
        AlertRecord(
            alertId = alertId,
            state = AlertState.DRAFT,
            recipients = listOf(AlertRecipient("c1", "Amina", "+255 700 000 001")),
            messagePreview = "Demo body",
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 1_000L
        )

    @Test
    fun loadsDraftRecipientsAndMessage() = runBlocking {
        val store = draftStore()
        store.save(seedDraft(store))
        val vm = AlertConfirmViewModel("a1", store, SimulatedAlertTransport(deliveryDelayMs = 0, ioDispatcher = Dispatchers.Unconfined), Dispatchers.Unconfined)

        val state = vm.uiState.value
        assertEquals(listOf("Amina"), state.recipients.map { it.name })
        assertEquals("Demo body", state.message)
        assertEquals(false, state.isSending)
        assertEquals(AlertState.DRAFT, vm.recordState.value)
    }

    @Test
    fun sendSimulatedReachesDeliveredAndNavigates() = runBlocking {
        val store = draftStore()
        store.save(seedDraft(store))
        val vm = AlertConfirmViewModel("a1", store, SimulatedAlertTransport(deliveryDelayMs = 0, ioDispatcher = Dispatchers.Unconfined), Dispatchers.Unconfined)

        var finished = false
        vm.sendSimulated { finished = true }
        assertTrue(finished)
        assertEquals(
            AlertState.SIMULATED_DELIVERED,
            store.observeRecords().first().single().state
        )
    }

    @Test
    fun duplicateSendIsSuppressed() = runBlocking {
        val store = draftStore()
        store.save(seedDraft(store))
        val transport = CountingTransport()
        val vm = AlertConfirmViewModel("a1", store, transport, Dispatchers.Unconfined)

        var finished = 0
        vm.sendSimulated { finished++ }
        vm.sendSimulated { finished++ }
        assertEquals(1, transport.calls)
        assertTrue(finished >= 1)
    }

    @Test
    fun cancelMarksRecordCancelled() = runBlocking {
        val store = draftStore()
        store.save(seedDraft(store))
        val vm = AlertConfirmViewModel("a1", store, SimulatedAlertTransport(deliveryDelayMs = 0, ioDispatcher = Dispatchers.Unconfined), Dispatchers.Unconfined)

        var cancelled = false
        vm.cancelAlert { cancelled = true }
        assertTrue(cancelled)
        assertEquals(
            AlertState.CANCELLED,
            store.observeRecords().first().single().state
        )
    }

    @Test
    fun missingRecordIsReported() = runBlocking {
        val store = draftStore()
        val vm = AlertConfirmViewModel("nope", store, SimulatedAlertTransport(deliveryDelayMs = 0, ioDispatcher = Dispatchers.Unconfined), Dispatchers.Unconfined)
        assertEquals(true, vm.isMissing.value)
    }
}

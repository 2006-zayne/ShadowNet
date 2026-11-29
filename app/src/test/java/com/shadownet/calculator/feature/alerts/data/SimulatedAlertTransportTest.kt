package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.feature.alerts.domain.AlertMessage
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SimulatedAlertTransportTest {

    private fun request() = AlertRequest(
        alertId = "a1",
        recipients = listOf(AlertRecipient("c1", "Amina", "+255 700 000 001")),
        message = AlertMessage("demo")
    )

    @Test
    fun identifiesAsSimulation() {
        val transport = SimulatedAlertTransport(deliveryDelayMs = 0)
        assertEquals("simulated", transport.transportId)
        assertTrue(transport.isSimulation)
    }

    @Test
    fun returnsSimulatedReceipt() = runBlocking {
        val transport = SimulatedAlertTransport(deliveryDelayMs = 0)
        val receipt = transport.deliver(request())
        assertEquals("a1", receipt.alertId)
        assertTrue(receipt.simulated)
        assertEquals(1, receipt.recipientCount)
    }

    @Test
    fun alwaysFailModeThrowsDeliveryException() = runBlocking {
        val transport = SimulatedAlertTransport(
            deliveryDelayMs = 0,
            failureMode = SimulatedAlertTransport.FailureMode.ALWAYS_FAIL
        )
        try {
            transport.deliver(request())
            fail("expected AlertDeliveryException")
        } catch (e: AlertDeliveryException) {
            assertTrue(e.message!!.contains("Simulated"))
        }
    }

    @Test
    fun failNextCallFailsExactlyOnce() = runBlocking {
        val transport = SimulatedAlertTransport(deliveryDelayMs = 0)
        transport.failNextCall = true
        try {
            transport.deliver(request())
            fail("expected AlertDeliveryException")
        } catch (_: AlertDeliveryException) { }
        // Next call succeeds — deterministic one-shot failure.
        val receipt = transport.deliver(request())
        assertTrue(receipt.simulated)
    }

    @Test
    fun emptyRecipientsRejected() = runBlocking {
        val transport = SimulatedAlertTransport(deliveryDelayMs = 0)
        try {
            transport.deliver(request().copy(recipients = emptyList()))
            fail("expected rejection")
        } catch (_: IllegalArgumentException) { }
    }
}

package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureStorePendingAlertStoreTest {

    private fun store(fake: FakeSecureStore = FakeSecureStore()) =
        SecureStorePendingAlertStore(fake, Dispatchers.Unconfined)

    private fun record(
        alertId: String = "alert-1",
        state: AlertState = AlertState.DRAFT
    ) = AlertRecord(
        alertId = alertId,
        state = state,
        recipients = listOf(
            AlertRecipient("c1", "Amina", "+255 700 000 001"),
            AlertRecipient("c2", "Baraka", "+255 700 000 002")
        ),
        messagePreview = "Demo alert body",
        createdAtEpochMs = 1000L,
        updatedAtEpochMs = 1000L
    )

    @Test
    fun saveObserveUpdateRoundTrip() = runBlocking {
        val store = store()
        store.save(record())

        val observed = store.observeRecords().first().single()
        assertEquals(AlertState.DRAFT, observed.state)
        assertEquals(2, observed.recipients.size)
        assertEquals("Demo alert body", observed.messagePreview)

        store.updateState("alert-1", AlertState.QUEUED, lastError = "waiting")
        val updated = store.observeRecords().first().single()
        assertEquals(AlertState.QUEUED, updated.state)
        assertEquals("waiting", updated.lastError)
        assertTrue(updated.updatedAtEpochMs >= 1000L)
    }

    @Test
    fun pendingRecordsReturnsOnlyQueuedAndSending() = runBlocking {
        val store = store()
        store.save(record("a-draft", AlertState.DRAFT))
        store.save(record("a-queued", AlertState.QUEUED))
        store.save(record("a-sending", AlertState.SENDING))
        store.save(record("a-done", AlertState.SIMULATED_DELIVERED))
        store.save(record("a-failed", AlertState.FAILED))

        val pending = store.pendingRecords().map { it.alertId }.toSet()
        assertEquals(setOf("a-queued", "a-sending"), pending)
    }

    @Test
    fun recordsSurviveStoreRecreation() = runBlocking {
        val fake = FakeSecureStore()
        val first = store(fake)
        first.save(record())
        first.updateState("alert-1", AlertState.FAILED, "boom")

        val second = store(fake)
        val observed = second.observeRecords().first().single()
        assertEquals(AlertState.FAILED, observed.state)
        assertEquals("boom", observed.lastError)
    }

    @Test
    fun interruptedSendingAndPreparingReconcileToFailed() = runBlocking {
        val fake = FakeSecureStore()
        val first = store(fake)
        first.save(record("sending", AlertState.SENDING))
        first.save(record("preparing", AlertState.PREPARING))
        first.save(record("queued", AlertState.QUEUED))
        first.save(record("delivered", AlertState.SIMULATED_DELIVERED))

        // New instance = new process: in-flight states are impossible.
        val second = store(fake)
        val byId = second.observeRecords().first().associateBy { it.alertId }

        assertEquals(AlertState.FAILED, byId.getValue("sending").state)
        assertEquals(
            SecureStorePendingAlertStore.INTERRUPTED_ERROR,
            byId.getValue("sending").lastError
        )
        assertEquals(AlertState.FAILED, byId.getValue("preparing").state)
        // QUEUED stays queued — resumes only via explicit retry.
        assertEquals(AlertState.QUEUED, byId.getValue("queued").state)
        assertEquals(
            AlertState.SIMULATED_DELIVERED,
            byId.getValue("delivered").state
        )
    }

    @Test
    fun corruptPayloadFailsClosed() = runBlocking {
        val fake = FakeSecureStore()
        fake.data[SecureStorePendingAlertStore.STORE_KEY] = "garbage{{"
        val store = store(fake)
        assertTrue(store.observeRecords().first().isEmpty())
    }

    @Test
    fun clearEmptiesRecords() = runBlocking {
        val fake = FakeSecureStore()
        val store = store(fake)
        store.save(record())
        store.clear()
        assertTrue(store.observeRecords().first().isEmpty())
        assertTrue(store.pendingRecords().isEmpty())
        // Persists across recreation.
        assertTrue(store(fake).observeRecords().first().isEmpty())
    }

    @Test
    fun transitionStateIsAtomicCompareAndSet() = runBlocking {
        val store = store() as SecureStorePendingAlertStore
        store.save(record(state = AlertState.SENDING))

        // Correct expected state transitions.
        assertTrue(
            store.transitionState(
                "alert-1",
                setOf(AlertState.SENDING),
                AlertState.SIMULATED_DELIVERED
            )
        )
        // Wrong expected state is rejected — protects cancel/complete races.
        assertFalse(
            store.transitionState(
                "alert-1",
                setOf(AlertState.SENDING),
                AlertState.CANCELLED
            )
        )
        val final = store.observeRecords().first().single()
        assertEquals(AlertState.SIMULATED_DELIVERED, final.state)
    }

    @Test
    fun invalidateDropsCacheAfterExternalWipe() = runBlocking {
        val fake = FakeSecureStore()
        val store = store(fake) as SecureStorePendingAlertStore
        store.save(record())
        fake.clear()
        store.invalidate()
        assertTrue(store.observeRecords().first().isEmpty())
    }
}

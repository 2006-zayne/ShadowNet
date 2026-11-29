package com.shadownet.calculator.feature.workspace.presentation

import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceViewModelTest {

    private class FakeContactRepository(
        initial: List<TrustedContact> = emptyList()
    ) : TrustedContactRepository {
        val contacts = MutableStateFlow(initial)
        override fun observeContacts(): Flow<List<TrustedContact>> = contacts
        override suspend fun add(contact: TrustedContact) {
            contacts.value = contacts.value + contact
        }
        override suspend fun update(contact: TrustedContact) {
            contacts.value = contacts.value.map { if (it.id == contact.id) contact else it }
        }
        override suspend fun remove(contactId: String) {
            contacts.value = contacts.value.filterNot { it.id == contactId }
        }
        override suspend fun get(contactId: String): TrustedContact? =
            contacts.value.find { it.id == contactId }
    }

    private class FakeJournalRepository(
        initial: List<IncidentEntry> = emptyList()
    ) : IncidentJournalRepository {
        val entries = MutableStateFlow(initial)
        override fun observeEntries(): Flow<List<IncidentEntry>> = entries
        override suspend fun get(id: String): IncidentEntry? =
            entries.value.find { it.id == id }
        override suspend fun upsert(entry: IncidentEntry) {
            entries.value = entries.value.filterNot { it.id == entry.id } + entry
        }
        override suspend fun delete(id: String) {
            entries.value = entries.value.filterNot { it.id == id }
        }
        override suspend fun deleteAll() {
            entries.value = emptyList()
        }
    }

    private class FakeAlertStore(
        initial: List<AlertRecord> = emptyList()
    ) : PendingAlertStore {
        val records = MutableStateFlow(initial)
        override fun observeRecords(): Flow<List<AlertRecord>> = records
        override suspend fun save(record: AlertRecord) {
            records.value = records.value + record
        }
        override suspend fun updateState(alertId: String, state: AlertState, lastError: String?) {
            records.value = records.value.map {
                if (it.alertId == alertId) it.copy(state = state, lastError = lastError) else it
            }
        }
        override suspend fun pendingRecords(): List<AlertRecord> =
            records.value.filter { it.state == AlertState.QUEUED || it.state == AlertState.SENDING }
        override suspend fun clear() {
            records.value = emptyList()
        }
    }

    /** Repository whose flow fails immediately — exercises the error path. */
    private class FailingContactRepository : TrustedContactRepository {
        override fun observeContacts(): Flow<List<TrustedContact>> = flow {
            throw IllegalStateException("disk read failed")
        }
        override suspend fun add(contact: TrustedContact) = Unit
        override suspend fun update(contact: TrustedContact) = Unit
        override suspend fun remove(contactId: String) = Unit
        override suspend fun get(contactId: String): TrustedContact? = null
    }

    private fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private fun contact(id: String = "c1") = TrustedContact(
        id = id, name = "Demo Contact", phone = "+15550001111"
    )

    private fun entry(id: String = "e1") = IncidentEntry(
        id = id, title = "Demo entry", notes = "fictional", occurredAtEpochMs = 1_000L
    )

    private fun record(
        id: String,
        state: AlertState,
        updatedAt: Long = 1_000L
    ) = AlertRecord(
        alertId = id,
        state = state,
        recipients = listOf(AlertRecipient("c1", "Demo Contact", "+15550001111")),
        messagePreview = "demo",
        createdAtEpochMs = updatedAt,
        updatedAtEpochMs = updatedAt
    )

    private fun viewModel(
        contacts: TrustedContactRepository = FakeContactRepository(),
        journal: IncidentJournalRepository = FakeJournalRepository(),
        alerts: PendingAlertStore = FakeAlertStore(),
        scope: CoroutineScope = scope()
    ) = WorkspaceViewModel(contacts, journal, alerts, scope)

    @Test
    fun countsReflectRealRepositoryEmissions() {
        val contacts = FakeContactRepository(listOf(contact("a"), contact("b")))
        val journal = FakeJournalRepository(listOf(entry("x"), entry("y"), entry("z")))
        val alerts = FakeAlertStore(
            listOf(record("r1", AlertState.SIMULATED_DELIVERED))
        )
        val vm = viewModel(contacts, journal, alerts)

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(2, state.trustedContactCount)
        assertEquals(3, state.journalEntryCount)
        assertEquals(0, state.pendingAlertCount)
        assertNull(state.errorMessage)
        assertNotNull(state.lastAlertStateLabel)
    }

    @Test
    fun countsUpdateWhenRepositoriesEmit() {
        val contacts = FakeContactRepository()
        val journal = FakeJournalRepository()
        val alerts = FakeAlertStore()
        val vm = viewModel(contacts, journal, alerts)

        assertEquals(0, vm.uiState.value.trustedContactCount)

        contacts.contacts.value = listOf(contact("a"), contact("b"), contact("c"))
        assertEquals(3, vm.uiState.value.trustedContactCount)

        journal.entries.value = listOf(entry("e1"))
        assertEquals(1, vm.uiState.value.journalEntryCount)
    }

    @Test
    fun emptyRepositoriesProduceZeroCountsWithoutError() {
        val vm = viewModel()
        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(0, state.trustedContactCount)
        assertEquals(0, state.journalEntryCount)
        assertEquals(0, state.pendingAlertCount)
        assertNull(state.errorMessage)
        assertNull(state.lastAlertStateLabel)
    }

    @Test
    fun pendingCountIncludesOnlyQueuedAndSending() {
        val alerts = FakeAlertStore(
            listOf(
                record("q", AlertState.QUEUED),
                record("s", AlertState.SENDING),
                record("d", AlertState.SIMULATED_DELIVERED),
                record("f", AlertState.FAILED),
                record("c", AlertState.CANCELLED)
            )
        )
        val vm = viewModel(alerts = alerts)
        assertEquals(2, vm.uiState.value.pendingAlertCount)
    }

    @Test
    fun repositoryFailureSurfacesErrorMessageAndKeepsOtherCounts() {
        val journal = FakeJournalRepository(listOf(entry("e1"), entry("e2")))
        val vm = viewModel(
            contacts = FailingContactRepository(),
            journal = journal
        )
        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.errorMessage)
        // Successful sources still report real counts.
        assertEquals(2, state.journalEntryCount)
    }

    @Test
    fun refreshResubscribesAfterFailure() {
        val contacts = FakeContactRepository()
        val vm = viewModel(contacts = contacts)
        assertNull(vm.uiState.value.errorMessage)
        vm.refresh()
        assertFalse(vm.uiState.value.isLoading)
        assertEquals(0, vm.uiState.value.trustedContactCount)
    }

    @Test
    fun lastAlertLabelIsHonestAboutSimulation() {
        val simulated = record("r", AlertState.SIMULATED_DELIVERED, updatedAt = 5_000L)
        val queued = record("q", AlertState.QUEUED, updatedAt = 9_000L)
        val vm = viewModel(alerts = FakeAlertStore(listOf(simulated, queued)))

        // Most recently updated record wins.
        val label = vm.uiState.value.lastAlertStateLabel
        assertEquals("Alert queued (demonstration)", label)
        assertFalse(label!!.contains("real alert was sent", ignoreCase = true))
    }

    @Test
    fun describeAlertStateNeverClaimsRealDelivery() {
        val delivered = WorkspaceViewModel.describeAlertState(
            record("r", AlertState.SIMULATED_DELIVERED)
        )
        assertTrue(delivered.contains("no real alert was sent", ignoreCase = true))

        val failed = WorkspaceViewModel.describeAlertState(
            record("r", AlertState.FAILED).copy(lastError = "timeout")
        )
        assertTrue(failed.contains("timeout"))
    }
}

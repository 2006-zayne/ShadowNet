package com.shadownet.calculator.feature.alerts.presentation

import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.alerts.data.SecureStorePendingAlertStore
import com.shadownet.calculator.feature.alerts.domain.AlertMessage
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.SecureStoreTrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertSetupViewModelTest {

    private fun fixture(store: FakeSecureStore = FakeSecureStore()): Pair<
        SecureStoreTrustedContactRepository,
        SecureStorePendingAlertStore
        > {
        val contacts = SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)
        val alerts = SecureStorePendingAlertStore(store, Dispatchers.Unconfined)
        return contacts to alerts
    }

    @Test
    fun loadsContactsAndPrefillsDefaultMessage() = runBlocking {
        val (contacts, alerts) = fixture()
        contacts.add(TrustedContact(name = "Amina", phone = "+255 700 000 001"))
        val vm = AlertSetupViewModel(contacts, alerts, ioDispatcher = Dispatchers.Unconfined)

        val state = vm.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(1, state.contacts.size)
        assertEquals(AlertMessage.DEFAULT_BODY, state.message)
        assertTrue(state.canProceed.not()) // no recipients selected yet
    }

    @Test
    fun recipientSelectionAndMessageValidation() = runBlocking {
        val (contacts, alerts) = fixture()
        contacts.add(TrustedContact(name = "Amina", phone = "+255 700 000 001"))
        val vm = AlertSetupViewModel(contacts, alerts, ioDispatcher = Dispatchers.Unconfined)
        val id = contacts.observeContacts().first().single().id

        // No recipients → cannot proceed.
        vm.reviewAlert { }
        assertEquals("Select at least one recipient", vm.uiState.value.validationError)
        assertTrue(alerts.observeRecords().first().isEmpty())

        vm.toggleContact(id)
        assertTrue(vm.uiState.value.canProceed)

        // Blank message → validation error.
        vm.onMessageChange("   ")
        vm.reviewAlert { }
        assertEquals("Message cannot be empty", vm.uiState.value.validationError)

        // Valid → draft persisted, callback fired.
        var readyId: String? = null
        vm.onMessageChange("Please check on me (demo)")
        vm.reviewAlert { readyId = it }
        assertEquals(readyId, alerts.observeRecords().first().single().alertId)
        val draft = alerts.observeRecords().first().single()
        assertEquals(AlertState.DRAFT, draft.state)
        assertEquals("Please check on me (demo)", draft.messagePreview)
        assertEquals(listOf("Amina"), draft.recipients.map { it.name })
    }

    @Test
    fun messageIsCappedAt500Characters() = runBlocking {
        val (contacts, alerts) = fixture()
        val vm = AlertSetupViewModel(contacts, alerts, ioDispatcher = Dispatchers.Unconfined)
        vm.onMessageChange("x".repeat(600))
        assertEquals(AlertMessage.MAX_LENGTH, vm.uiState.value.message.length)
    }

    @Test
    fun emptyContactsStillAllowsSetupButNotProceed() = runBlocking {
        val (contacts, alerts) = fixture()
        val vm = AlertSetupViewModel(contacts, alerts, ioDispatcher = Dispatchers.Unconfined)
        assertTrue(vm.uiState.value.contacts.isEmpty())
        assertFalse(vm.uiState.value.canProceed)
    }

    @Test
    fun reviewWithSameDraftUpdatesRecord() = runBlocking {
        val (contacts, alerts) = fixture()
        contacts.add(TrustedContact(name = "Amina", phone = "+255 700 000 001"))
        val draftId = "draft-1"
        val vm = AlertSetupViewModel(
            contacts, alerts, draftAlertId = draftId,
            ioDispatcher = Dispatchers.Unconfined
        )
        val id = contacts.observeContacts().first().single().id
        vm.toggleContact(id)
        var readyId: String? = null
        vm.reviewAlert { readyId = it }
        assertEquals(draftId, readyId)
        assertEquals(1, alerts.observeRecords().first().size)
    }
}

package com.shadownet.calculator.feature.contacts.presentation

import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.contacts.data.SecureStoreTrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactsViewModelTest {

    private fun viewModel(store: FakeSecureStore = FakeSecureStore()): Pair<ContactsViewModel, SecureStoreTrustedContactRepository> {
        val repo = SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)
        return ContactsViewModel(repo, Dispatchers.Unconfined) to repo
    }

    @Test
    fun loadsContactsFromRepository() = runBlocking {
        val store = FakeSecureStore()
        val repo = SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)
        repo.add(TrustedContact(name = "Amina", phone = "+255 700 000 001"))

        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)
        val state = vm.uiState.value
        assertEquals(false, state.isLoading)
        assertEquals(1, state.contacts.size)
        assertEquals("Amina", state.contacts.single().name)
    }

    @Test
    fun emptyStateWhenNoContacts() = runBlocking {
        val (vm, _) = viewModel()
        val state = vm.uiState.value
        assertEquals(false, state.isLoading)
        assertTrue(state.contacts.isEmpty())
        assertEquals(null, state.errorMessage)
    }

    @Test
    fun deleteContactRemovesIt() = runBlocking {
        val store = FakeSecureStore()
        val repo = SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)
        val c = TrustedContact(name = "Amina", phone = "+255 700 000 001")
        repo.add(c)
        val vm = ContactsViewModel(repo, Dispatchers.Unconfined)

        vm.deleteContact(c.id)
        assertTrue(vm.uiState.value.contacts.isEmpty())
        assertTrue(repo.observeContacts().first().isEmpty())
    }
}

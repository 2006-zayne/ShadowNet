package com.shadownet.calculator.feature.contacts.presentation

import com.shadownet.calculator.feature.contacts.data.FakeSecureStore
import com.shadownet.calculator.feature.contacts.data.SecureStoreTrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.ContactValidation
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactEditorViewModelTest {

    private fun repo(store: FakeSecureStore = FakeSecureStore()) =
        SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)

    @Test
    fun createModeValidatesAndSaves() = runBlocking {
        val repository = repo()
        val vm = ContactEditorViewModel(null, repository, Dispatchers.Unconfined)

        // Invalid: save must not persist anything.
        vm.onNameChange("   ")
        vm.onPhoneChange("123")
        vm.save()
        assertTrue(vm.uiState.value.validation is ContactValidation.Invalid)
        assertEquals(false, vm.uiState.value.isSaved)
        assertTrue(repository.observeContacts().first().isEmpty())

        // Valid input saves.
        vm.onNameChange("Amina")
        vm.onPhoneChange("+255 700 000 001")
        vm.onNoteChange("sister")
        vm.save()
        assertEquals(true, vm.uiState.value.isSaved)
        val saved = repository.observeContacts().first().single()
        assertEquals("Amina", saved.name)
        assertEquals("sister", saved.relationshipNote)
        assertNotNull(saved.id)
    }

    @Test
    fun overlongNoteBlocksSave() = runBlocking {
        val repository = repo()
        val vm = ContactEditorViewModel(null, repository, Dispatchers.Unconfined)
        vm.onNameChange("Amina")
        vm.onPhoneChange("+255 700 000 001")
        vm.onNoteChange("x".repeat(121))
        vm.save()
        assertTrue(vm.uiState.value.validation is ContactValidation.Invalid)
        assertTrue(repository.observeContacts().first().isEmpty())
    }

    @Test
    fun editModeLoadsAndUpdatesExisting() = runBlocking {
        val repository = repo()
        val existing = TrustedContact(
            name = "Amina",
            phone = "+255 700 000 001",
            relationshipNote = "sister"
        )
        repository.add(existing)

        val vm = ContactEditorViewModel(existing.id, repository, Dispatchers.Unconfined)
        // Unconfined scope runs the load eagerly; poll-free assert via state.
        val loaded = vm.uiState.value
        assertEquals("Amina", loaded.name)
        assertEquals("+255 700 000 001", loaded.phone)
        assertEquals("sister", loaded.relationshipNote)

        vm.onNameChange("Amina J.")
        vm.save()
        assertEquals(true, vm.uiState.value.isSaved)
        val updated = repository.observeContacts().first().single()
        assertEquals("Amina J.", updated.name)
        assertEquals(existing.id, updated.id)
        assertEquals(existing.createdAtEpochMs, updated.createdAtEpochMs)
    }

    @Test
    fun missingContactSurfacesError() = runBlocking {
        val repository = repo()
        val vm = ContactEditorViewModel("no-such-id", repository, Dispatchers.Unconfined)
        assertEquals("This contact could not be found", vm.uiState.value.saveError)
    }

    @Test
    fun doubleSaveIsIgnored() = runBlocking {
        val repository = repo()
        val vm = ContactEditorViewModel(null, repository, Dispatchers.Unconfined)
        vm.onNameChange("Amina")
        vm.onPhoneChange("+255 700 000 001")
        vm.save()
        vm.save()
        assertEquals(1, repository.observeContacts().first().size)
    }
}

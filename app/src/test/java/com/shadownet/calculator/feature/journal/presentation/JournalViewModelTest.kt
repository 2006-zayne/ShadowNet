package com.shadownet.calculator.feature.journal.presentation

import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.data.SecureStoreIncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.EntryValidation
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import com.shadownet.calculator.core.security.SecureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class MemorySecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    override fun read(key: String) = map[key]
    override fun write(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
}

class JournalViewModelTest {

    private lateinit var scope: CoroutineScope
    private lateinit var repository: IncidentJournalRepository

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        repository = SecureStoreIncidentJournalRepository(MemorySecureStore())
    }

    @After
    fun tearDown() { scope.cancel() }

    @Test
    fun listReflectsRepositoryAndDeleteWorks() = runBlocking {
        repository.upsert(IncidentEntry(title = "A", notes = "", occurredAtEpochMs = 1))
        val vm = JournalViewModel(repository, scope)

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(1, state.entries.size)

        vm.deleteEntry(state.entries.single().id)
        assertTrue(vm.uiState.value.entries.isEmpty())
    }

    @Test
    fun editorCreateDefaultsOccurredAtAndSaves() = runBlocking {
        var now = 5_000L
        val vm = EntryEditorViewModel(null, repository, nowEpochMs = { now }, scope)
        assertEquals(5_000L, vm.uiState.value.occurredAtEpochMs)

        vm.onTitleChange("Incident note")
        vm.onNotesChange("Fictional detail")
        vm.save()

        val state = vm.uiState.value
        assertTrue(state.isSaved)
        assertNull(state.saveError)
        val saved = repository.observeEntries().first().single()
        assertEquals("Incident note", saved.title)
        assertEquals(5_000L, saved.occurredAtEpochMs)
    }

    @Test
    fun editorRejectsBlankTitle() = runBlocking {
        val vm = EntryEditorViewModel(null, repository, nowEpochMs = { 1L }, scope)
        vm.onTitleChange("   ")
        vm.save()

        val state = vm.uiState.value
        assertFalse(state.isSaved)
        assertTrue(state.validation is EntryValidation.Invalid)
        assertTrue(repository.observeEntries().first().isEmpty())
    }

    @Test
    fun editorRequiresOccurredAt() = runBlocking {
        val vm = EntryEditorViewModel(null, repository, nowEpochMs = { 0L }, scope)
        vm.onTitleChange("T")
        vm.save()
        assertEquals("Choose the date and time of the event", vm.uiState.value.saveError)
        assertTrue(repository.observeEntries().first().isEmpty())
    }

    @Test
    fun editorLoadsExistingEntryForEdit() = runBlocking {
        val existing = IncidentEntry(
            title = "Old", notes = "N", occurredAtEpochMs = 42L,
            createdAtEpochMs = 10L, updatedAtEpochMs = 10L
        )
        repository.upsert(existing)

        val vm = EntryEditorViewModel(existing.id, repository, nowEpochMs = { 99L }, scope)
        val state = vm.uiState.value
        assertEquals("Old", state.title)
        assertEquals("N", state.notes)
        assertEquals(42L, state.occurredAtEpochMs)

        vm.onNotesChange("Updated")
        vm.save()
        val saved = repository.get(existing.id)!!
        assertEquals("Updated", saved.notes)
        assertEquals(10L, saved.createdAtEpochMs)
    }

    @Test
    fun detailViewModelExposesEntryAndDelete() = runBlocking {
        val e = IncidentEntry(title = "D", notes = "", occurredAtEpochMs = 7L)
        repository.upsert(e)
        val vm = JournalDetailViewModel(e.id, repository, scope)
        assertEquals(e.id, vm.uiState.value.entry?.id)

        var deleted = false
        vm.deleteEntry { deleted = true }
        assertTrue(deleted)
        assertNull(vm.uiState.value.entry)
    }
}

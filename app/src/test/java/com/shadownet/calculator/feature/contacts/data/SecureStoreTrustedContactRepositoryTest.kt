package com.shadownet.calculator.feature.contacts.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** In-memory SecureStore fake — stands in for the encrypted store in JVM tests. */
class FakeSecureStore : SecureStore {
    val data = mutableMapOf<String, String>()
    override fun read(key: String): String? = data[key]
    override fun write(key: String, value: String) { data[key] = value }
    override fun remove(key: String) { data.remove(key) }
    override fun clear() { data.clear() }
}

class SecureStoreTrustedContactRepositoryTest {

    private fun repo(store: FakeSecureStore = FakeSecureStore()) =
        SecureStoreTrustedContactRepository(store, Dispatchers.Unconfined)

    private fun contact(name: String = "Amina", phone: String = "+255 700 000 001") =
        TrustedContact(name = name, phone = phone, relationshipNote = "sister")

    @Test
    fun addObserveAndGetRoundTrip() = runBlocking {
        val repository = repo()
        val c = contact()
        repository.add(c)

        assertEquals(listOf(c), repository.observeContacts().first())
        assertEquals(c, repository.get(c.id))
    }

    @Test
    fun updateAndRemoveMutatePersistedList() = runBlocking {
        val store = FakeSecureStore()
        val repository = repo(store)
        val c = contact()
        repository.add(c)

        val updated = c.copy(name = "Amina J.", phone = "+255 711 000 002")
        repository.update(updated)
        assertEquals(listOf(updated), repository.observeContacts().first())

        repository.remove(c.id)
        assertTrue(repository.observeContacts().first().isEmpty())
        assertNull(repository.get(c.id))
    }

    @Test
    fun contactsSurviveRepositoryRecreation() = runBlocking {
        val store = FakeSecureStore()
        val first = repo(store)
        val c1 = contact("Amina")
        val c2 = contact("Baraka", "+255 722 000 003")
        first.add(c1)
        first.add(c2)

        // Simulates process restart: brand-new repository over same store.
        val second = repo(store)
        assertEquals(setOf(c1.id, c2.id), second.observeContacts().first().map { it.id }.toSet())
    }

    @Test
    fun storedPayloadIsJsonNotPlaintextFields() = runBlocking {
        val store = FakeSecureStore()
        val repository = repo(store)
        repository.add(contact())
        val raw = store.data[SecureStoreTrustedContactRepository.STORE_KEY]!!
        assertTrue(raw.startsWith("["))
        // SecureStore ciphertext would not be readable JSON; the fake stores what
        // the repo writes, proving serialization shape only.
    }

    @Test
    fun corruptPayloadFailsClosedToEmpty() = runBlocking {
        val store = FakeSecureStore()
        store.data[SecureStoreTrustedContactRepository.STORE_KEY] = "{not json"
        val repository = repo(store)
        assertTrue(repository.observeContacts().first().isEmpty())
        // Mutations still work after corrupt data.
        val c = contact()
        repository.add(c)
        assertEquals(listOf(c), repository.observeContacts().first())
    }

    @Test
    fun validationIsEnforcedOnWrite() = runBlocking {
        val repository = repo()
        try {
            repository.add(TrustedContact(name = "  ", phone = "123"))
            fail("blank name should be rejected")
        } catch (_: IllegalArgumentException) { }
        try {
            repository.add(contact().copy(phone = "12"))
            fail("phone with <3 digits should be rejected")
        } catch (_: IllegalArgumentException) { }
        try {
            repository.add(contact().copy(relationshipNote = "x".repeat(121)))
            fail("overlong note should be rejected")
        } catch (_: IllegalArgumentException) { }
        assertTrue(repository.observeContacts().first().isEmpty())
    }

    @Test
    fun duplicateIdAndMissingUpdateAreRejected() = runBlocking {
        val repository = repo()
        val c = contact()
        repository.add(c)
        try {
            repository.add(c.copy(name = "Other"))
            fail("duplicate id should be rejected")
        } catch (_: IllegalArgumentException) { }
        try {
            repository.update(c.copy(id = "does-not-exist"))
            fail("update of missing contact should be rejected")
        } catch (_: IllegalArgumentException) { }
    }

    @Test
    fun concurrentMutationsDoNotLoseUpdates() = runBlocking {
        val repository = repo()
        val jobs = (1..10).map { i ->
            launch { repository.add(contact("Person$i", "+255 700 000 ${100 + i}")) }
        }
        jobs.forEach { it.join() }
        assertEquals(10, repository.observeContacts().first().size)
    }

    @Test
    fun observeEmitsMutations() = runBlocking {
        val repository = repo()
        val seen = mutableListOf<List<TrustedContact>>()
        val job = launch {
            repository.observeContacts().collect { seen.add(it) }
        }
        yield()
        repository.add(contact())
        yield()
        repository.remove(repository.observeContacts().first().single().id)
        yield()
        job.cancel()
        assertTrue(seen.size >= 3) // initial empty + add + remove
        assertTrue(seen.last().isEmpty())
    }

    @Test
    fun invalidateDropsCacheAfterExternalWipe() = runBlocking {
        val store = FakeSecureStore()
        val repository = repo(store) as SecureStoreTrustedContactRepository
        repository.add(contact())
        assertEquals(1, repository.observeContacts().first().size)

        // Simulate privacy "delete all private data".
        store.clear()
        // Without invalidate the cache would still serve the old list.
        repository.invalidate()
        assertTrue(repository.observeContacts().first().isEmpty())
    }
}

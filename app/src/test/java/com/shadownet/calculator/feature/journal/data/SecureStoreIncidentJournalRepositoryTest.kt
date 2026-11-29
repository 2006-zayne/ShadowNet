package com.shadownet.calculator.feature.journal.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.journal.domain.EntryValidation
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory SecureStore fake; stands in for the encrypted FileSecureStore. */
private class FakeSecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    var failWrites = false

    override fun read(key: String): String? = map[key]
    override fun write(key: String, value: String) {
        if (failWrites) error("write failed")
        map[key] = value
    }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
    fun raw(key: String): String? = map[key]
}

class SecureStoreIncidentJournalRepositoryTest {

    private fun entry(
        title: String = "Test entry",
        notes: String = "Fictional notes",
        occurredAt: Long = 1_000L
    ) = IncidentEntry(title = title, notes = notes, occurredAtEpochMs = occurredAt)

    @Test
    fun upsertAndGetRoundTrip() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        val e = entry(title = "  Padded title  ")
        repo.upsert(e)

        val stored = repo.get(e.id)!!
        assertEquals("Padded title", stored.title)
        assertEquals(e.notes, stored.notes)
        assertEquals(e.occurredAtEpochMs, stored.occurredAtEpochMs)
        assertTrue(stored.createdAtEpochMs > 0)
        assertEquals(stored.createdAtEpochMs, stored.updatedAtEpochMs)
    }

    @Test
    fun observeEntriesIsNewestFirst() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        repo.upsert(entry(title = "Old", occurredAt = 100L))
        repo.upsert(entry(title = "New", occurredAt = 300L))
        repo.upsert(entry(title = "Mid", occurredAt = 200L))

        val titles = repo.observeEntries().first().map { it.title }
        assertEquals(listOf("New", "Mid", "Old"), titles)
    }

    @Test
    fun updatePreservesCreatedAtAndBumpsUpdatedAt() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        val e = entry()
        repo.upsert(e)
        val created = repo.get(e.id)!!.createdAtEpochMs

        Thread.sleep(2)
        repo.upsert(e.copy(notes = "edited", updatedAtEpochMs = 1L))
        val updated = repo.get(e.id)!!
        assertEquals("edited", updated.notes)
        assertEquals(created, updated.createdAtEpochMs)
        assertTrue(updated.updatedAtEpochMs > created)
    }

    @Test
    fun deleteRemovesSingleEntry() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        val a = entry(title = "A"); val b = entry(title = "B")
        repo.upsert(a); repo.upsert(b)
        repo.delete(a.id)

        val remaining = repo.observeEntries().first()
        assertEquals(listOf(b.id), remaining.map { it.id })
        assertNull(repo.get(a.id))
    }

    @Test
    fun deleteAllEmptiesStoreAndState() = runBlocking {
        val store = FakeSecureStore()
        val repo = SecureStoreIncidentJournalRepository(store)
        repo.upsert(entry()); repo.upsert(entry(title = "B"))
        repo.deleteAll()

        assertTrue(repo.observeEntries().first().isEmpty())
        assertNull(store.raw("incident_journal"))
    }

    @Test
    fun persistsAcrossRepositoryInstances() = runBlocking {
        val store = FakeSecureStore()
        val repo1 = SecureStoreIncidentJournalRepository(store)
        val e = entry(notes = "line1\nline2 \"quoted\" \\ backslash")
        repo1.upsert(e)

        // Simulates process restart: new repository over the same store.
        val repo2 = SecureStoreIncidentJournalRepository(store)
        val loaded = repo2.observeEntries().first().single()
        assertEquals(e.id, loaded.id)
        assertEquals(e.notes, loaded.notes)
    }

    @Test
    fun corruptPayloadTreatedAsEmptyNotPlaintext() = runBlocking {
        val store = FakeSecureStore()
        store.write("incident_journal", "{not valid json!!!")
        val repo = SecureStoreIncidentJournalRepository(store)
        assertTrue(repo.observeEntries().first().isEmpty())
        assertNull(repo.get("anything"))
    }

    @Test
    fun staleUpsertAfterDeleteAllIsDropped() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        repo.upsert(entry(title = "Keep?"))
        repo.deleteAll()

        // Simulate an in-flight save whose timestamps predate the wipe.
        val stale = entry(title = "Stale").copy(updatedAtEpochMs = 1L)
        repo.upsert(stale)

        assertTrue(repo.observeEntries().first().isEmpty())
    }

    @Test
    fun freshUpsertAfterDeleteAllIsAllowed() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        repo.deleteAll()
        repo.upsert(entry(title = "Fresh"))
        assertEquals(1, repo.observeEntries().first().size)
    }

    @Test
    fun concurrentMutationsAreSerialized() = runBlocking {
        val repo = SecureStoreIncidentJournalRepository(FakeSecureStore())
        (1..25).map { i ->
            this@runBlocking.async { repo.upsert(entry(title = "E$i", occurredAt = i.toLong())) }
        }.forEach { it.await() }

        val entries = repo.observeEntries().first()
        assertEquals(25, entries.size)
        assertEquals((1L..25L).toList(), entries.map { it.occurredAtEpochMs }.sorted())
    }

    @Test
    fun entryValidationContract() {
        assertTrue(IncidentEntry.validate("", "notes") is EntryValidation.Invalid)
        assertTrue(
            IncidentEntry.validate("x".repeat(IncidentEntry.MAX_TITLE_LENGTH + 1), "n")
                is EntryValidation.Invalid
        )
        assertTrue(
            IncidentEntry.validate("t", "x".repeat(IncidentEntry.MAX_NOTES_LENGTH + 1))
                is EntryValidation.Invalid
        )
        assertTrue(IncidentEntry.validate("Title", "") is EntryValidation.Valid)
        // Titles/notes are trimmed before validation.
        assertTrue(IncidentEntry.validate("  Title  ", "  ") is EntryValidation.Valid)
    }

    @Test
    fun codecRoundTripsSpecialCharacters() {
        val entries = listOf(
            IncidentEntry(
                id = "id1", title = "Q\"uote", notes = "new\nline\ttab\\slash\r\nend",
                occurredAtEpochMs = 5, createdAtEpochMs = 6, updatedAtEpochMs = 7
            ),
            IncidentEntry(
                id = "id2", title = "Emoji-free unicode: café — naïve",
                notes = "", occurredAtEpochMs = 1, createdAtEpochMs = 2, updatedAtEpochMs = 3
            )
        )
        val decoded = JournalJsonCodec.decode(JournalJsonCodec.encode(entries))
        assertEquals(entries, decoded)
    }

    @Test
    fun codecRejectsGarbage() {
        assertTrue(JournalJsonCodec.decode(null).isEmpty())
        assertTrue(JournalJsonCodec.decode("").isEmpty())
        assertTrue(JournalJsonCodec.decode("not json").isEmpty())
        assertTrue(JournalJsonCodec.decode("[{").isEmpty())
    }
}

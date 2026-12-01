package com.shadownet.calculator.feature.evidence.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.IntegrityState
import com.shadownet.calculator.feature.evidence.domain.IntegrityVerification
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** In-memory SecureStore fake; stands in for the encrypted FileSecureStore. */
private class FakeEvidenceSecureStore : SecureStore {
    private val map = mutableMapOf<String, String>()
    override fun read(key: String): String? = map[key]
    override fun write(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
}

/**
 * JVM tests for [FileEvidenceRepository] (SNET-07 WP29): commit round-trip,
 * metadata persistence, integrity verification, tamper detection, journal
 * associations, deletion, orphan cleanup and wipe coordination. SessionManager
 * is left unwired so requireSession passes; session-lock behavior is covered
 * by the generation-guard design and android-side verification.
 */
class FileEvidenceRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var secureStore: FakeEvidenceSecureStore
    private lateinit var key: javax.crypto.spec.SecretKeySpec
    private lateinit var repo: FileEvidenceRepository
    private val random = SecureRandom()

    @Before
    fun setUp() {
        root = tmp.newFolder("vault")
        secureStore = FakeEvidenceSecureStore()
        key = EvidenceContainerCodec.generateKey()
        repo = FileEvidenceRepository(
            rootDir = root,
            secureStore = secureStore,
            keyProvider = { key }
        )
    }

    @After
    fun tearDown() {
        runBlocking { repo.deleteAll() }
        root.deleteRecursively()
    }

    private fun request(
        bytes: ByteArray = ByteArray(512).also { random.nextBytes(it) },
        title: String = "Test evidence",
        type: EvidenceType = EvidenceType.PHOTO,
        journalIds: List<String> = emptyList()
    ) = EvidenceStoreRequest(
        type = type,
        source = EvidenceSource.IMPORT,
        title = title,
        mimeType = "application/octet-stream",
        journalEntryIds = journalIds,
        inputStream = ByteArrayInputStream(bytes)
    )

    @Test
    fun storeAndObserveRoundTrip() = runBlocking {
        val plain = ByteArray(1024).also { random.nextBytes(it) }
        val item = repo.storeEvidence(request(bytes = plain, title = "  Vacation photo  "))

        assertEquals("Vacation photo", item.title)
        assertEquals(1024L, item.sizeBytes)
        assertTrue(item.encryptedSizeBytes > item.sizeBytes)
        assertTrue(item.contentSha256Hex.matches(Regex("[0-9a-f]{64}")))
        assertEquals(IntegrityState.UNVERIFIED, item.integrity)

        val observed = repo.observeInventory().first()
        assertEquals(listOf(item.id), observed.map { it.id })
        assertEquals(item, repo.get(item.id))
    }

    @Test
    fun metadataPersistsAcrossRepositoryInstances() = runBlocking {
        val item = repo.storeEvidence(request(title = "Persisted"))
        // New repository instance over the same root + store must reload index.
        val repo2 = FileEvidenceRepository(
            rootDir = root, secureStore = secureStore, keyProvider = { key }
        )
        val reloaded = repo2.get(item.id)
        assertNotNull(reloaded)
        assertEquals("Persisted", reloaded!!.title)
    }

    @Test
    fun materializeReturnsOriginalBytes() = runBlocking {
        val plain = ByteArray(2048).also { random.nextBytes(it) }
        val item = repo.storeEvidence(request(bytes = plain))
        val file = repo.materialize(item.id)
        try {
            assertArrayEquals(plain, file.readBytes())
        } finally {
            repo.releaseMaterialized(file)
        }
        assertFalse(file.exists())
    }

    @Test
    fun exportStreamsDecryptedBytes() = runBlocking {
        val plain = ByteArray(1500).also { random.nextBytes(it) }
        val item = repo.storeEvidence(request(bytes = plain))
        val out = ByteArrayOutputStream()
        repo.export(item.id, out)
        assertArrayEquals(plain, out.toByteArray())
    }

    @Test
    fun verifyIntegrityPassesAndMarksVerified() = runBlocking {
        val item = repo.storeEvidence(request())
        assertEquals(IntegrityVerification.VERIFIED, repo.verifyIntegrity(item.id))
        assertEquals(IntegrityState.VERIFIED, repo.get(item.id)!!.integrity)
    }

    @Test
    fun tamperedBlobFailsVerification() = runBlocking {
        val item = repo.storeEvidence(request())
        val blob = File(root, "blobs/${item.id}.ev")
        assertTrue(blob.exists())
        RandomAccessFileEdit.flipByte(blob, blob.length() - 10)
        assertEquals(IntegrityVerification.FAILED, repo.verifyIntegrity(item.id))
        assertEquals(IntegrityState.FAILED, repo.get(item.id)!!.integrity)
    }

    @Test
    fun missingBlobReportsUnavailable() = runBlocking {
        val item = repo.storeEvidence(request())
        File(root, "blobs/${item.id}.ev").delete()
        assertEquals(IntegrityVerification.UNAVAILABLE, repo.verifyIntegrity(item.id))
        assertEquals(IntegrityState.UNAVAILABLE, repo.get(item.id)!!.integrity)
    }

    @Test
    fun updateDetailsChangesTitleAndDescription() = runBlocking {
        val item = repo.storeEvidence(request(title = "Old"))
        repo.updateDetails(item.id, "New title", "New notes")
        val updated = repo.get(item.id)!!
        assertEquals("New title", updated.title)
        assertEquals("New notes", updated.description)
    }

    @Test
    fun journalAttachDetachDoesNotDeleteEvidence() = runBlocking {
        val item = repo.storeEvidence(request())
        repo.attachToJournal(item.id, "entry-1")
        repo.attachToJournal(item.id, "entry-2")
        assertEquals(listOf("entry-1", "entry-2"), repo.journalAssociations(item.id))
        assertTrue(repo.get(item.id)!!.journalEntryIds.containsAll(listOf("entry-1", "entry-2")))

        repo.detachFromJournal(item.id, "entry-1")
        assertEquals(listOf("entry-2"), repo.journalAssociations(item.id))
        // Evidence item itself is untouched.
        assertNotNull(repo.get(item.id))
    }

    @Test
    fun deleteRemovesItemAndBlob() = runBlocking {
        val item = repo.storeEvidence(request())
        val blob = File(root, "blobs/${item.id}.ev")
        assertTrue(blob.exists())
        repo.delete(item.id)
        assertNull(repo.get(item.id))
        assertFalse(blob.exists())
        assertTrue(repo.observeInventory().first().isEmpty())
    }

    @Test
    fun deleteAllWipesBlobsMetadataAndStaging() = runBlocking {
        repo.storeEvidence(request())
        repo.storeEvidence(request(type = EvidenceType.AUDIO))
        // Simulate leftover staging/orphan state.
        File(root, ".staging/orphan.part").apply {
            parentFile.mkdirs(); writeBytes(byteArrayOf(1, 2, 3))
        }
        repo.deleteAll()
        assertTrue(repo.observeInventory().first().isEmpty())
        assertTrue(File(root, "blobs").listFiles()?.isEmpty() != false)
        assertFalse(File(root, ".staging/orphan.part").exists())
        assertTrue(secureStore.read("evidence_index") == null ||
            secureStore.read("evidence_index")!!.contains("[]"))
    }

    @Test
    fun plaintextFileDeletedOnlyAfterSuccessfulCommit() = runBlocking {
        val temp = File(root, "capture-tmp.bin")
        temp.writeBytes(ByteArray(300).also { random.nextBytes(it) })
        val item = repo.storeEvidence(
            EvidenceStoreRequest(
                type = EvidenceType.PHOTO,
                source = EvidenceSource.CAPTURE_PHOTO,
                title = "Capture",
                mimeType = "image/jpeg",
                plaintextFile = temp
            )
        )
        assertFalse(temp.exists())
        assertEquals(300L, item.sizeBytes)
    }

    @Test
    fun usageReflectsStoredItems() = runBlocking {
        repo.storeEvidence(request(bytes = ByteArray(100)))
        repo.storeEvidence(request(bytes = ByteArray(200), type = EvidenceType.VIDEO))
        val usage = repo.usage()
        assertEquals(2, usage.itemCount)
        assertEquals(300L, usage.plaintextBytes)
        assertTrue(usage.encryptedBytes > 0)
        assertTrue(usage.byType.containsKey(EvidenceType.PHOTO))
        assertTrue(usage.byType.containsKey(EvidenceType.VIDEO))
    }

    @Test
    fun emptyTitleGetsDefault() = runBlocking {
        val item = repo.storeEvidence(request(title = "   "))
        assertEquals("Photo", item.title)
    }

    @Test
    fun missingSourceRejected() = runBlocking {
        try {
            repo.storeEvidence(
                EvidenceStoreRequest(
                    type = EvidenceType.DOCUMENT,
                    source = EvidenceSource.IMPORT,
                    title = "x",
                    mimeType = "application/pdf"
                )
            )
            fail("expected EvidenceStoreException")
        } catch (e: EvidenceStoreException) {
            // expected
        }
    }

    @Test
    fun concurrentStoresAllPersist() = runBlocking {
        val jobs = (1..8).map {
            async { repo.storeEvidence(request(title = "item-$it")) }
        }
        val items = jobs.map { it.await() }
        assertEquals(8, items.map { it.id }.toSet().size)
        assertEquals(8, repo.observeInventory().first().size)
    }

    private object RandomAccessFileEdit {
        fun flipByte(file: File, offset: Long) {
            java.io.RandomAccessFile(file, "rw").use { raf ->
                raf.seek(offset)
                val b = raf.read()
                raf.seek(offset)
                raf.write(b xor 0xFF)
            }
        }
    }
}

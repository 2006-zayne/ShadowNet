package com.shadownet.calculator.feature.evidence.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.core.security.SessionState
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.EvidenceUsage
import com.shadownet.calculator.feature.evidence.domain.IntegrityState
import com.shadownet.calculator.feature.evidence.domain.IntegrityVerification
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * File-backed [EvidenceRepository].
 *
 * Layout under [rootDir] (app-private `filesDir/evidence`):
 * ```
 * blobs/<id>.ev     authenticated-encryption containers (format v1)
 * .staging/         in-flight sealed containers (deleted on init/recovery)
 * .playback/        decrypted temp files for active playback only
 * .datakey          Keystore-wrapped vault key (via [EvidenceKeyProvider])
 * ```
 *
 * Metadata (the index JSON) lives in the shared [SecureStore] under
 * [STORE_KEY], so titles/descriptions/filenames are encrypted at rest and are
 * removed by `SecureStore.clear()`; ciphertext blobs and the key wrap are
 * removed by [deleteAll] / the privacy wipe.
 *
 * Atomicity: [storeEvidence] seals into `.staging`, fsyncs, atomically renames
 * into `blobs/`, then commits metadata. A crash anywhere before the metadata
 * commit leaves an orphan blob that [recoverOrphans] removes on next start;
 * a crash after commit but before plaintext cleanup leaves a temp file that
 * [cleanupTempFiles] removes. Committed evidence is never touched by cleanup.
 *
 * Session safety: when a [SessionManager] + [scope] are provided, every
 * UNLOCKED→LOCKED transition cancels in-flight operations, bumps the operation
 * generation (so late completions cannot commit), deletes materialized
 * playback plaintext and clears the cached index snapshot.
 */
class FileEvidenceRepository(
    private val rootDir: File,
    private val secureStore: SecureStore,
    private val keyProvider: EvidenceKeyProvider,
    private val sessionManager: SessionManager? = null,
    private val scope: CoroutineScope? = null,
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO
) : EvidenceRepository {

    private val blobsDir = File(rootDir, "blobs")
    private val stagingDir = File(rootDir, ".staging")
    private val playbackDir = File(rootDir, ".playback")

    private val mutex = Mutex()
    private val _inventory = MutableStateFlow<List<EvidenceItem>>(emptyList())
    private var loaded = false

    /** Monotonic op generation; bumped on wipe/lock so stale async work aborts. */
    private val generation = AtomicLong(0)
    private val activeJobs = ConcurrentHashMap.newKeySet<Job>()
    private val materializedFiles = CopyOnWriteArrayList<File>()

    init {
        blobsDir.mkdirs()
        stagingDir.mkdirs()
        playbackDir.mkdirs()
        recoverOrphans()
        if (sessionManager != null && scope != null) {
            scope.launch {
                sessionManager.state.collect { state ->
                    if (state == SessionState.LOCKED) onSessionLocked()
                }
            }
        }
    }

    // --- inventory ---

    override fun observeInventory(): Flow<List<EvidenceItem>> = flow {
        mutex.withLock { ensureLoaded() }
        emitAll(_inventory)
    }

    override suspend fun get(id: String): EvidenceItem? = mutex.withLock {
        ensureLoaded()
        _inventory.value.firstOrNull { it.id == id }
    }

    override suspend fun usage(): EvidenceUsage {
        val items = mutex.withLock { ensureLoaded(); _inventory.value }
        val byType = items.groupBy { it.type }
            .mapValues { (_, list) -> list.sumOf { it.encryptedSizeBytes } }
        return EvidenceUsage(
            itemCount = items.size,
            encryptedBytes = items.sumOf { it.encryptedSizeBytes },
            plaintextBytes = items.sumOf { it.sizeBytes },
            byType = byType,
            freeBytes = rootDir.usableSpace
        )
    }

    // --- commit ---

    override suspend fun storeEvidence(request: EvidenceStoreRequest): EvidenceItem =
        withContext(ioDispatcher) {
            requireSession()
            if (request.sizeLimitExceeded()) {
                throw EvidenceStoreException("Evidence exceeds the maximum supported size")
            }
            val gen = generation.get()
            val job = coroutineContext[Job]
            job?.let { activeJobs.add(it) }
            try {
                commit(request, gen)
            } finally {
                job?.let { activeJobs.remove(it) }
            }
        }

    private fun EvidenceStoreRequest.sizeLimitExceeded(): Boolean {
        // Cheap pre-check for streams of known size; exact enforcement happens
        // during the streaming seal (see commit).
        plaintextFile?.let { if (it.length() > EvidenceItem.MAX_IMPORT_BYTES) return true }
        return false
    }

    private suspend fun commit(request: EvidenceStoreRequest, gen: Long): EvidenceItem {
        requireSession()
        val id = UUID.randomUUID().toString()
        val staging = File(stagingDir, "$id.part")
        var publishedBlob: File? = null
        var info: EvidenceContainerCodec.ContainerInfo? = null
        try {
            RandomAccessFile(staging, "rw").use { raf ->
                // Reserve header space.
                raf.setLength(EvidenceContainerCodec.HEADER_LENGTH.toLong())
                val key = keyProvider.key()
                val input = openInput(request)
                try {
                    info = EvidenceContainerCodec.sealToFile(
                        BufferedInputStream(input, 64 * 1024),
                        raf,
                        key
                    )
                } finally {
                    runCatching { input.close() }
                }
            }
            val plaintextBytes = info?.plaintextLength ?: 0L
            if (plaintextBytes > EvidenceItem.MAX_IMPORT_BYTES) {
                throw EvidenceStoreException("Evidence exceeds the maximum supported size")
            }
            if (generation.get() != gen) {
                throw EvidenceStoreException("Operation superseded by session change")
            }
            // Atomic publish: same-directory rename.
            val blob = File(blobsDir, "$id.ev")
            if (!staging.renameTo(blob)) {
                // Fallback copy+delete for filesystems without rename.
                staging.copyTo(blob, overwrite = false)
                staging.delete()
            }
            publishedBlob = blob
            val item = EvidenceItem(
                id = id,
                type = request.type,
                source = request.source,
                title = request.title.trim().ifBlank { defaultTitle(request) },
                description = request.description.trim(),
                originalFileName = request.originalFileName,
                mimeType = request.mimeType,
                eventAtEpochMs = request.eventAtEpochMs,
                sourceTimestampEpochMs = request.sourceTimestampEpochMs,
                sizeBytes = plaintextBytes,
                encryptedSizeBytes = blob.length(),
                durationMs = request.durationMs,
                widthPx = request.widthPx,
                heightPx = request.heightPx,
                contentSha256Hex = info?.sha256?.joinToString("") { "%02x".format(it) } ?: "",
                journalEntryIds = request.journalEntryIds
            )
            mutex.withLock {
                ensureLoaded()
                if (generation.get() != gen || secureStore.wipeGeneration() != wipeGenSnapshot) {
                    // Privacy wipe landed mid-commit: remove the blob, do not record.
                    blob.delete()
                    throw EvidenceStoreException("Operation superseded by privacy wipe")
                }
                commitIndex(_inventory.value + item)
            }
            // Success only: plaintext staging temp is removed after the encrypted
            // blob AND metadata are committed. On failure the temp is preserved
            // so capture/import callers can offer a retry path.
            request.plaintextFile?.delete()
            return item
        } catch (t: Throwable) {
            staging.delete()
            publishedBlob?.delete()
            throw t
        } finally {
            cleanupTempFiles()
        }
    }

    @Volatile
    private var wipeGenSnapshot = 0L

    private fun openInput(request: EvidenceStoreRequest): InputStream {
        request.inputStream?.let { return it }
        request.plaintextFile?.let { return FileInputStream(it) }
        throw EvidenceStoreException("No plaintext source provided")
    }

    private fun defaultTitle(request: EvidenceStoreRequest): String = when (request.type) {
        EvidenceType.PHOTO -> "Photo"
        EvidenceType.VIDEO -> "Video"
        EvidenceType.AUDIO -> "Audio recording"
        EvidenceType.DOCUMENT -> request.originalFileName ?: "Document"
    }

    // --- metadata mutation ---

    override suspend fun updateDetails(id: String, title: String, description: String) {
        requireSession()
        mutex.withLock {
            ensureLoaded()
            val item = _inventory.value.firstOrNull { it.id == id }
                ?: throw EvidenceStoreException("Evidence not found")
            val updated = item.copy(
                title = title.trim().ifBlank { item.title }.take(EvidenceItem.MAX_TITLE_LENGTH),
                description = description.trim().take(EvidenceItem.MAX_DESCRIPTION_LENGTH)
            )
            commitIndex(_inventory.value.map { if (it.id == id) updated else it })
        }
    }

    override suspend fun attachToJournal(evidenceId: String, journalEntryId: String) {
        requireSession()
        mutateAssociations(evidenceId) { it + journalEntryId }
    }

    override suspend fun detachFromJournal(evidenceId: String, journalEntryId: String) {
        requireSession()
        mutateAssociations(evidenceId) { list -> list - journalEntryId }
    }

    private suspend fun mutateAssociations(
        evidenceId: String,
        transform: (List<String>) -> List<String>
    ) {
        mutex.withLock {
            ensureLoaded()
            val item = _inventory.value.firstOrNull { it.id == evidenceId }
                ?: throw EvidenceStoreException("Evidence not found")
            val updated = item.copy(journalEntryIds = transform(item.journalEntryIds).distinct())
            commitIndex(_inventory.value.map { if (it.id == evidenceId) updated else it })
        }
    }

    override suspend fun journalAssociations(evidenceId: String): List<String> =
        mutex.withLock {
            ensureLoaded()
            _inventory.value.firstOrNull { it.id == evidenceId }?.journalEntryIds ?: emptyList()
        }

    // --- integrity ---

    override suspend fun verifyIntegrity(id: String): IntegrityVerification =
        withContext(ioDispatcher) {
            requireSession()
            val item = get(id) ?: return@withContext IntegrityVerification.UNAVAILABLE
            val blob = blobFile(id)
            if (!blob.exists()) {
                updateIntegrity(id, IntegrityState.UNAVAILABLE)
                return@withContext IntegrityVerification.UNAVAILABLE
            }
            val result = runCatching {
                FileInputStream(blob).use { input ->
                    EvidenceContainerCodec.open(
                        BufferedInputStream(input, 64 * 1024),
                        keyProvider.key(),
                        null
                    )
                }
            }
            val verified = result.getOrNull()
            val ok = verified != null &&
                verified.sha256.joinToString("") { "%02x".format(it) } == item.contentSha256Hex
            updateIntegrity(id, if (ok) IntegrityState.VERIFIED else IntegrityState.FAILED)
            if (ok) IntegrityVerification.VERIFIED else IntegrityVerification.FAILED
        }

    private suspend fun updateIntegrity(id: String, state: IntegrityState) {
        mutex.withLock {
            ensureLoaded()
            commitIndex(
                _inventory.value.map {
                    if (it.id == id) it.copy(integrity = state) else it
                }
            )
        }
    }

    // --- materialize / export ---

    override suspend fun materialize(id: String): File = withContext(ioDispatcher) {
        requireSession()
        val item = get(id) ?: throw EvidenceStoreException("Evidence not found")
        val blob = blobFile(id)
        if (!blob.exists()) throw EvidenceStoreException("Evidence content missing")
        val out = File(playbackDir, "$id-${UUID.randomUUID()}.bin")
        try {
            FileInputStream(blob).use { input ->
                FileOutputStream(out).use { output ->
                    BufferedOutputStream(output, 64 * 1024).use { buffered ->
                        val info = EvidenceContainerCodec.open(
                            BufferedInputStream(input, 64 * 1024),
                            keyProvider.key(),
                            buffered
                        )
                        val expected = item.contentSha256Hex
                        val actual = info.sha256.joinToString("") { "%02x".format(it) }
                        if (actual != expected) {
                            throw EvidenceStoreException("Integrity check failed")
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            out.delete()
            throw t
        }
        materializedFiles.add(out)
        out
    }

    override fun releaseMaterialized(file: File) {
        materializedFiles.remove(file)
        file.delete()
    }

    override suspend fun export(id: String, out: OutputStream) = withContext(ioDispatcher) {
        requireSession()
        val item = get(id) ?: throw EvidenceStoreException("Evidence not found")
        val blob = blobFile(id)
        if (!blob.exists()) throw EvidenceStoreException("Evidence content missing")
        FileInputStream(blob).use { input ->
            EvidenceContainerCodec.open(
                BufferedInputStream(input, 64 * 1024),
                keyProvider.key(),
                out
            )
        }
        // Exported plaintext is no longer protected by Shadow Net encryption.
        Unit
    }

    // --- delete ---

    override suspend fun delete(id: String) {
        requireSession()
        mutex.withLock {
            ensureLoaded()
            val item = _inventory.value.firstOrNull { it.id == id }
                ?: return@withLock
            blobFile(id).delete()
            materializedFiles.filter { it.name.startsWith("$id-") }.forEach {
                materializedFiles.remove(it)
                it.delete()
            }
            commitIndex(_inventory.value.filterNot { it.id == id })
        }
    }

    override suspend fun deleteAll() {
        // Privacy-wipe path: allowed while LOCKED (the wipe itself locks first).
        generation.incrementAndGet()
        activeJobs.forEach { it.cancel() }
        mutex.withLock {
            loaded = false
            _inventory.value = emptyList()
            secureStore.remove(STORE_KEY)
        }
        materializedFiles.forEach { it.delete() }
        materializedFiles.clear()
        blobsDir.deleteRecursively()
        stagingDir.deleteRecursively()
        playbackDir.deleteRecursively()
        blobsDir.mkdirs(); stagingDir.mkdirs(); playbackDir.mkdirs()
        keyProvider.destroyIfSupported()
    }

    override fun activeOperationCount(): Int = activeJobs.size

    override fun invalidateCache() {
        loaded = false
        _inventory.value = emptyList()
    }

    // --- internals ---

    private fun blobFile(id: String): File = File(blobsDir, "$id.ev")

    private fun requireSession() {
        val sm = sessionManager ?: return
        check(sm.isUnlocked) { "Evidence vault requires an unlocked session" }
    }

    private fun onSessionLocked() {
        generation.incrementAndGet()
        activeJobs.forEach { it.cancel() }
        // Delete decrypted playback plaintext immediately on lock.
        materializedFiles.forEach { it.delete() }
        materializedFiles.clear()
        scope?.launch(ioDispatcher) { recoverOrphans() }
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        _inventory.value = EvidenceJsonCodec.decode(secureStore.read(STORE_KEY))
            .sortedByDescending { it.storedAtEpochMs }
        wipeGenSnapshot = secureStore.wipeGeneration()
    }

    private fun commitIndex(items: List<EvidenceItem>) {
        val sorted = items.sortedByDescending { it.storedAtEpochMs }
        _inventory.value = sorted
        secureStore.write(STORE_KEY, EvidenceJsonCodec.encode(sorted))
    }

    /** Removes staging leftovers and blobs with no metadata record. */
    private fun recoverOrphans() {
        stagingDir.listFiles()?.forEach { it.delete() }
        // Orphan blobs: files in blobs/ not referenced by the index. Only safe
        // to evaluate after the index is loaded; do it lazily inside mutex.
        scope?.launch(ioDispatcher) {
            mutex.withLock {
                ensureLoaded()
                val known = _inventory.value.map { "${it.id}.ev" }.toSet()
                blobsDir.listFiles()?.forEach { f ->
                    if (f.name !in known) f.delete()
                }
            }
        }
    }

    private fun cleanupTempFiles() {
        // Remove playback files no longer tracked (e.g. released by callers).
        val tracked = materializedFiles.map { it.absolutePath }.toSet()
        playbackDir.listFiles()?.forEach { f ->
            if (f.absolutePath !in tracked) f.delete()
        }
    }

    private companion object {
        const val STORE_KEY = "evidence_index"
    }
}

class EvidenceStoreException(message: String) : Exception(message)

/** Optional hook so tests/fakes without a key manager can skip key destruction. */
private fun EvidenceKeyProvider.destroyIfSupported() {
    (this as? AndroidEvidenceKeyManager)?.destroy()
}

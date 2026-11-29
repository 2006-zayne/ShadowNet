package com.shadownet.calculator.feature.journal.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [IncidentJournalRepository] backed by the shared [SecureStore].
 *
 * The whole entry list is serialized as a JSON array and stored under the single
 * key [STORE_KEY] (`incident_journal`). [SecureStore] seals values with AES-256-GCM
 * under a Keystore-wrapped data key, so journal text is never persisted in plaintext.
 *
 * Concurrency: every read-modify-write runs inside [mutex], so concurrent mutations
 * are serialized and `observeEntries` always reflects committed state.
 *
 * Stale-write protection: [deleteAll] records the wall-clock time of the wipe in
 * [lastWipeEpochMs]. Any [upsert] whose `updatedAtEpochMs` predates that marker is
 * rejected, so an in-flight save that started before a privacy wipe cannot recreate
 * deleted entries afterwards.
 *
 * Fail-closed: a decrypt/parse failure is treated as an empty journal, never as
 * plaintext fallback.
 */
class SecureStoreIncidentJournalRepository(
    private val store: SecureStore
) : IncidentJournalRepository {

    private val mutex = Mutex()

    private val _entries = MutableStateFlow<List<IncidentEntry>>(emptyList())
    private var loaded = false

    /** Wall-clock ms of the most recent [deleteAll]; guards against stale upserts. */
    @Volatile
    private var lastWipeEpochMs = 0L

    override fun observeEntries(): Flow<List<IncidentEntry>> = flow {
        mutex.withLock { ensureLoaded() }
        emitAll(_entries)
    }

    override suspend fun get(id: String): IncidentEntry? = mutex.withLock {
        ensureLoaded()
        _entries.value.firstOrNull { it.id == id }
    }

    override suspend fun upsert(entry: IncidentEntry) {
        // Snapshot the wipe generation: a privacy wipe landing mid-save must not
        // let this write recreate deleted entries (complements the timestamp
        // guard below, which covers same-process ordering only).
        val generation = store.wipeGeneration()
        mutex.withLock {
            ensureLoaded()
            if (store.wipeGeneration() != generation) return@withLock
            if (entry.updatedAtEpochMs < lastWipeEpochMs) {
                // Stale write from before a privacy wipe; drop it rather than
                // recreating deleted private data.
                return@withLock
            }
            val now = System.currentTimeMillis()
            val normalized = if (entry.id.isBlank()) {
                entry.copy(
                    id = java.util.UUID.randomUUID().toString(),
                    title = entry.title.trim(),
                    notes = entry.notes.trim(),
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            } else {
                val existing = _entries.value.firstOrNull { it.id == entry.id }
                entry.copy(
                    title = entry.title.trim(),
                    notes = entry.notes.trim(),
                    createdAtEpochMs = existing?.createdAtEpochMs ?: entry.createdAtEpochMs,
                    updatedAtEpochMs = now
                )
            }
            val updated = _entries.value
                .filterNot { it.id == normalized.id } + normalized
            commit(updated)
        }
    }

    override suspend fun delete(id: String) = mutex.withLock {
        ensureLoaded()
        commit(_entries.value.filterNot { it.id == id })
    }

    override suspend fun deleteAll() = mutex.withLock {
        ensureLoaded()
        lastWipeEpochMs = System.currentTimeMillis()
        _entries.value = emptyList()
        store.remove(STORE_KEY)
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        _entries.value = JournalJsonCodec.decode(store.read(STORE_KEY))
            .sortedByDescending { it.occurredAtEpochMs }
    }

    private fun commit(entries: List<IncidentEntry>) {
        val sorted = entries.sortedByDescending { it.occurredAtEpochMs }
        _entries.value = sorted
        store.write(STORE_KEY, JournalJsonCodec.encode(sorted))
    }

    private companion object {
        const val STORE_KEY = "incident_journal"
    }
}

/** Minimal JSON codec for journal persistence. JVM-test safe (no org.json). */
internal object JournalJsonCodec {

    fun encode(entries: List<IncidentEntry>): String {
        val sb = StringBuilder("[")
        entries.forEachIndexed { i, e ->
            if (i > 0) sb.append(',')
            sb.append('{')
            field(sb, "id", e.id).append(',')
            field(sb, "title", e.title).append(',')
            field(sb, "notes", e.notes).append(',')
            numField(sb, "occurredAtEpochMs", e.occurredAtEpochMs).append(',')
            numField(sb, "createdAtEpochMs", e.createdAtEpochMs).append(',')
            numField(sb, "updatedAtEpochMs", e.updatedAtEpochMs)
            sb.append('}')
        }
        return sb.append(']').toString()
    }

    fun decode(json: String?): List<IncidentEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            Parser(json).parseEntries()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun field(sb: StringBuilder, name: String, value: String): StringBuilder =
        sb.append('"').append(name).append("\":\"").append(escape(value)).append('"')

    private fun numField(sb: StringBuilder, name: String, value: Long): StringBuilder =
        sb.append('"').append(name).append("\":").append(value)

    private fun escape(s: String): String = buildString(s.length) {
        for (c in s) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseEntries(): List<IncidentEntry> {
            skipWs()
            expect('[')
            val out = mutableListOf<IncidentEntry>()
            skipWs()
            if (peek() == ']') { pos++; return out }
            while (true) {
                out.add(parseEntry())
                skipWs()
                when (val c = next()) {
                    ',' -> continue
                    ']' -> return out
                    else -> throw IllegalArgumentException("Unexpected '$c'")
                }
            }
        }

        private fun parseEntry(): IncidentEntry {
            expect('{')
            var id = ""
            var title = ""
            var notes = ""
            var occurred = 0L
            var created = 0L
            var updated = 0L
            skipWs()
            if (peek() != '}') {
                while (true) {
                    val key = parseString()
                    skipWs(); expect(':'); skipWs()
                    when (key) {
                        "id" -> id = parseString()
                        "title" -> title = parseString()
                        "notes" -> notes = parseString()
                        "occurredAtEpochMs" -> occurred = parseLong()
                        "createdAtEpochMs" -> created = parseLong()
                        "updatedAtEpochMs" -> updated = parseLong()
                        else -> skipValue()
                    }
                    skipWs()
                    when (val c = next()) {
                        ',' -> { skipWs(); continue }
                        '}' -> break
                        else -> throw IllegalArgumentException("Unexpected '$c'")
                    }
                }
            } else pos++
            return IncidentEntry(
                id = id,
                title = title,
                notes = notes,
                occurredAtEpochMs = occurred,
                createdAtEpochMs = created,
                updatedAtEpochMs = updated
            )
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                val c = next()
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> sb.append(parseEscape())
                    else -> sb.append(c)
                }
            }
        }

        private fun parseEscape(): Char {
            return when (val e = next()) {
                '"' -> '"'; '\\' -> '\\'; '/' -> '/'; 'b' -> '\b'
                'f' -> ''; 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'
                'u' -> {
                    var v = 0
                    repeat(4) { v = v * 16 + hex(next()) }
                    v.toChar()
                }
                else -> throw IllegalArgumentException("Bad escape \\$e")
            }
        }

        private fun hex(c: Char): Int = when (c) {
            in '0'..'9' -> c - '0'
            in 'a'..'f' -> c - 'a' + 10
            in 'A'..'F' -> c - 'A' + 10
            else -> throw IllegalArgumentException("Bad hex $c")
        }

        private fun parseLong(): Long {
            skipWs()
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            return src.substring(start, pos).toLong()
        }

        private fun skipValue() {
            skipWs()
            when (peek()) {
                '"' -> { parseString() }
                '{' -> { pos++; skipWs(); if (peek() == '}') { pos++; return }
                    while (true) { skipWs(); parseString(); skipWs(); expect(':'); skipValue(); skipWs()
                        when (next()) { ',' -> continue; '}' -> return; else -> throw IllegalArgumentException() } } }
                '[' -> { pos++; skipWs(); if (peek() == ']') { pos++; return }
                    while (true) { skipValue(); skipWs()
                        when (next()) { ',' -> continue; ']' -> return; else -> throw IllegalArgumentException() } } }
                else -> { while (pos < src.length && src[pos] !in ",}] \t\n\r") pos++ }
            }
        }

        private fun skipWs() { while (pos < src.length && src[pos] in " \t\n\r") pos++ }
        private fun peek(): Char = if (pos < src.length) src[pos] else throw IllegalArgumentException("EOF")
        private fun next(): Char = if (pos < src.length) src[pos++] else throw IllegalArgumentException("EOF")
        private fun expect(c: Char) { if (next() != c) throw IllegalArgumentException("Expected $c") }
    }
}

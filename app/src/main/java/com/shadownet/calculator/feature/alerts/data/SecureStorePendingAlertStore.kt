package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Atomic state-transition extension used by the alert workflow to prevent
 * cancellation/retry/completion races. Not part of the frozen
 * [PendingAlertStore] contract; implemented by [SecureStorePendingAlertStore].
 */
internal interface AtomicAlertStore : PendingAlertStore {
    /**
     * Atomically moves the record to [next] only if its current state is in
     * [expectedStates]. Returns true when the transition was applied.
     */
    suspend fun transitionState(
        alertId: String,
        expectedStates: Set<AlertState>,
        next: AlertState,
        lastError: String? = null
    ): Boolean
}

/**
 * [PendingAlertStore] backed by the shared encrypted [SecureStore].
 *
 * Storage contract:
 * - Single key `alert_records` holds a JSON array of alert records.
 * - Values are sealed by [SecureStore]; nothing here writes plaintext.
 * - Corrupt or undecryptable payloads fail closed (empty list).
 * - Records found in PREPARING or SENDING state at load time are reconciled to
 *   FAILED with an "interrupted" error: they can only exist if the process died
 *   mid-dispatch, and an interrupted simulation must never be reported as
 *   delivered. QUEUED records are left queued — they resume only through the
 *   explicit retry/foreground action in the workflow, never automatically.
 * - Mutations are serialized through a [Mutex]; read-modify-write happens
 *   inside it so concurrent writers cannot lose records.
 *
 * Constructor (integration contract):
 * `SecureStorePendingAlertStore(secureStore: SecureStore)`.
 */
class SecureStorePendingAlertStore(
    private val secureStore: SecureStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PendingAlertStore, AtomicAlertStore {

    private val mutex = Mutex()
    private val _records = MutableStateFlow<List<AlertRecord>>(emptyList())

    @Volatile
    private var loaded = false

    override fun observeRecords(): Flow<List<AlertRecord>> = flow {
        ensureLoaded()
        emitAll(_records)
    }

    override suspend fun save(record: AlertRecord) {
        val generation = secureStore.wipeGeneration()
        mutex.withLock {
            ensureLoadedLocked()
            if (secureStore.wipeGeneration() != generation) return@withLock
            val updated = (_records.value.filterNot { it.alertId == record.alertId } + record)
                .sortedBy { it.createdAtEpochMs }
            persist(updated)
            _records.value = updated
        }
    }

    override suspend fun updateState(
        alertId: String,
        state: AlertState,
        lastError: String?
    ) {
        val generation = secureStore.wipeGeneration()
        mutex.withLock {
            ensureLoadedLocked()
            if (secureStore.wipeGeneration() != generation) return@withLock
            val index = _records.value.indexOfFirst { it.alertId == alertId }
            if (index < 0) return@withLock
            applyTransitionLocked(index, state, lastError)
        }
    }

    override suspend fun transitionState(
        alertId: String,
        expectedStates: Set<AlertState>,
        next: AlertState,
        lastError: String?
    ): Boolean {
        val generation = secureStore.wipeGeneration()
        return mutex.withLock {
            ensureLoadedLocked()
            if (secureStore.wipeGeneration() != generation) return@withLock false
            val index = _records.value.indexOfFirst { it.alertId == alertId }
            if (index < 0) return@withLock false
            val current = _records.value[index]
            if (current.state !in expectedStates) return@withLock false
            applyTransitionLocked(index, next, lastError)
            true
        }
    }

    override suspend fun pendingRecords(): List<AlertRecord> {
        ensureLoaded()
        return _records.value.filter {
            it.state == AlertState.QUEUED || it.state == AlertState.SENDING
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            withContext(ioDispatcher) { secureStore.remove(STORE_KEY) }
            _records.value = emptyList()
            loaded = true
        }
    }

    /**
     * Drops the in-memory snapshot so the next read re-loads (and re-reconciles)
     * from the store. Required after an external wipe such as privacy
     * "delete all private data". See INTEGRATION_HANDOFF.md.
     */
    suspend fun invalidate() {
        mutex.withLock {
            loaded = false
            _records.value = emptyList()
        }
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            loadLocked()
        }
    }

    /** Caller must hold [mutex]. */
    private suspend fun ensureLoadedLocked() {
        if (!loaded) loadLocked()
    }

    /** Caller must hold [mutex]. */
    private suspend fun loadLocked() {
        val raw = try {
            withContext(ioDispatcher) { secureStore.read(STORE_KEY) }
        } catch (_: Exception) {
            null
        }
        _records.value = decode(raw).map { record ->
            when (record.state) {
                AlertState.PREPARING, AlertState.SENDING -> record.copy(
                    state = AlertState.FAILED,
                    lastError = INTERRUPTED_ERROR,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                else -> record
            }
        }
        loaded = true
    }

    /** Caller must hold [mutex]. */
    private suspend fun applyTransitionLocked(
        index: Int,
        state: AlertState,
        lastError: String?
    ) {
        val current = _records.value[index]
        val updated = current.copy(
            state = state,
            lastError = lastError,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        val list = _records.value.toMutableList()
        list[index] = updated
        persist(list)
        _records.value = list
    }

    private suspend fun persist(records: List<AlertRecord>) {
        val payload = MiniJson.encode(records.map(::recordToJson))
        withContext(ioDispatcher) { secureStore.write(STORE_KEY, payload) }
    }

    private fun recordToJson(record: AlertRecord): Map<String, Any?> = linkedMapOf(
        "alertId" to record.alertId,
        "state" to record.state.name,
        "recipients" to record.recipients.map { recipient ->
            linkedMapOf(
                "contactId" to recipient.contactId,
                "name" to recipient.name,
                "phone" to recipient.phone
            )
        },
        "messagePreview" to record.messagePreview,
        "createdAtEpochMs" to record.createdAtEpochMs,
        "updatedAtEpochMs" to record.updatedAtEpochMs,
        "lastError" to record.lastError
    )

    private fun decode(raw: String?): List<AlertRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            MiniJson.parse(raw).asJsonList().mapNotNull { element ->
                try {
                    decodeRecord(element.asJsonMap())
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            // Fail closed: corrupt payload is treated as absent data.
            emptyList()
        }
    }

    private fun decodeRecord(map: Map<String, Any?>): AlertRecord? {
        val state = try {
            AlertState.valueOf(map.jsonStr("state"))
        } catch (_: Exception) {
            return null
        }
        return AlertRecord(
            alertId = map.jsonStr("alertId"),
            state = state,
            recipients = map["recipients"].asJsonList().map { r ->
                val rm = r.asJsonMap()
                AlertRecipient(
                    contactId = rm.jsonStr("contactId"),
                    name = rm.jsonStr("name"),
                    phone = rm.jsonStr("phone")
                )
            },
            messagePreview = map.jsonStrOrNull("messagePreview") ?: "",
            createdAtEpochMs = map.jsonLong("createdAtEpochMs"),
            updatedAtEpochMs = map.jsonLong("updatedAtEpochMs"),
            lastError = map.jsonStrOrNull("lastError")
        )
    }

    companion object {
        const val STORE_KEY = "alert_records"
        const val INTERRUPTED_ERROR =
            "Interrupted before completion — explicit retry required"
    }
}

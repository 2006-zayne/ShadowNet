package com.shadownet.calculator.feature.contacts.data

import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.feature.contacts.domain.ContactValidation
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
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
 * [TrustedContactRepository] backed by the shared encrypted [SecureStore].
 *
 * Storage contract:
 * - Single key `trusted_contacts` holds a JSON array of contact objects.
 * - Values are sealed by [SecureStore] (AES-256-GCM, Keystore-wrapped key);
 *   nothing here writes plaintext.
 * - Corrupt or undecryptable payloads fail closed: the repository reports an
 *   empty list and never falls back to plaintext. The corrupt entry is only
 *   overwritten by the next successful mutation.
 * - All mutations are serialized through a [Mutex] and perform
 *   read-modify-write inside it, so concurrent add/update/remove calls cannot
 *   lose updates.
 *
 * Constructor (integration contract — see agent04/INTEGRATION_HANDOFF.md):
 * `SecureStoreTrustedContactRepository(secureStore: SecureStore)`.
 */
class SecureStoreTrustedContactRepository(
    private val secureStore: SecureStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedContactRepository {

    private val mutex = Mutex()
    private val _contacts = MutableStateFlow<List<TrustedContact>>(emptyList())

    @Volatile
    private var loaded = false

    override fun observeContacts(): Flow<List<TrustedContact>> = flow {
        ensureLoaded()
        emitAll(_contacts)
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val raw = try {
                withContext(ioDispatcher) { secureStore.read(STORE_KEY) }
            } catch (_: Exception) {
                null
            }
            _contacts.value = decode(raw)
            loaded = true
        }
    }

    override suspend fun add(contact: TrustedContact) = mutate { current ->
        validateForStorage(contact)
        require(current.none { it.id == contact.id }) {
            "A contact with this id already exists"
        }
        current + contact
    }

    override suspend fun update(contact: TrustedContact) = mutate { current ->
        validateForStorage(contact)
        require(current.any { it.id == contact.id }) {
            "Cannot update a contact that does not exist"
        }
        current.map { if (it.id == contact.id) contact else it }
    }

    override suspend fun remove(contactId: String) = mutate { current ->
        current.filterNot { it.id == contactId }
    }

    override suspend fun get(contactId: String): TrustedContact? {
        ensureLoaded()
        return _contacts.value.firstOrNull { it.id == contactId }
    }

    /**
     * Drops the in-memory snapshot so the next [observeContacts] re-reads the
     * store. Required after an external wipe (e.g. privacy "delete all private
     * data") so stale contacts are not re-emitted or resurrected by a later
     * mutation. See INTEGRATION_HANDOFF.md.
     */
    suspend fun invalidate() {
        mutex.withLock {
            loaded = false
            _contacts.value = emptyList()
        }
    }

    private suspend fun mutate(transform: (List<TrustedContact>) -> List<TrustedContact>) {
        // Snapshot the wipe generation: a privacy wipe that lands while this
        // mutation is in flight must not let the write resurrect contacts.
        val generation = secureStore.wipeGeneration()
        mutex.withLock {
            if (!loaded) {
                val raw = try {
                    withContext(ioDispatcher) { secureStore.read(STORE_KEY) }
                } catch (_: Exception) {
                    null
                }
                _contacts.value = decode(raw)
                loaded = true
            }
            val updated = transform(_contacts.value)
            if (secureStore.wipeGeneration() != generation) return@withLock
            val payload = MiniJson.encode(updated.map(::contactToJson))
            withContext(ioDispatcher) { secureStore.write(STORE_KEY, payload) }
            _contacts.value = updated
        }
    }

    private fun contactToJson(contact: TrustedContact): Map<String, Any?> = linkedMapOf(
        "id" to contact.id,
        "name" to contact.name,
        "phone" to contact.phone,
        "relationshipNote" to contact.relationshipNote,
        "createdAtEpochMs" to contact.createdAtEpochMs
    )

    private fun decode(raw: String?): List<TrustedContact> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            MiniJson.parse(raw).asJsonList().map { element ->
                val map = element.asJsonMap()
                TrustedContact(
                    id = map.jsonStr("id"),
                    name = map.jsonStr("name"),
                    phone = map.jsonStr("phone"),
                    relationshipNote = map.jsonStrOrNull("relationshipNote") ?: "",
                    createdAtEpochMs = map.jsonLong("createdAtEpochMs")
                )
            }
        } catch (_: Exception) {
            // Fail closed: corrupt payload is treated as absent data.
            emptyList()
        }
    }

    private fun validateForStorage(contact: TrustedContact) {
        when (val result = TrustedContact.validate(contact.name, contact.phone)) {
            is ContactValidation.Valid -> Unit
            is ContactValidation.Invalid -> throw IllegalArgumentException(result.message)
        }
        require(contact.relationshipNote.length <= TrustedContact.MAX_NOTE_LENGTH) {
            "Relationship note is too long"
        }
        require(contact.id.isNotBlank()) { "Contact id must not be blank" }
    }

    companion object {
        const val STORE_KEY = "trusted_contacts"
    }
}

package com.shadownet.calculator.feature.privacy.data

import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.core.security.SessionState
import com.shadownet.calculator.core.security.PinVerifier
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import com.shadownet.calculator.feature.journal.data.SecureStoreIncidentJournalRepository
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

private class MemStore : SecureStore {
    val map = mutableMapOf<String, String>()
    var failClear = false
    override fun read(key: String) = map[key]
    override fun write(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { if (failClear) error("clear failed") else map.clear() }
}

private class FakePinStore : PinCredentialStore {
    var enrolled = true
    override val isEnrolled get() = enrolled
    override fun saveVerifier(verifier: PinVerifier) { enrolled = true }
    override fun loadVerifier(): PinVerifier? = null
    override fun clear() { enrolled = false }
}

private class FakeThrottle : AuthThrottleStore {
    override var consecutiveFailures = 4
    override var lockoutUntilElapsedMs = 999L
    override fun recordFailure(nowElapsedMs: Long) {}
    override fun recordSuccess() {}
    override fun isLockedOut(nowElapsedMs: Long) = false
}

private class FakeContacts(var items: List<TrustedContact> = emptyList()) : TrustedContactRepository {
    private val flow = MutableStateFlow(items)
    override fun observeContacts(): Flow<List<TrustedContact>> = flow
    override suspend fun add(contact: TrustedContact) { flow.value = flow.value + contact }
    override suspend fun update(contact: TrustedContact) {
        flow.value = flow.value.map { if (it.id == contact.id) contact else it }
    }
    override suspend fun remove(contactId: String) {
        flow.value = flow.value.filterNot { it.id == contactId }
    }
    override suspend fun get(contactId: String) = flow.value.firstOrNull { it.id == contactId }
}

private class FakeAlertStore(var items: List<AlertRecord> = emptyList()) : PendingAlertStore {
    private val flow = MutableStateFlow(items)
    override fun observeRecords(): Flow<List<AlertRecord>> = flow
    override suspend fun save(record: AlertRecord) { flow.value = flow.value + record }
    override suspend fun updateState(alertId: String, state: AlertState, lastError: String?) {
        flow.value = flow.value.map {
            if (it.alertId == alertId) it.copy(state = state, lastError = lastError) else it
        }
    }
    override suspend fun pendingRecords() = flow.value.filter {
        it.state == AlertState.QUEUED || it.state == AlertState.SENDING
    }
    override suspend fun clear() { flow.value = emptyList() }
}

class SecureStoreAppDataControllerTest {

    private lateinit var scope: CoroutineScope
    private lateinit var secureStore: MemStore
    private lateinit var sessionManager: SessionManager
    private lateinit var pinStore: FakePinStore
    private lateinit var throttle: FakeThrottle
    private lateinit var journal: IncidentJournalRepository
    private lateinit var contacts: FakeContacts
    private lateinit var alerts: FakeAlertStore
    private var cancellationCalled = false

    private fun controller(): SecureStoreAppDataController = SecureStoreAppDataController(
        secureStore = secureStore,
        sessionManager = sessionManager,
        pinCredentialStore = pinStore,
        authThrottleStore = throttle,
        journalRepository = journal,
        trustedContactRepository = contacts,
        pendingAlertStore = alerts,
        alertCancellation = { cancellationCalled = true }
    )

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        secureStore = MemStore()
        sessionManager = SessionManager(scope)
        pinStore = FakePinStore()
        throttle = FakeThrottle()
        journal = SecureStoreIncidentJournalRepository(secureStore)
        contacts = FakeContacts(
            listOf(
                TrustedContact(name = "A", phone = "123"),
                TrustedContact(name = "B", phone = "456")
            )
        )
        alerts = FakeAlertStore(
            listOf(
                AlertRecord(
                    alertId = "a1", state = AlertState.QUEUED,
                    recipients = emptyList(), messagePreview = "m",
                    createdAtEpochMs = 1, updatedAtEpochMs = 1
                )
            )
        )
        cancellationCalled = false
    }

    @After
    fun tearDown() { scope.cancel() }

    @Test
    fun deletionSummaryReportsRealCounts() = runBlocking {
        journal.upsert(IncidentEntry(title = "J", notes = "", occurredAtEpochMs = 1))
        val summary = controller().deletionSummary()
        assertEquals(2, summary.contactCount)
        assertEquals(1, summary.alertCount)
        assertEquals(1, summary.journalCount)
    }

    @Test
    fun deleteAllPrivateDataWipesEverythingAndLocks() = runBlocking {
        journal.upsert(IncidentEntry(title = "J", notes = "secret", occurredAtEpochMs = 1))
        sessionManager.unlock()
        assertEquals(SessionState.UNLOCKED, sessionManager.state.value)

        controller().deleteAllPrivateData()

        assertEquals(SessionState.LOCKED, sessionManager.state.value)
        assertTrue(cancellationCalled)
        assertTrue(journal.observeEntries().first().isEmpty())
        assertTrue(contacts.observeContacts().first().isEmpty())
        assertTrue(alerts.observeRecords().first().isEmpty())
        assertFalse(pinStore.isEnrolled)
        assertEquals(0, throttle.consecutiveFailures)
        assertEquals(0L, throttle.lockoutUntilElapsedMs)
        assertTrue(secureStore.map.isEmpty())
    }

    @Test
    fun journalOnlyDeletionLeavesOtherData() = runBlocking {
        journal.upsert(IncidentEntry(title = "J", notes = "", occurredAtEpochMs = 1))
        controller().deleteAllJournalEntries()

        assertTrue(journal.observeEntries().first().isEmpty())
        assertEquals(2, contacts.observeContacts().first().size)
        assertTrue(pinStore.isEnrolled)
        assertEquals(SessionState.LOCKED, sessionManager.state.value) // was never unlocked
    }

    @Test
    fun failedStepIsReportedNotHidden() = runBlocking {
        secureStore.failClear = true
        try {
            controller().deleteAllPrivateData()
            fail("expected PrivateDataDeletionException")
        } catch (e: PrivateDataDeletionException) {
            // honest failure
        }
        // Journal-level deletion still happened before the store failure.
        assertTrue(journal.observeEntries().first().isEmpty())
    }

    @Test
    fun staleJournalWriteAfterWipeIsRejected() = runBlocking {
        journal.upsert(IncidentEntry(title = "Old", notes = "", occurredAtEpochMs = 1))
        controller().deleteAllPrivateData()

        // In-flight save stamped before the wipe must not recreate data.
        journal.upsert(
            IncidentEntry(
                title = "Stale", notes = "", occurredAtEpochMs = 1,
                createdAtEpochMs = 1, updatedAtEpochMs = 1
            )
        )
        assertTrue(journal.observeEntries().first().isEmpty())
        assertTrue(secureStore.map.isEmpty())
    }

    @Test
    fun freshWritesWorkAfterCompletedWipe() = runBlocking {
        journal.upsert(IncidentEntry(title = "Old", notes = "", occurredAtEpochMs = 1))
        controller().deleteAllPrivateData()

        // Fresh enrollment-era writes must succeed against the wiped stores.
        journal.upsert(IncidentEntry(title = "New", notes = "fresh", occurredAtEpochMs = 2))
        val entries = journal.observeEntries().first()
        assertEquals(1, entries.size)
        assertEquals("New", entries.single().title)
    }

    @Test
    fun cacheInvalidationHookRunsAfterWipe() = runBlocking {
        var invalidated = false
        val controller = SecureStoreAppDataController(
            secureStore = secureStore,
            sessionManager = sessionManager,
            pinCredentialStore = pinStore,
            authThrottleStore = throttle,
            journalRepository = journal,
            trustedContactRepository = contacts,
            pendingAlertStore = alerts,
            cacheInvalidation = { invalidated = true }
        )
        controller.deleteAllPrivateData()
        assertTrue(invalidated)
    }
}

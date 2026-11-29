package com.shadownet.calculator.feature.privacy.presentation

import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.PinVerifier
import com.shadownet.calculator.feature.privacy.data.AppDataController
import com.shadownet.calculator.feature.privacy.data.ThemePreferenceGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeGateway(initial: ThemeMode = ThemeMode.SYSTEM) : ThemePreferenceGateway {
    var mode = initial
    override fun current() = mode
    override fun set(mode: ThemeMode) { this.mode = mode }
}

private class FakePinStore(val enrolled: Boolean = true) : PinCredentialStore {
    override val isEnrolled get() = enrolled
    override fun saveVerifier(verifier: PinVerifier) {}
    override fun loadVerifier(): PinVerifier? = null
    override fun clear() {}
}

private class FakeController(
    private val fail: Boolean = false
) : AppDataController {
    var journalDeleted = false
    var allDeleted = false

    override suspend fun deletionSummary() = AppDataController.DeletionSummary(1, 2, 3)

    override suspend fun deleteAllJournalEntries() {
        if (fail) error("boom")
        journalDeleted = true
    }

    override suspend fun deleteAllPrivateData() {
        if (fail) error("boom")
        allDeleted = true
    }
}

class PrivacyViewModelTest {

    private lateinit var scope: CoroutineScope
    private lateinit var gateway: FakeGateway
    private lateinit var controller: FakeController

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        gateway = FakeGateway()
        controller = FakeController()
    }

    @After
    fun tearDown() { scope.cancel() }

    private fun vm() = PrivacyViewModel(
        appDataController = controller,
        themeGateway = gateway,
        pinCredentialStore = FakePinStore(),
        workScope = scope
    )

    @Test
    fun themeSelectionPersistsThroughGateway() {
        val vm = vm()
        assertEquals(ThemeMode.SYSTEM, vm.uiState.value.themeMode)
        vm.onThemeModeSelected(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, vm.uiState.value.themeMode)
        assertEquals(ThemeMode.DARK, gateway.current())
    }

    @Test
    fun deletionSummaryDelegatesToController() = runBlocking {
        val summary = vm().deletionSummary()
        assertEquals(1, summary.contactCount)
        assertEquals(2, summary.alertCount)
        assertEquals(3, summary.journalCount)
    }

    @Test
    fun journalOnlyDeleteReportsSuccess() = runBlocking {
        var result: Boolean? = null
        vm().deleteJournalEntries { result = it }
        assertTrue(controller.journalDeleted)
        assertEquals(true, result)
        assertFalse(controller.allDeleted)
    }

    @Test
    fun fullDeleteSetsConfirmedFlag() = runBlocking {
        var completed = false
        val vm = vm()
        vm.deleteAllPrivateData { completed = true }
        assertTrue(controller.allDeleted)
        assertTrue(completed)
        assertTrue(vm.uiState.value.deletionConfirmed)
        assertEquals(null, vm.uiState.value.deleteError)
    }

    @Test
    fun failedDeleteReportsErrorAndNoFalseSuccess() = runBlocking {
        controller = FakeController(fail = true)
        val vm = vm()
        vm.deleteAllPrivateData()
        assertFalse(vm.uiState.value.deletionConfirmed)
        assertTrue(vm.uiState.value.deleteError != null)
    }
}

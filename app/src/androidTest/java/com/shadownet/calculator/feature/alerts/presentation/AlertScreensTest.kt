package com.shadownet.calculator.feature.alerts.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shadownet.calculator.feature.alerts.data.PendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertRecipient
import com.shadownet.calculator.feature.alerts.domain.AlertState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** In-memory PendingAlertStore for instrumentation semantics tests. */
private class FakeAlertStore : PendingAlertStore {
    private val state = MutableStateFlow<List<AlertRecord>>(emptyList())

    override fun observeRecords(): Flow<List<AlertRecord>> = state
    override suspend fun save(record: AlertRecord) {
        state.update { list -> list.filterNot { it.alertId == record.alertId } + record }
    }
    override suspend fun updateState(alertId: String, state: AlertState, lastError: String?) {
        this.state.update { list ->
            list.map {
                if (it.alertId == alertId) {
                    it.copy(state = state, lastError = lastError)
                } else it
            }
        }
    }
    override suspend fun pendingRecords(): List<AlertRecord> =
        state.value.filter { it.state == AlertState.QUEUED || it.state == AlertState.SENDING }
    override suspend fun clear() { state.value = emptyList() }
}

@RunWith(AndroidJUnit4::class)
class AlertScreensTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun draft(alertId: String = "a1") = AlertRecord(
        alertId = alertId,
        state = AlertState.DRAFT,
        recipients = listOf(AlertRecipient("c1", "Amina", "+255 700 000 001")),
        messagePreview = "Demo alert body",
        createdAtEpochMs = 1_000L,
        updatedAtEpochMs = 1_000L
    )

    @Test
    fun confirmScreenShowsSimulationNoticeAndRecipients() {
        val store = FakeAlertStore()
        kotlinx.coroutines.runBlocking { store.save(draft()) }
        composeRule.setContent {
            AlertConfirmScreen(
                viewModel = AlertConfirmViewModel(
                    alertId = "a1",
                    alertStore = store,
                    transport = SimulatedAlertTransport(0)
                ),
                onBack = {},
                onDispatched = {},
                onCancelled = {}
            )
        }
        // The required honest disclosure must be visible as plain text.
        composeRule.onNodeWithText(
            "Simulation notice — this is a demonstration. " +
                "No real message will be sent, and no emergency service " +
                "or responder will be contacted.",
            substring = true
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Amina").assertIsDisplayed()
        composeRule.onNodeWithText("Demo alert body").assertIsDisplayed()
        composeRule.onNodeWithText("Send (simulated)").assertIsDisplayed()
    }

    @Test
    fun statusScreenShowsHonestSimulatedLabel() {
        val store = FakeAlertStore()
        kotlinx.coroutines.runBlocking {
            store.save(draft().copy(state = AlertState.SIMULATED_DELIVERED))
        }
        composeRule.setContent {
            AlertStatusScreen(
                viewModel = AlertStatusViewModel("a1", store),
                onBack = {}
            )
        }
        composeRule.onNodeWithText(
            "Simulated delivery completed — no real alert was sent",
            substring = true
        ).assertIsDisplayed()
    }

    @Test
    fun statusScreenCancelRequiresConfirmation() {
        val store = FakeAlertStore()
        kotlinx.coroutines.runBlocking {
            store.save(draft().copy(state = AlertState.QUEUED))
        }
        composeRule.setContent {
            AlertStatusScreen(
                viewModel = AlertStatusViewModel("a1", store),
                onBack = {}
            )
        }
        composeRule.onNodeWithText("Cancel", substring = true).performClick()
        composeRule.onNodeWithText("Cancel alert?").assertIsDisplayed()
    }
}

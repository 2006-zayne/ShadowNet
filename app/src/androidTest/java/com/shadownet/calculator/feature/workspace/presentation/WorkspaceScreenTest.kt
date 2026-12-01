package com.shadownet.calculator.feature.workspace.presentation

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Semantics-level tests for the workspace dashboard. These assert structure,
 * labels and callback wiring only — they do not prove TalkBack behavior.
 */
class WorkspaceScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun state() = WorkspaceUiState(
        isLoading = false,
        trustedContactCount = 2,
        journalEntryCount = 3,
        pendingAlertCount = 1,
        lastAlertStateLabel = "Simulated alert delivery — no real alert was sent",
        errorMessage = null
    )

    private fun showDashboard(
        uiState: WorkspaceUiState = state(),
        onLock: () -> Unit = {},
        onNavigateToContacts: () -> Unit = {},
        onNavigateToAlertSetup: () -> Unit = {},
        onNavigateToAlertStatus: () -> Unit = {},
        onNavigateToJournal: () -> Unit = {},
        onNavigateToResources: () -> Unit = {},
        onNavigateToPrivacy: () -> Unit = {}
    ) {
        composeRule.setContent {
            ShadowNetTheme {
                WorkspaceDashboard(
                    uiState = uiState,
                    onRetry = {},
                    onLock = onLock,
                    onNavigateToContacts = onNavigateToContacts,
                    onNavigateToAlertSetup = onNavigateToAlertSetup,
                    onNavigateToAlertStatus = onNavigateToAlertStatus,
                    onNavigateToJournal = onNavigateToJournal,
                    onNavigateToResources = onNavigateToResources,
                    onNavigateToPrivacy = onNavigateToPrivacy
                )
            }
        }
    }

    @Test
    fun dashboardShowsHeaderSummaryAndNavigation() {
        showDashboard()

        composeRule.onNodeWithText("Private space").assertIsDisplayed()
        // "Trusted contacts" appears in both the summary stat and the nav row.
        assertEquals(
            2,
            composeRule.onAllNodesWithText("Trusted contacts")
                .fetchSemanticsNodes().size
        )
        composeRule.onNodeWithText("Incident journal entries").assertIsDisplayed()
        composeRule.onNodeWithText("Pending alerts").assertIsDisplayed()
        composeRule.onNodeWithText("Incident journal").assertIsDisplayed()
        composeRule.onNodeWithText("Evidence vault").assertIsDisplayed()
        composeRule.onNodeWithText("Support resources").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy settings").assertIsDisplayed()
        // Demonstration labeling is present and honest.
        composeRule.onNodeWithText("Demonstration alert").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Start demonstration alert", substring = true
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Simulated alert delivery — no real alert was sent", substring = true
        ).assertIsDisplayed()
    }

    @Test
    fun lockActionAndNavigationCallbacksFire() {
        var locks = 0
        var contacts = 0
        var alerts = 0
        var journal = 0
        var resources = 0
        var privacy = 0
        showDashboard(
            onLock = { locks++ },
            onNavigateToContacts = { contacts++ },
            onNavigateToAlertSetup = { alerts++ },
            onNavigateToJournal = { journal++ },
            onNavigateToResources = { resources++ },
            onNavigateToPrivacy = { privacy++ }
        )

        composeRule.onNodeWithContentDescription("Lock private space")
            .assertHasClickAction()
            .performClick()
        assertEquals(1, locks)

        // The clickable nav row (not the summary stat) must receive the tap.
        composeRule.onNode(hasText("Trusted contacts") and hasClickAction())
            .performClick()
        assertEquals(1, contacts)

        composeRule.onNodeWithText("Start demonstration alert", substring = true)
            .performClick()
        assertEquals(1, alerts)

        composeRule.onNodeWithText("Incident journal").performClick()
        assertEquals(1, journal)

        composeRule.onNodeWithText("Support resources").performClick()
        assertEquals(1, resources)

        composeRule.onNodeWithText("Privacy settings").performClick()
        assertEquals(1, privacy)
    }

    @Test
    fun pendingAlertsShowTextAndChipNotColorOnly() {
        showDashboard()
        // "1 pending" chip text and "1 waiting" supporting text both exist.
        composeRule.onNodeWithText("1 pending").assertIsDisplayed()
        composeRule.onNodeWithText("1 waiting").assertIsDisplayed()
    }

    @Test
    fun loadingStateIsAnnounced() {
        showDashboard(uiState = WorkspaceUiState(isLoading = true))
        composeRule.onNodeWithText("Loading your private space").assertIsDisplayed()
    }

    @Test
    fun errorStateOffersRetry() {
        var retries = 0
        composeRule.setContent {
            ShadowNetTheme {
                WorkspaceDashboard(
                    uiState = WorkspaceUiState(
                        isLoading = false,
                        errorMessage = "Some workspace information could not be loaded. Try again.",
                        trustedContactCount = 0,
                        journalEntryCount = 0,
                        pendingAlertCount = 0
                    ),
                    onRetry = { retries++ },
                    onLock = {},
                    onNavigateToContacts = {},
                    onNavigateToAlertSetup = {},
                    onNavigateToAlertStatus = {},
                    onNavigateToJournal = {},
                    onNavigateToResources = {},
                    onNavigateToPrivacy = {}
                )
            }
        }
        composeRule.onNodeWithText("Try again").assertHasClickAction().performClick()
        assertEquals(1, retries)
    }
}

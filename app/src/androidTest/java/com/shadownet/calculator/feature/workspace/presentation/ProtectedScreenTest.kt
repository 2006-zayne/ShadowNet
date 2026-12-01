package com.shadownet.calculator.feature.workspace.presentation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SNET-07.1 regression tests for the shared protected-screen scaffold and
 * workspace root back behavior. Semantics/layout assertions only — these do
 * not prove TalkBack or Switch Access behavior on device.
 */
@RunWith(AndroidJUnit4::class)
class ProtectedScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun protectedScreenShowsTitleBackAndLock() {
        var backs = 0
        var locks = 0
        composeRule.setContent {
            ShadowNetTheme {
                ProtectedScreen(
                    title = "Test screen",
                    onBack = { backs++ },
                    onLock = { locks++ }
                ) { _ ->
                    Box(Modifier.fillMaxSize()) {
                        Text("Body content")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Test screen").assertIsDisplayed()
        composeRule.onNodeWithText("Body content").assertIsDisplayed()

        // Accessible back and lock controls with >=48dp targets.
        composeRule.onNodeWithContentDescription("Back")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, backs)

        composeRule.onNodeWithContentDescription("Lock private space")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, locks)
    }

    @Test
    fun protectedScreenSetsPaneTitleForScreenReaders() {
        composeRule.setContent {
            ShadowNetTheme {
                ProtectedScreen(title = "Pane check") { _ ->
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        // The scaffold and the top-bar title both carry the pane title;
        // at least one must be present for screen readers.
        val matcher = SemanticsMatcher.expectValue(
            SemanticsProperties.PaneTitle, "Pane check"
        )
        assertTrue(
            composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun workspaceRootBackPressLocksSession() {
        var locks = 0
        composeRule.setContent {
            ShadowNetTheme {
                WorkspaceDashboard(
                    uiState = WorkspaceUiState(isLoading = false),
                    onRetry = {},
                    onLock = { locks++ },
                    onNavigateToContacts = {},
                    onNavigateToAlertSetup = {},
                    onNavigateToAlertStatus = {},
                    onNavigateToJournal = {},
                    onNavigateToResources = {},
                    onNavigateToPrivacy = {}
                )
            }
        }

        composeRule.onNodeWithText("Private space").assertIsDisplayed()

        // System back at the workspace root must exit through the lock path.
        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertEquals(1, locks)
    }
}

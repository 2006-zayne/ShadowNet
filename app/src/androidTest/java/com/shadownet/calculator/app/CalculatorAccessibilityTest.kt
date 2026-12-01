package com.shadownet.calculator.app

import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * WP2 accessibility regression tests. These assert native semantics, announcements, focus order and
 * screen-reader-facing behavior. They do not prove TalkBack/Switch Access certification.
 */
@OptIn(ExperimentalTestApi::class)
class CalculatorAccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun assertStateDescription(expected: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)

    private fun assertLiveRegion(expected: LiveRegionMode) =
        SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, expected)

    /**
     * SNET-07.2: Compose gates programmatic focus requests while the window is
     * in touch mode — the same gate real keyboard and Switch Access users pass
     * automatically because their key/dpad events flip the input mode. Inject a
     * key event first so these tests exercise the keyboard/a11y focus path they
     * describe instead of the touch-mode artifact (framework issue 387576999).
     */
    private fun enterKeyboardInputMode() {
        InstrumentationRegistry.getInstrumentation()
            .sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        composeRule.waitForIdle()
    }

    @Test
    fun equalsKeyExposesNativeClickActionAndAccessibleName() {
        composeRule.onNodeWithTag("calculator_key_equals")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHasClickAction()
            .assertContentDescriptionEquals("Equals")
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun representativeKeysHaveAccessibleNamesAndTouchTargets() {
        listOf(
            "calculator_key_7" to "7",
            "calculator_key_+" to "Plus",
            "calculator_key_AC" to "All clear",
            "calculator_key_DEL" to "Delete"
        ).forEach { (tag, name) ->
            composeRule.onNodeWithTag(tag)
                .assertHasClickAction()
                .assertIsEnabled()
                .assertContentDescriptionEquals(name)
                .assertHeightIsAtLeast(48.dp)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        }
    }

    @Test
    fun shiftExposesStateToAccessibilityServicesAndAlphaIsGone() {
        composeRule.onNodeWithTag("calculator_key_SHIFT")
            .assertContentDescriptionEquals("Shift")
            .assert(assertStateDescription("Off"))
            .requestFocus()
            .performClick()
            .assert(assertStateDescription("On"))

        // CALC-03: dead ALPHA control removed; it must not exist in the tree.
        composeRule.onNodeWithTag("calculator_key_ALPHA").assertDoesNotExist()
    }

    @Test
    fun keyboardActivationOperatesCalculatorControls() {
        enterKeyboardInputMode()
        composeRule.onNodeWithTag("calculator_key_7")
            .requestFocus()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculator_key_7")
            .performKeyInput { pressKey(Key.Enter) }

        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 7")
    }

    @Test
    fun equalsCanBeFocusedForKeyboardAndSwitchAccess() {
        enterKeyboardInputMode()
        composeRule.onNodeWithTag("calculator_key_equals")
            .requestFocus()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculator_key_equals")
            .assertIsFocused()
    }

    @Test
    fun normalUiCalculationStillWorks() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_+").performClick()
        composeRule.onNodeWithTag("calculator_key_3").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()

        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 5")
    }

    @Test
    fun previouslyInterceptedNumericInputIsOrdinaryCalculatorInput() {
        listOf("1", "2", "3", "4").forEach { digit ->
            composeRule.onNodeWithTag("calculator_key_$digit").performClick()
        }
        composeRule.onNodeWithTag("calculator_key_equals").performClick()

        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 1234")
        composeRule.onNodeWithText("SECURITY HOOK TRIGGERED").assertDoesNotExist()
        composeRule.onNodeWithText("INTERCEPTED").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Security Intercepted").assertDoesNotExist()
    }

    @Test
    fun expressionUsesDistinctSpokenArithmeticNames() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_+").performClick()
        composeRule.onNodeWithTag("calculator_key_3").performClick()

        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 2 plus 3")
    }

    @Test
    fun previewResultIsAccessibleWithoutAnnouncementSpam() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_+").performClick()
        composeRule.onNodeWithTag("calculator_key_3").performClick()

        composeRule.onNodeWithTag("calculator_display_result")
            .assertContentDescriptionEquals("Result: 5")
    }

    @Test
    fun evaluationAnnouncesResultThroughHiddenLiveRegion() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_+").performClick()
        composeRule.onNodeWithTag("calculator_key_3").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()

        composeRule.onNodeWithTag("calculator_accessibility_announcement")
            .assert(assertLiveRegion(LiveRegionMode.Polite))
            .assertContentDescriptionEquals("Result: 5")
    }

    @Test
    fun mathematicalErrorAnnouncesAccessibleErrorState() {
        composeRule.onNodeWithTag("calculator_key_1").performClick()
        composeRule.onNodeWithTag("calculator_key_0").performClick()
        composeRule.onNodeWithTag("calculator_key_÷").performClick()
        composeRule.onNodeWithTag("calculator_key_0").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()

        composeRule.onNodeWithTag("calculator_display_result")
            .assertContentDescriptionEquals("Error: Cannot divide by zero")
        composeRule.onNodeWithTag("calculator_accessibility_announcement")
            .assert(assertLiveRegion(LiveRegionMode.Polite))
            .assertContentDescriptionEquals("Error: Cannot divide by zero")
    }

    @Test
    fun statusIsOneReadableDescriptionAndDecorativeLabelsAreHidden() {
        // CALC-02: misleading dead "Scientific mode" status text removed; the status
        // row now describes only real state (shift, MATH notation, angle unit).
        composeRule.onNodeWithTag("calculator_status")
            .assertContentDescriptionEquals("Math input. Angle unit degrees.")

        composeRule.onNodeWithText("EXE").assertDoesNotExist()
        composeRule.onNodeWithText("CONST").assertDoesNotExist()
        composeRule.onNodeWithText("MATH").assertDoesNotExist()
        composeRule.onNodeWithText("NORM-11").assertDoesNotExist()
        composeRule.onNodeWithText("Scientific mode").assertDoesNotExist()

        listOf("CALC", "d/dx", "hyp", "RCL", "ENG", "S⇕D", "Ans", "×10ˣ", "logᵧ", "nPr")
            .forEach { label -> composeRule.onNodeWithText(label).assertDoesNotExist() }
    }

    @Test
    fun historyOverlayAnnouncesPaneAndMovesFocusToClose() {
        enterKeyboardInputMode()
        composeRule.onNodeWithContentDescription("Calculation history").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calculator_history_pane")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Calculation history"))
        composeRule.onNodeWithContentDescription("Close History").assertIsFocused()
    }

    @Test
    fun shiftThenClearDoesNotExitTheCalculator() {
        composeRule.onNodeWithTag("calculator_key_SHIFT").performClick()
        composeRule.onNodeWithTag("calculator_key_AC").performClick()

        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 0")
        assertEquals(Lifecycle.State.RESUMED, composeRule.activityRule.scenario.state)
    }
}

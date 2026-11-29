package com.shadownet.calculator.app

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * Verifies that visible scientific-key labels map to supported parser-backed actions. These are
 * compiled instrumentation checks; runtime execution requires a connected device/emulator.
 */
class CalculatorKeyMappingTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun expressionEquals(expected: String) {
        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals(expected)
    }

    @Test
    fun squareAndSquareRootKeysMapToParserOperations() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_x2").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 4")

        composeRule.onNodeWithTag("calculator_key_AC").performClick()
        composeRule.onNodeWithTag("calculator_key_sqrt").performClick()
        composeRule.onNodeWithTag("calculator_key_1").performClick()
        composeRule.onNodeWithTag("calculator_key_6").performClick()
        composeRule.onNodeWithTag("calculator_key_)").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 4")
    }

    @Test
    fun reciprocalAndFactorialKeysMapToSupportedOperations() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_reciprocal").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 0 point 5")

        composeRule.onNodeWithTag("calculator_key_AC").performClick()
        composeRule.onNodeWithTag("calculator_key_5").performClick()
        composeRule.onNodeWithTag("calculator_key_!").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 120")
    }

    @Test
    fun factorialAndPercentKeysMapToSupportedOperations() {
        composeRule.onNodeWithTag("calculator_key_5").performClick()
        composeRule.onNodeWithTag("calculator_key_!").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 120")

        composeRule.onNodeWithTag("calculator_key_AC").performClick()
        composeRule.onNodeWithTag("calculator_key_5").performClick()
        composeRule.onNodeWithTag("calculator_key_0").performClick()
        composeRule.onNodeWithTag("calculator_key_%").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 0 point 5")
    }

    @Test
    fun shiftChangesScientificKeyBehaviorConsistently() {
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_SHIFT").performClick()
        composeRule.onNodeWithTag("calculator_key_x2").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 8")

        composeRule.onNodeWithTag("calculator_key_AC").performClick()
        composeRule.onNodeWithTag("calculator_key_SHIFT").performClick()
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_reciprocal").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 2")
    }

    @Test
    fun inverseLogarithmicAndExponentialKeysMapToSupportedOperations() {
        // CALC-01: SHIFT+log inserts a bare "10^" power operator — no unbalanced
        // parentheses are produced, so "10^2" evaluates directly to 100.
        composeRule.onNodeWithTag("calculator_key_SHIFT").performClick()
        composeRule.onNodeWithTag("calculator_key_log").performClick()
        composeRule.onNodeWithTag("calculator_key_2").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 100")

        composeRule.onNodeWithTag("calculator_key_AC").performClick()
        // eˣ maps to the parser-backed exp( function.
        composeRule.onNodeWithTag("calculator_key_exp").performClick()
        composeRule.onNodeWithTag("calculator_key_1").performClick()
        composeRule.onNodeWithTag("calculator_key_)").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        composeRule.onNodeWithTag("calculator_display_expression")
            .assertContentDescriptionEquals("Expression: 2 point 7182818285")
    }

    @Test
    fun inverseTrigonometricKeyMapsToSupportedOperations() {
        composeRule.onNodeWithTag("calculator_key_SHIFT").performClick()
        composeRule.onNodeWithTag("calculator_key_sin").performClick()
        composeRule.onNodeWithTag("calculator_key_1").performClick()
        composeRule.onNodeWithTag("calculator_key_)").performClick()
        composeRule.onNodeWithTag("calculator_key_equals").performClick()
        expressionEquals("Expression: 90")
    }

    @Test
    fun alphaKeyIsRemovedEntirely() {
        // CALC-03: the dead ALPHA modifier was removed rather than left disabled.
        composeRule.onNodeWithTag("calculator_key_ALPHA").assertDoesNotExist()
    }
}

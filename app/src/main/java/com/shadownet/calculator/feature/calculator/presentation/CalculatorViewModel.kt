package com.shadownet.calculator.feature.calculator.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.calculator.data.CalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.domain.AngleUnit
import com.shadownet.calculator.feature.calculator.domain.CalculationHistoryItem
import com.shadownet.calculator.feature.calculator.domain.EvaluationResult
import com.shadownet.calculator.feature.calculator.domain.ExpressionParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * ViewModel managing calculator state, the input buffer, math engine evaluation,
 * shift/alpha modifiers and persistent history storage.
 *
 * This class deliberately contains no authentication or protected-feature state.
 * Future host-level security belongs outside the calculator feature.
 */
class CalculatorViewModel(
    private val historyRepository: CalculatorHistoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CalculatorUiState(history = historyRepository.loadHistory())
    )
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private fun clearAccessibilityAnnouncement() {
        _uiState.update { it.copy(accessibilityAnnouncement = null) }
    }

    fun toggleShift() {
        clearAccessibilityAnnouncement()
        _uiState.update { it.copy(isShiftActive = !it.isShiftActive, isAlphaActive = false) }
    }

    fun toggleAlpha() {
        clearAccessibilityAnnouncement()
        _uiState.update { it.copy(isAlphaActive = !it.isAlphaActive, isShiftActive = false) }
    }

    fun onDigitClick(digit: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + digit,
                error = null
            )
        }
        updatePreview()
    }

    fun onOperatorClick(op: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            var current = state.expression
            if (current.isEmpty() && op == "−") {
                current = "−"
            } else if (current.isNotEmpty()) {
                val lastChar = current.last()
                if (isOperatorChar(lastChar) && op != "−") {
                    current = current.dropLast(1) + op
                } else {
                    current += op
                }
            }
            state.copy(
                expression = current,
                error = null,
                isShiftActive = false,
                isAlphaActive = false
            )
        }
        updatePreview()
    }

    fun onFunctionClick(fn: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            val actualFn = if (state.isShiftActive) {
                when (fn) {
                    "sin" -> "asin"
                    "cos" -> "acos"
                    "tan" -> "atan"
                    "log" -> "10^"
                    "ln" -> "e^"
                    "√" -> "cbrt"
                    else -> fn
                }
            } else {
                fn
            }

            val formattedFn = when (actualFn) {
                "√" -> "√("
                "cbrt" -> "cbrt("
                else -> "$actualFn("
            }
            state.copy(
                expression = state.expression + formattedFn,
                error = null,
                isShiftActive = false,
                isAlphaActive = false
            )
        }
        updatePreview()
    }

    fun onParenthesisClick(paren: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + paren,
                error = null,
                isShiftActive = false,
                isAlphaActive = false
            )
        }
        updatePreview()
    }

    fun onInsertText(text: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + text,
                error = null,
                isShiftActive = false,
                isAlphaActive = false
            )
        }
        updatePreview()
    }

    fun onClearClick() {
        clearAccessibilityAnnouncement()
        _uiState.update {
            it.copy(
                expression = "",
                resultPreview = "",
                error = null,
                isShiftActive = false,
                isAlphaActive = false
            )
        }
    }

    fun onDeleteClick() {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            var current = state.expression
            if (current.isNotEmpty()) {
                val functionPrefixes = listOf(
                    "asin(", "acos(", "atan(", "cbrt(", "sqrt(", "sin(", "cos(", "tan(",
                    "log(", "ln(", "abs("
                )
                val matchedPrefix = functionPrefixes.find { current.endsWith(it) }

                current = if (matchedPrefix != null) {
                    current.dropLast(matchedPrefix.length)
                } else {
                    current.dropLast(1)
                }
            }
            state.copy(expression = current, error = null)
        }
        updatePreview()
    }

    fun onEqualsClick() {
        val currentExpr = _uiState.value.expression
        if (currentExpr.isBlank()) return

        val angleMode = _uiState.value.angleUnit
        when (val result = ExpressionParser.evaluate(currentExpr, angleMode)) {
            is EvaluationResult.Success -> {
                val newHistoryItem = CalculationHistoryItem(
                    expression = currentExpr,
                    result = result.formattedResult
                )
                val limitedHistory = (listOf(newHistoryItem) + _uiState.value.history).take(20)
                historyRepository.saveHistory(limitedHistory)

                _uiState.update {
                    it.copy(
                        expression = result.formattedResult,
                        resultPreview = "",
                        error = null,
                        history = limitedHistory,
                        isShiftActive = false,
                        isAlphaActive = false,
                        accessibilityAnnouncement = "Result: ${result.formattedResult}"
                    )
                }
            }
            is EvaluationResult.Error -> {
                _uiState.update {
                    it.copy(
                        error = result.message,
                        resultPreview = "",
                        accessibilityAnnouncement = "Error: ${result.message}"
                    )
                }
            }
        }
    }

    fun toggleScientificMode() {
        clearAccessibilityAnnouncement()
        _uiState.update { it.copy(isScientificMode = !it.isScientificMode) }
    }

    fun toggleAngleUnit() {
        clearAccessibilityAnnouncement()
        _uiState.update {
            val newMode = if (it.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
            it.copy(angleUnit = newMode)
        }
        updatePreview()
    }

    fun onHistoryItemSelect(item: CalculationHistoryItem) {
        clearAccessibilityAnnouncement()
        _uiState.update {
            it.copy(
                expression = item.expression,
                error = null
            )
        }
        updatePreview()
    }

    fun clearHistory() {
        clearAccessibilityAnnouncement()
        historyRepository.clearHistory()
        _uiState.update { it.copy(history = emptyList()) }
    }

    private fun updatePreview() {
        val current = _uiState.value.expression
        if (current.isBlank()) {
            _uiState.update { it.copy(resultPreview = "") }
            return
        }

        val angleMode = _uiState.value.angleUnit
        val evalResult = ExpressionParser.evaluate(current, angleMode)
        if (evalResult is EvaluationResult.Success && evalResult.formattedResult != current) {
            _uiState.update { it.copy(resultPreview = evalResult.formattedResult, error = null) }
        } else {
            _uiState.update { it.copy(resultPreview = "") }
        }
    }

    private fun isOperatorChar(c: Char): Boolean {
        return c == '+' || c == '−' || c == '-' || c == '×' || c == '*' ||
            c == '÷' || c == '/' || c == '^'
    }
}

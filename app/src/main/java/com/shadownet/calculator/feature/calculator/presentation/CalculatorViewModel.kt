package com.shadownet.calculator.feature.calculator.presentation

import androidx.lifecycle.SavedStateHandle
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
 * shift modifier and persistent history storage.
 *
 * This class deliberately contains no authentication or protected-feature state.
 * Future host-level security belongs outside the calculator feature.
 *
 * Process-death recovery (CALC-06): the expression, SHIFT modifier and angle unit are
 * mirrored into [SavedStateHandle] so they survive configuration changes and process
 * recreation. No sensitive data is stored here — calculator expressions are public
 * surface content by design.
 */
class CalculatorViewModel(
    private val historyRepository: CalculatorHistoryRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CalculatorUiState(
            expression = savedStateHandle.get<String>(KEY_EXPRESSION) ?: "",
            angleUnit = restoreAngleUnit(savedStateHandle.get<String>(KEY_ANGLE_UNIT)),
            history = historyRepository.loadHistory(),
            isShiftActive = savedStateHandle.get<Boolean>(KEY_SHIFT_ACTIVE) ?: false
        )
    )
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private fun clearAccessibilityAnnouncement() {
        _uiState.update { it.copy(accessibilityAnnouncement = null) }
    }

    private fun persistUiState() {
        val state = _uiState.value
        savedStateHandle[KEY_EXPRESSION] = state.expression
        savedStateHandle[KEY_SHIFT_ACTIVE] = state.isShiftActive
        savedStateHandle[KEY_ANGLE_UNIT] = state.angleUnit.name
    }

    fun toggleShift() {
        clearAccessibilityAnnouncement()
        _uiState.update { it.copy(isShiftActive = !it.isShiftActive) }
        persistUiState()
    }

    fun onDigitClick(digit: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + digit,
                error = null
            )
        }
        persistUiState()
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
                isShiftActive = false
            )
        }
        persistUiState()
        updatePreview()
    }

    fun onParenthesisClick(paren: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + paren,
                error = null,
                isShiftActive = false
            )
        }
        persistUiState()
        updatePreview()
    }

    fun onInsertText(text: String) {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            state.copy(
                expression = state.expression + text,
                error = null,
                isShiftActive = false
            )
        }
        persistUiState()
        updatePreview()
    }

    fun onClearClick() {
        clearAccessibilityAnnouncement()
        _uiState.update {
            it.copy(
                expression = "",
                resultPreview = "",
                error = null,
                isShiftActive = false
            )
        }
        persistUiState()
    }

    fun onDeleteClick() {
        clearAccessibilityAnnouncement()
        _uiState.update { state ->
            var current = state.expression
            if (current.isNotEmpty()) {
                val functionPrefixes = listOf(
                    "asin(", "acos(", "atan(", "cbrt(", "sqrt(", "sin(", "cos(", "tan(",
                    "log(", "ln(", "abs(", "exp(", "sec(", "csc(", "cot(",
                    "sinh(", "cosh(", "tanh("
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
        persistUiState()
        updatePreview()
    }

    fun onEqualsClick() {
        val currentExpr = _uiState.value.expression
        if (currentExpr.isBlank()) return

        val angleMode = _uiState.value.angleUnit
        when (val result = ExpressionParser.evaluate(currentExpr, angleMode)) {
            is EvaluationResult.Success -> {
                val newHistoryItem = CalculationHistoryItem(
                    // CALC-07: ids must be unique even for rapid successive evaluations.
                    // max(existing)+1 is monotonic within the visible history and cannot
                    // collide with System.currentTimeMillis() ids already persisted.
                    id = nextHistoryId(),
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
                        accessibilityAnnouncement = "Result: ${result.formattedResult}"
                    )
                }
                persistUiState()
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

    fun toggleAngleUnit() {
        clearAccessibilityAnnouncement()
        _uiState.update {
            val newMode = if (it.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
            it.copy(angleUnit = newMode)
        }
        persistUiState()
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
        persistUiState()
        updatePreview()
    }

    fun clearHistory() {
        clearAccessibilityAnnouncement()
        historyRepository.clearHistory()
        _uiState.update { it.copy(history = emptyList()) }
    }

    private fun nextHistoryId(): Long {
        val existingMax = _uiState.value.history.maxOfOrNull { it.id }
        return if (existingMax != null) {
            existingMax + 1
        } else {
            // First entry: seed with the wall clock so ids stay roughly time-ordered;
            // subsequent entries increment from the maximum.
            System.currentTimeMillis()
        }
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

    private companion object {
        const val KEY_EXPRESSION = "calculator_expression"
        const val KEY_SHIFT_ACTIVE = "calculator_shift_active"
        const val KEY_ANGLE_UNIT = "calculator_angle_unit"

        fun restoreAngleUnit(name: String?): AngleUnit =
            AngleUnit.entries.firstOrNull { it.name == name } ?: AngleUnit.DEG
    }
}

package com.shadownet.calculator.feature.calculator.presentation

import com.shadownet.calculator.feature.calculator.domain.AngleUnit
import com.shadownet.calculator.feature.calculator.domain.CalculationHistoryItem

/**
 * Immutable state holding the current UI model for the scientific calculator screen.
 */
data class CalculatorUiState(
    val expression: String = "",
    val resultPreview: String = "",
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val error: String? = null,
    val history: List<CalculationHistoryItem> = emptyList(),
    val isShiftActive: Boolean = false,
    val accessibilityAnnouncement: String? = null
)

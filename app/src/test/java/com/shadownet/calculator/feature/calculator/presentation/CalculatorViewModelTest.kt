package com.shadownet.calculator.feature.calculator.presentation

import com.shadownet.calculator.feature.calculator.data.CalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.domain.AngleUnit
import com.shadownet.calculator.feature.calculator.domain.CalculationHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorViewModelTest {

    private class FakeHistoryRepository(
        private var history: List<CalculationHistoryItem> = emptyList()
    ) : CalculatorHistoryRepository {
        override fun loadHistory(): List<CalculationHistoryItem> = history

        override fun saveHistory(history: List<CalculationHistoryItem>) {
            this.history = history
        }

        override fun clearHistory() {
            history = emptyList()
        }
    }

    private fun viewModel(
        repository: CalculatorHistoryRepository = FakeHistoryRepository()
    ): CalculatorViewModel = CalculatorViewModel(repository)

    @Test
    fun normalCalculationStillEvaluatesAfterTriggerRemoval() {
        val vm = viewModel()

        vm.onDigitClick("2")
        vm.onOperatorClick("+")
        vm.onDigitClick("3")
        vm.onEqualsClick()

        val state = vm.uiState.value
        assertEquals("5", state.expression)
        assertNull(state.error)
        assertEquals(1, state.history.size)
        assertEquals("2+3", state.history.single().expression)
        assertEquals("5", state.history.single().result)
    }

    @Test
    fun previouslyInterceptedFourDigitInputEvaluatesAsOrdinaryNumber() {
        val repository = FakeHistoryRepository()
        val vm = viewModel(repository)

        "1234".forEach { digit -> vm.onDigitClick(digit.toString()) }
        vm.onEqualsClick()

        val state = vm.uiState.value
        assertEquals("1234", state.expression)
        assertNull(state.error)
        assertEquals("1234", state.history.single().result)
        assertEquals("1234", repository.loadHistory().single().result)
    }

    @Test
    fun shiftAndAlphaAreMutuallyExclusive() {
        val vm = viewModel()

        vm.toggleShift()
        assertTrue(vm.uiState.value.isShiftActive)
        assertFalse(vm.uiState.value.isAlphaActive)

        vm.toggleAlpha()
        assertFalse(vm.uiState.value.isShiftActive)
        assertTrue(vm.uiState.value.isAlphaActive)

        vm.toggleShift()
        assertTrue(vm.uiState.value.isShiftActive)
        assertFalse(vm.uiState.value.isAlphaActive)
    }

    @Test
    fun operatorResetsModifiersAndShiftMapsInverseFunction() {
        val vm = viewModel()

        vm.toggleShift()
        vm.onFunctionClick("sin")
        assertEquals("asin(", vm.uiState.value.expression)
        assertFalse(vm.uiState.value.isShiftActive)

        vm.toggleAlpha()
        vm.onOperatorClick("+")
        assertEquals("asin(+", vm.uiState.value.expression)
        assertFalse(vm.uiState.value.isAlphaActive)
    }

    @Test
    fun clearAlwaysClearsCalculatorAndNeverActsAsHiddenExit() {
        val vm = viewModel()

        vm.toggleShift()
        vm.onDigitClick("9")
        vm.onClearClick()

        val state = vm.uiState.value
        assertEquals("", state.expression)
        assertFalse(state.isShiftActive)
        assertFalse(state.isAlphaActive)
    }

    @Test
    fun angleUnitToggleUpdatesStateAndPreview() {
        val vm = viewModel()

        assertEquals(AngleUnit.DEG, vm.uiState.value.angleUnit)
        vm.toggleAngleUnit()
        assertEquals(AngleUnit.RAD, vm.uiState.value.angleUnit)
        vm.toggleAngleUnit()
        assertEquals(AngleUnit.DEG, vm.uiState.value.angleUnit)
    }

    @Test
    fun deleteRemovesWholeFunctionPrefix() {
        val vm = viewModel()

        vm.onFunctionClick("sin")
        vm.onDeleteClick()

        assertEquals("", vm.uiState.value.expression)
    }

    @Test
    fun historySelectionRestoresExpressionAndClearHistoryPersists() {
        val existing = CalculationHistoryItem(1L, "2+2", "4")
        val repository = FakeHistoryRepository(listOf(existing))
        val vm = viewModel(repository)

        assertEquals(listOf(existing), vm.uiState.value.history)
        vm.onHistoryItemSelect(existing)
        assertEquals("2+2", vm.uiState.value.expression)

        vm.clearHistory()
        assertTrue(vm.uiState.value.history.isEmpty())
        assertTrue(repository.loadHistory().isEmpty())
    }

    @Test
    fun divisionByZeroProducesAccessibleErrorState() {
        val vm = viewModel()

        vm.onDigitClick("1")
        vm.onDigitClick("0")
        vm.onOperatorClick("÷")
        vm.onDigitClick("0")
        vm.onEqualsClick()

        val state = vm.uiState.value
        assertEquals("Cannot divide by zero", state.error)
        assertTrue(state.history.isEmpty())

        vm.onDigitClick("5")
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun accessibilityAnnouncementIsSetOnEvaluationAndClearedOnInput() {
        val vm = viewModel()

        vm.onDigitClick("2")
        vm.onOperatorClick("+")
        vm.onDigitClick("3")
        assertNull(vm.uiState.value.accessibilityAnnouncement)

        vm.onEqualsClick()
        assertEquals("Result: 5", vm.uiState.value.accessibilityAnnouncement)

        vm.onDigitClick("1")
        assertNull(vm.uiState.value.accessibilityAnnouncement)
    }

    @Test
    fun obsoleteInterceptionStateAndTriggerTypesAreAbsent() {
        val stateFieldNames = CalculatorUiState::class.java.declaredFields.map { it.name }
        assertFalse(stateFieldNames.any { it.contains("intercept", ignoreCase = true) })
        assertFalse(stateFieldNames.any { it.contains("security", ignoreCase = true) })

        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("com.shadownet.calculator.security.SampleSecurityTriggerEvaluator")
        }
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("com.shadownet.calculator.security.TriggerEvaluator")
        }
    }
}

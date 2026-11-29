package com.shadownet.calculator.feature.calculator.presentation

import androidx.lifecycle.SavedStateHandle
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
        repository: CalculatorHistoryRepository = FakeHistoryRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): CalculatorViewModel = CalculatorViewModel(repository, savedStateHandle)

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
    fun shiftTogglesAndResetsOnInput() {
        val vm = viewModel()

        vm.toggleShift()
        assertTrue(vm.uiState.value.isShiftActive)

        vm.toggleShift()
        assertFalse(vm.uiState.value.isShiftActive)

        vm.toggleShift()
        vm.onInsertText("asin(")
        assertFalse(vm.uiState.value.isShiftActive)
        assertEquals("asin(", vm.uiState.value.expression)
    }

    @Test
    fun deadAlphaAndScientificModeStateAreAbsent() {
        val fieldNames = CalculatorUiState::class.java.declaredFields.map { it.name }
        assertFalse(fieldNames.any { it.contains("alpha", ignoreCase = true) })
        assertFalse(fieldNames.any { it.contains("scientific", ignoreCase = true) })
    }

    @Test
    fun operatorResetsShiftModifier() {
        val vm = viewModel()

        vm.toggleShift()
        vm.onDigitClick("5")
        vm.onOperatorClick("+")
        assertEquals("5+", vm.uiState.value.expression)
        assertFalse(vm.uiState.value.isShiftActive)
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

        vm.onInsertText("sin(")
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
    fun rapidSuccessiveEvaluationsProduceUniqueHistoryIds() {
        val vm = viewModel()

        vm.onDigitClick("1")
        vm.onEqualsClick()
        vm.onDigitClick("2")
        vm.onEqualsClick()
        vm.onDigitClick("3")
        vm.onEqualsClick()

        val ids = vm.uiState.value.history.map { it.id }
        assertEquals(3, ids.size)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun savedStateHandleRestoresExpressionModifiersAndAngleUnit() {
        val handle = SavedStateHandle()
        val first = viewModel(savedStateHandle = handle)

        first.toggleShift()
        first.toggleAngleUnit()
        first.onDigitClick("4")
        first.onOperatorClick("+")
        first.onDigitClick("2")

        val restored = viewModel(savedStateHandle = handle)
        val state = restored.uiState.value

        assertEquals("4+2", state.expression)
        assertFalse(state.isShiftActive) // operator reset clears SHIFT
        assertEquals(AngleUnit.RAD, state.angleUnit)
    }

    @Test
    fun savedStateHandleRestoresShiftWhenStillActive() {
        val handle = SavedStateHandle()
        val first = viewModel(savedStateHandle = handle)
        first.toggleShift()

        val restored = viewModel(savedStateHandle = handle)
        assertTrue(restored.uiState.value.isShiftActive)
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
    fun newScientificFunctionsEvaluateThroughViewModel() {
        val vm = viewModel()

        vm.onInsertText("exp(")
        vm.onDigitClick("0")
        vm.onInsertText(")")
        vm.onEqualsClick()
        assertEquals("1", vm.uiState.value.expression)

        vm.onClearClick()
        vm.onInsertText("sec(")
        vm.onDigitClick("0")
        vm.onInsertText(")")
        vm.onEqualsClick()
        assertEquals("1", vm.uiState.value.expression)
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

    @Test
    fun historyIdsRemainUniqueAcrossViewModelRecreation() {
        val repository = FakeHistoryRepository()
        val first = viewModel(repository)
        first.onDigitClick("7")
        first.onEqualsClick()

        val second = viewModel(repository)
        second.onDigitClick("8")
        second.onEqualsClick()

        val ids = second.uiState.value.history.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(2, ids.size)
    }
}

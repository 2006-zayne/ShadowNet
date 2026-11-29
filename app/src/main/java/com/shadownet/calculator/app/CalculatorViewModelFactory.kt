package com.shadownet.calculator.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.shadownet.calculator.feature.calculator.data.CalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.presentation.CalculatorViewModel

/**
 * Application-host factory. Keeps Android storage construction out of the calculator ViewModel
 * and supplies the [androidx.lifecycle.SavedStateHandle] used for process-death state
 * restoration (expression, modifiers, angle unit).
 */
class CalculatorViewModelFactory(
    private val historyRepository: CalculatorHistoryRepository
) : ViewModelProvider.Factory {

    constructor(context: Context) : this(
        com.shadownet.calculator.feature.calculator.data
            .SharedPreferencesCalculatorHistoryRepository(context.applicationContext)
    )

    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        create(modelClass, CreationExtras.Empty)

    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        require(modelClass.isAssignableFrom(CalculatorViewModel::class.java)) {
            "Unsupported ViewModel class: ${modelClass.name}"
        }
        @Suppress("UNCHECKED_CAST")
        val handle = runCatching { extras.createSavedStateHandle() }
            .getOrElse { androidx.lifecycle.SavedStateHandle() }
        return CalculatorViewModel(historyRepository, handle) as T
    }
}

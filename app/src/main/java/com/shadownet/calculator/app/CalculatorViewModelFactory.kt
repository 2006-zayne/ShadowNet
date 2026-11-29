package com.shadownet.calculator.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.shadownet.calculator.feature.calculator.data.SharedPreferencesCalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.presentation.CalculatorViewModel

/**
 * Application-host factory. Keeps Android storage construction out of the calculator ViewModel.
 */
class CalculatorViewModelFactory(context: Context) : ViewModelProvider.Factory {

    private val repository = SharedPreferencesCalculatorHistoryRepository(context.applicationContext)

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(CalculatorViewModel::class.java)) {
            "Unsupported ViewModel class: ${modelClass.name}"
        }
        @Suppress("UNCHECKED_CAST")
        return CalculatorViewModel(repository) as T
    }
}

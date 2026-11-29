package com.shadownet.calculator.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.shadownet.calculator.feature.calculator.presentation.CalculatorScreen
import com.shadownet.calculator.feature.calculator.presentation.CalculatorViewModel

/**
 * Main Activity hosting the Scientific Calculator Compose UI.
 */
class MainActivity : ComponentActivity() {

    private val calculatorViewModel: CalculatorViewModel by viewModels {
        CalculatorViewModelFactory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CalculatorScreen(viewModel = calculatorViewModel)
        }
    }
}

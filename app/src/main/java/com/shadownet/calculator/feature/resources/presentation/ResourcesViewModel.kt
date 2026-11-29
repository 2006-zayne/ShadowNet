package com.shadownet.calculator.feature.resources.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shadownet.calculator.feature.resources.data.SupportResourceRepository
import com.shadownet.calculator.feature.resources.domain.SupportResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ResourcesUiState(
    val isLoading: Boolean = true,
    val resources: List<SupportResource> = emptyList(),
    val errorMessage: String? = null
)

/** ViewModel for [ResourcesScreen]. */
class ResourcesViewModel(
    private val repository: SupportResourceRepository,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(ResourcesUiState())
    val uiState: StateFlow<ResourcesUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            try {
                repository.observeResources().collect { list ->
                    _uiState.value = ResourcesUiState(isLoading = false, resources = list)
                }
            } catch (e: Exception) {
                _uiState.value = ResourcesUiState(
                    isLoading = false,
                    errorMessage = "Could not load resources"
                )
            }
        }
    }

    companion object {
        fun factory(repository: SupportResourceRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { ResourcesViewModel(repository) } }
    }
}

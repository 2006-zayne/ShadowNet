package com.shadownet.calculator.feature.auth.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.PinKdf
import com.shadownet.calculator.core.security.PinPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * ViewModel for PIN creation and confirmation (routes `pin_setup` / `pin_confirm`).
 *
 * Security contract:
 * - The first (create) PIN is held only in the private [pendingPin] field for the
 *   duration of the confirm step. It is never written to [PinSetupUiState] persistence,
 *   SavedStateHandle, logs or navigation arguments.
 * - The raw PIN is never stored; only the [com.shadownet.calculator.core.security.PinVerifier]
 *   produced by [PinKdf] is persisted via [PinCredentialStore].
 * - PBKDF2 derivation (120k iterations) runs on [ioDispatcher], off the UI thread.
 * - Process death mid-setup restarts at CREATE; the pending PIN is intentionally not
 *   recoverable.
 */
class PinSetupViewModel(
    private val pinCredentialStore: PinCredentialStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _uiState = MutableStateFlow(PinSetupUiState())
    val uiState: StateFlow<PinSetupUiState> = _uiState.asStateFlow()

    /** First-step PIN held in memory only while CONFIRM is active. Never persisted. */
    private var pendingPin: String? = null

    private var submitJob: Job? = null

    /** True when a credential already exists; setup must not silently overwrite it. */
    private val alreadyEnrolled: Boolean = pinCredentialStore.isEnrolled

    init {
        if (alreadyEnrolled) {
            _uiState.update {
                it.copy(errorMessage = "A private PIN is already set up on this device.")
            }
        }
    }

    fun onDigitEntered(digit: String) {
        val state = _uiState.value
        if (state.step == PinSetupStep.DONE || state.isSubmitting || alreadyEnrolled) return
        if (state.entry.length >= PinPolicy.MAX_PIN_LENGTH) return
        _uiState.update {
            it.copy(entry = it.entry + digit, errorMessage = null)
        }
    }

    fun onDeletePressed() {
        val state = _uiState.value
        if (state.step == PinSetupStep.DONE || state.isSubmitting || alreadyEnrolled) return
        if (state.entry.isEmpty()) return
        _uiState.update {
            it.copy(entry = it.entry.dropLast(1), errorMessage = null)
        }
    }

    /**
     * Explicit confirmation action. In CREATE it validates length and advances to
     * CONFIRM; in CONFIRM it compares against the pending PIN and, on match, derives
     * and stores the verifier.
     */
    fun onContinuePressed() {
        when (_uiState.value.step) {
            PinSetupStep.CREATE -> advanceToConfirm()
            PinSetupStep.CONFIRM -> confirmAndSubmit()
            PinSetupStep.DONE -> Unit
        }
    }

    private fun advanceToConfirm() {
        val entry = _uiState.value.entry
        if (!PinPolicy.isValidPin(entry)) {
            _uiState.update {
                it.copy(errorMessage = "Choose a PIN of ${PinPolicy.MIN_PIN_LENGTH} to ${PinPolicy.MAX_PIN_LENGTH} digits.")
            }
            return
        }
        pendingPin = entry
        _uiState.update {
            it.copy(step = PinSetupStep.CONFIRM, entry = "", errorMessage = null)
        }
    }

    private fun confirmAndSubmit() {
        val first = pendingPin ?: run {
            // Pending PIN lost (e.g. process recreation); restart creation safely.
            _uiState.update {
                it.copy(step = PinSetupStep.CREATE, entry = "", errorMessage = null)
            }
            return
        }
        val second = _uiState.value.entry
        if (!PinPolicy.pinsMatch(first, second)) {
            pendingPin = null
            _uiState.update {
                it.copy(
                    step = PinSetupStep.CREATE,
                    entry = "",
                    errorMessage = "PINs did not match. Start again."
                )
            }
            return
        }
        submitVerifier(first)
    }

    private fun submitVerifier(pin: String) {
        if (submitJob?.isActive == true) return
        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        submitJob = scope.launch {
            try {
                val verifier = PinKdf.createVerifier(pin)
                pinCredentialStore.saveVerifier(verifier)
                pendingPin = null
                _uiState.update {
                    it.copy(step = PinSetupStep.DONE, isSubmitting = false, entry = "")
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = "PIN setup could not be completed. Try again."
                    )
                }
            }
        }
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}

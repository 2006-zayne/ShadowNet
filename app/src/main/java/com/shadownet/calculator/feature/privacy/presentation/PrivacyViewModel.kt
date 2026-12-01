package com.shadownet.calculator.feature.privacy.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.core.security.BiometricAvailability
import com.shadownet.calculator.core.security.BiometricFeature
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.feature.privacy.data.AppDataController
import com.shadownet.calculator.feature.privacy.data.ThemePreferenceGateway
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for [PrivacyScreen].
 *
 * Theme changes persist through [ThemePreferenceGateway] (the existing
 * ThemePreferenceManager) — there is no competing theme system. The host
 * activity/app observes the same preference for [com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme].
 */
class PrivacyViewModel(
    private val appDataController: AppDataController,
    private val themeGateway: ThemePreferenceGateway,
    private val pinCredentialStore: PinCredentialStore,
    private val workScope: CoroutineScope? = null,
    /**
     * Scope for the destructive wipe. The controller locks the session first,
     * which navigates the user away and can clear this ViewModel — the deletion
     * must therefore run on an application-scoped [CoroutineScope] supplied by
     * the host, not [viewModelScope].
     */
    private val deletionScope: CoroutineScope? = null,
    /**
     * Invoked once after a fully verified wipe, on [deletionScope]. The host
     * uses it to navigate back to the calculator because the screen's own
     * composition (and its `deletionConfirmed` effect) may already be gone.
     */
    private val onPrivateDataWiped: (() -> Unit)? = null,
    /**
     * SNET-07.2 optional biometric unlock. Nullable so existing factory call
     * sites/tests keep compiling; when absent the settings row reports the
     * feature as unavailable.
     */
    private val biometricFeature: BiometricFeature? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    /** Live biometric state owned by [BiometricFeature]; mirrored for the UI. */
    val biometricState: StateFlow<BiometricFeature.UiState> =
        biometricFeature?.uiState
            ?: MutableStateFlow(
                BiometricFeature.UiState(
                    availability = BiometricAvailability.UNSUPPORTED_API
                )
            )

    private val _uiState = MutableStateFlow(
        PrivacySettingsUiState(
            themeMode = themeGateway.current(),
            isPinEnrolled = pinCredentialStore.isEnrolled
        )
    )
    val uiState: StateFlow<PrivacySettingsUiState> = _uiState.asStateFlow()

    fun onThemeModeSelected(mode: ThemeMode) {
        themeGateway.set(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    // --- SNET-07.2 biometric unlock settings ---------------------------------

    /** Re-evaluates hardware/enrollment/PIN-binding state for the settings row. */
    fun refreshBiometrics() {
        biometricFeature?.refresh()
    }

    /** User asked to enable biometrics — require PIN verification first. */
    fun requestBiometricEnable() {
        if (biometricFeature == null) return
        _uiState.update {
            it.copy(
                biometricPinConfirmVisible = true,
                biometricPinError = null
            )
        }
    }

    fun cancelBiometricEnable() {
        _uiState.update {
            it.copy(biometricPinConfirmVisible = false, biometricPinError = null)
        }
    }

    /**
     * Verifies the entered PIN against the enrolled verifier (KDF off the main
     * thread via the feature). Only on success is the BiometricPrompt enrollment
     * requested — the nonce tells the screen to launch it exactly once.
     */
    fun submitBiometricPin(pin: String) {
        val feature = biometricFeature ?: return
        if (!_uiState.value.biometricPinConfirmVisible) return
        scope.launch {
            val verified = feature.verifyPinForEnable(pin)
            _uiState.update {
                if (verified) {
                    it.copy(
                        biometricPinConfirmVisible = false,
                        biometricPinError = null,
                        biometricPromptRequestNonce = it.biometricPromptRequestNonce + 1
                    )
                } else {
                    it.copy(biometricPinError = "Incorrect PIN. Try again.")
                }
            }
        }
    }

    /** Disables biometric unlock immediately (no prompt needed to turn off). */
    fun disableBiometric() {
        biometricFeature?.disable()
    }

    /**
     * Called by the screen when [PrivacySettingsUiState.biometricPromptRequestNonce]
     * changes. Launches the BIOMETRIC_STRONG enrollment prompt on [activity].
     */
    fun launchBiometricEnablePrompt(activity: androidx.fragment.app.FragmentActivity) {
        biometricFeature?.beginEnable(activity)
    }

    /** Counts for the destructive-confirmation dialog. */
    suspend fun deletionSummary(): AppDataController.DeletionSummary =
        appDataController.deletionSummary()

    /** Deletes only journal entries. [onResult] receives true on success. */
    fun deleteJournalEntries(onResult: (Boolean) -> Unit = {}) {
        scope.launch {
            _uiState.update { it.copy(isDeleting = true, deleteError = null) }
            try {
                appDataController.deleteAllJournalEntries()
                _uiState.update { it.copy(isDeleting = false) }
                onResult(true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isDeleting = false, deleteError = "Could not delete journal entries")
                }
                onResult(false)
            }
        }
    }

    /**
     * Deletes ALL private data and locks the session. On success
     * [PrivacySettingsUiState.deletionConfirmed] becomes true; the caller must
     * navigate back to the calculator. On failure [PrivacySettingsUiState.deleteError]
     * is set and success is never reported.
     */
    fun deleteAllPrivateData(onCompleted: () -> Unit = {}) {
        val wipeScope = deletionScope ?: scope
        wipeScope.launch {
            _uiState.update { it.copy(isDeleting = true, deleteError = null, deletionConfirmed = false) }
            try {
                appDataController.deleteAllPrivateData()
                _uiState.update {
                    it.copy(isDeleting = false, deletionConfirmed = true, isPinEnrolled = false)
                }
                onCompleted()
                onPrivateDataWiped?.invoke()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDeleting = false,
                        deleteError = "Deletion did not complete. Some data may remain — " +
                            "please try again."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            appDataController: AppDataController,
            themeGateway: ThemePreferenceGateway,
            pinCredentialStore: PinCredentialStore,
            deletionScope: CoroutineScope? = null,
            onPrivateDataWiped: (() -> Unit)? = null,
            biometricFeature: BiometricFeature? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PrivacyViewModel(
                    appDataController,
                    themeGateway,
                    pinCredentialStore,
                    deletionScope = deletionScope,
                    onPrivateDataWiped = onPrivateDataWiped,
                    biometricFeature = biometricFeature
                )
            }
        }
    }
}

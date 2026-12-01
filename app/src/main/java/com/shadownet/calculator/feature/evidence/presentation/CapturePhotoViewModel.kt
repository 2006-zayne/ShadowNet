package com.shadownet.calculator.feature.evidence.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreException
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CapturePhase { PERMISSION, CAMERA, CAPTURED, SAVING, SAVED, ERROR }

data class CapturePhotoUiState(
    val phase: CapturePhase = CapturePhase.PERMISSION,
    val hasCameraPermission: Boolean = false,
    val frontCamera: Boolean = false,
    val flashEnabled: Boolean = false,
    val capturedFile: File? = null,
    val title: String = "",
    val description: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

/**
 * ViewModel for the photo-capture screen. The camera itself lives in the
 * composable (CameraX needs a LifecycleOwner); this VM owns permission state,
 * the captured-temp-file lifecycle and the encrypted commit.
 *
 * The captured JPEG is written by CameraX to an app-private cache temp file.
 * [save] streams it through [EvidenceRepository.storeEvidence], which encrypts
 * it into the vault and deletes the plaintext temp. [retake]/[cancel]/onCleared
 * delete the temp so plaintext lifetime is minimal.
 */
class CapturePhotoViewModel(
    private val repository: EvidenceRepository,
    private val journalEntryId: String?,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(CapturePhotoUiState())
    val uiState: StateFlow<CapturePhotoUiState> = _uiState.asStateFlow()

    fun onPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = granted,
                phase = if (granted) CapturePhase.CAMERA else CapturePhase.ERROR,
                errorMessage = if (granted) null else
                    "Camera permission is needed to take a photo. You can go back " +
                        "and import an existing picture instead."
            )
        }
    }

    fun cameraReady() {
        _uiState.update {
            if (it.phase == CapturePhase.PERMISSION || it.phase == CapturePhase.CAMERA) {
                it.copy(phase = CapturePhase.CAMERA)
            } else it
        }
    }

    fun toggleCamera() = _uiState.update { it.copy(frontCamera = !it.frontCamera) }

    fun toggleFlash() = _uiState.update { it.copy(flashEnabled = !it.flashEnabled) }

    fun onPhotoCaptured(file: File) {
        _uiState.update {
            it.copy(phase = CapturePhase.CAPTURED, capturedFile = file, title = "", description = "")
        }
    }

    fun updateTitle(title: String) = _uiState.update { it.copy(title = title) }
    fun updateDescription(description: String) = _uiState.update { it.copy(description = description) }

    fun retake() {
        _uiState.value.capturedFile?.delete()
        _uiState.update {
            it.copy(phase = CapturePhase.CAMERA, capturedFile = null)
        }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        val file = state.capturedFile ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true, phase = CapturePhase.SAVING, errorMessage = null) }
        scope.launch {
            try {
                repository.storeEvidence(
                    EvidenceStoreRequest(
                        type = EvidenceType.PHOTO,
                        source = EvidenceSource.CAPTURE_PHOTO,
                        title = state.title.ifBlank { "Photo" },
                        description = state.description,
                        mimeType = "image/jpeg",
                        eventAtEpochMs = System.currentTimeMillis(),
                        journalEntryIds = listOfNotNull(journalEntryId),
                        plaintextFile = file
                    )
                )
                file.delete()
                _uiState.update { it.copy(isSaving = false, phase = CapturePhase.SAVED) }
                onSaved()
            } catch (t: Throwable) {
                // Encryption failed: keep the plaintext temp so the user can retry
                // or discard explicitly — never silently drop captured evidence.
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        phase = CapturePhase.CAPTURED,
                        errorMessage = "Could not encrypt and save. " +
                            "Your photo is still on this screen — try saving again " +
                            "or discard it."
                    )
                }
            }
        }
    }

    fun cancel(onCancelled: () -> Unit) {
        _uiState.value.capturedFile?.delete()
        _uiState.update { it.copy(capturedFile = null) }
        onCancelled()
    }

    override fun onCleared() {
        _uiState.value.capturedFile?.delete()
        super.onCleared()
    }
}

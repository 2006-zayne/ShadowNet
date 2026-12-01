package com.shadownet.calculator.feature.evidence.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VideoCapturePhase {
    PERMISSION,
    CAMERA,
    RECORDING,
    RECORDED,
    SAVING,
    SAVED,
    ERROR
}

data class CaptureVideoUiState(
    val phase: VideoCapturePhase = VideoCapturePhase.PERMISSION,
    val hasCameraPermission: Boolean = false,
    val hasMicPermission: Boolean = false,
    val frontCamera: Boolean = false,
    val recordingElapsedMs: Long = 0,
    val recordedFile: File? = null,
    val recordedDurationMs: Long? = null,
    val title: String = "",
    val description: String = "",
    val notice: String? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val isRecording: Boolean get() = phase == VideoCapturePhase.RECORDING
}

/**
 * ViewModel for video capture. The CameraX [androidx.camera.video.Recording]
 * object lives in the screen (it needs a Context); this VM owns permission
 * state, the recording clock, interruption policy and the encrypted commit.
 *
 * Interruption policy: if the app is backgrounded or the session locks while
 * recording, the screen stops the recorder; the finalized file is kept and
 * presented for explicit Save/Discard — recordings are never continued
 * secretly in the background and completed footage is not silently lost.
 */
class CaptureVideoViewModel(
    private val repository: EvidenceRepository,
    private val journalEntryId: String?,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(CaptureVideoUiState())
    val uiState: StateFlow<CaptureVideoUiState> = _uiState.asStateFlow()

    private var clockJob: Job? = null
    private var recordingStartedAtMs: Long = 0L

    fun onCameraPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = granted,
                phase = if (granted) VideoCapturePhase.CAMERA else VideoCapturePhase.ERROR,
                errorMessage = if (granted) null else
                    "Camera permission is needed to record video."
            )
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun cameraReady() {
        _uiState.update {
            if (it.phase == VideoCapturePhase.PERMISSION ||
                it.phase == VideoCapturePhase.CAMERA
            ) {
                it.copy(phase = VideoCapturePhase.CAMERA)
            } else it
        }
    }

    fun toggleCamera() = _uiState.update { it.copy(frontCamera = !it.frontCamera) }

    /** Called by the screen when CameraX reports recording start. */
    fun onRecordingStarted() {
        recordingStartedAtMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                phase = VideoCapturePhase.RECORDING,
                recordingElapsedMs = 0,
                notice = null,
                errorMessage = null
            )
        }
        clockJob?.cancel()
        clockJob = scope.launch {
            while (true) {
                delay(500)
                _uiState.update {
                    it.copy(
                        recordingElapsedMs = System.currentTimeMillis() - recordingStartedAtMs
                    )
                }
            }
        }
    }

    /** Called when the user stops recording or an interruption finalizes it. */
    fun onRecordingFinished(file: File?, interrupted: Boolean, error: String? = null) {
        clockJob?.cancel()
        val elapsed = _uiState.value.recordingElapsedMs
        _uiState.update {
            it.copy(
                phase = if (file != null) VideoCapturePhase.RECORDED else VideoCapturePhase.CAMERA,
                recordedFile = file,
                recordedDurationMs = elapsed.takeIf { v -> v > 0 },
                recordingElapsedMs = 0,
                notice = when {
                    interrupted && file != null ->
                        "Recording was interrupted. Review it, then save or discard."
                    interrupted -> "Recording was interrupted before any footage was saved."
                    else -> null
                },
                errorMessage = error
            )
        }
    }

    fun updateTitle(title: String) = _uiState.update { it.copy(title = title) }
    fun updateDescription(description: String) = _uiState.update { it.copy(description = description) }

    fun retake() {
        _uiState.value.recordedFile?.delete()
        _uiState.update {
            it.copy(
                phase = VideoCapturePhase.CAMERA,
                recordedFile = null,
                recordedDurationMs = null,
                title = "",
                description = "",
                notice = null
            )
        }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        val file = state.recordedFile ?: return
        if (state.isSaving) return
        _uiState.update {
            it.copy(isSaving = true, phase = VideoCapturePhase.SAVING, errorMessage = null)
        }
        scope.launch {
            try {
                repository.storeEvidence(
                    EvidenceStoreRequest(
                        type = EvidenceType.VIDEO,
                        source = EvidenceSource.CAPTURE_VIDEO,
                        title = state.title.ifBlank { "Video" },
                        description = state.description,
                        mimeType = "video/mp4",
                        eventAtEpochMs = recordingStartedAtMs.takeIf { it > 0 }
                            ?: System.currentTimeMillis(),
                        durationMs = state.recordedDurationMs,
                        journalEntryIds = listOfNotNull(journalEntryId),
                        plaintextFile = file
                    )
                )
                file.delete()
                _uiState.update { it.copy(isSaving = false, phase = VideoCapturePhase.SAVED) }
                onSaved()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        phase = VideoCapturePhase.RECORDED,
                        errorMessage = "Could not encrypt and save. " +
                            "The recording is still here — try again or discard it."
                    )
                }
            }
        }
    }

    fun cancel(onCancelled: () -> Unit) {
        _uiState.value.recordedFile?.delete()
        _uiState.update { it.copy(recordedFile = null) }
        onCancelled()
    }

    override fun onCleared() {
        clockJob?.cancel()
        // Never leave a plaintext recording temp behind.
        _uiState.value.recordedFile?.delete()
        super.onCleared()
    }
}

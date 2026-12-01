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

enum class AudioPhase { PERMISSION, READY, RECORDING, PAUSED, RECORDED, SAVING, SAVED, ERROR }

data class AudioRecordUiState(
    val phase: AudioPhase = AudioPhase.PERMISSION,
    val hasMicPermission: Boolean = false,
    val elapsedMs: Long = 0,
    val recordedFile: File? = null,
    val recordedDurationMs: Long? = null,
    val isPlayingPreview: Boolean = false,
    val title: String = "",
    val description: String = "",
    val notice: String? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val isRecording: Boolean get() = phase == AudioPhase.RECORDING
    val isPaused: Boolean get() = phase == AudioPhase.PAUSED
}

/**
 * ViewModel for audio recording. The MediaRecorder lives in the screen; this
 * VM owns permission state, the elapsed clock, pause/resume bookkeeping,
 * preview state and the encrypted commit.
 *
 * No background recording: the recorder is bound to this screen's lifecycle
 * and is released on stop, discard, error or ViewModel cleanup.
 */
class AudioRecordViewModel(
    private val repository: EvidenceRepository,
    private val journalEntryId: String?,
    private val workScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope get() = workScope ?: viewModelScope

    private val _uiState = MutableStateFlow(AudioRecordUiState())
    val uiState: StateFlow<AudioRecordUiState> = _uiState.asStateFlow()

    private var clockJob: Job? = null
    private var startedAtMs: Long = 0L
    private var accumulatedPausedMs: Long = 0L
    private var pauseStartedAtMs: Long = 0L

    fun onPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                hasMicPermission = granted,
                phase = if (granted) AudioPhase.READY else AudioPhase.ERROR,
                errorMessage = if (granted) null else
                    "Microphone permission is needed to record audio."
            )
        }
    }

    fun onRecordingStarted() {
        startedAtMs = System.currentTimeMillis()
        accumulatedPausedMs = 0L
        _uiState.update {
            it.copy(phase = AudioPhase.RECORDING, elapsedMs = 0, notice = null,
                errorMessage = null)
        }
        clockJob?.cancel()
        clockJob = scope.launch {
            while (true) {
                delay(500)
                _uiState.update { s ->
                    if (s.phase == AudioPhase.RECORDING || s.phase == AudioPhase.PAUSED) {
                        val paused = if (s.phase == AudioPhase.PAUSED && pauseStartedAtMs > 0) {
                            System.currentTimeMillis() - pauseStartedAtMs
                        } else 0L
                        s.copy(elapsedMs = System.currentTimeMillis() - startedAtMs -
                            accumulatedPausedMs - paused)
                    } else s
                }
            }
        }
    }

    fun onPaused() {
        pauseStartedAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(phase = AudioPhase.PAUSED) }
    }

    fun onResumed() {
        accumulatedPausedMs += System.currentTimeMillis() - pauseStartedAtMs
        pauseStartedAtMs = 0L
        _uiState.update { it.copy(phase = AudioPhase.RECORDING) }
    }

    /** Called when the user stops; [file] is the finalized recording. */
    fun onRecordingFinished(file: File?, interrupted: Boolean, error: String? = null) {
        clockJob?.cancel()
        val elapsed = _uiState.value.elapsedMs
        _uiState.update {
            it.copy(
                phase = if (file != null) AudioPhase.RECORDED else AudioPhase.READY,
                recordedFile = file,
                recordedDurationMs = elapsed.takeIf { v -> v > 0 },
                elapsedMs = 0,
                isPlayingPreview = false,
                notice = when {
                    interrupted && file != null ->
                        "Recording was interrupted. Review it, then save or discard."
                    interrupted -> "Recording was interrupted."
                    else -> null
                },
                errorMessage = error
            )
        }
    }

    fun setPreviewPlaying(playing: Boolean) =
        _uiState.update { it.copy(isPlayingPreview = playing) }

    fun updateTitle(title: String) = _uiState.update { it.copy(title = title) }
    fun updateDescription(description: String) = _uiState.update { it.copy(description = description) }

    fun retake() {
        _uiState.value.recordedFile?.delete()
        _uiState.update {
            it.copy(
                phase = AudioPhase.READY,
                recordedFile = null,
                recordedDurationMs = null,
                title = "",
                description = "",
                notice = null,
                isPlayingPreview = false
            )
        }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        val file = state.recordedFile ?: return
        if (state.isSaving) return
        _uiState.update {
            it.copy(isSaving = true, phase = AudioPhase.SAVING, errorMessage = null)
        }
        scope.launch {
            try {
                repository.storeEvidence(
                    EvidenceStoreRequest(
                        type = EvidenceType.AUDIO,
                        source = EvidenceSource.RECORD_AUDIO,
                        title = state.title.ifBlank { "Audio recording" },
                        description = state.description,
                        mimeType = "audio/mp4",
                        eventAtEpochMs = startedAtMs.takeIf { it > 0 }
                            ?: System.currentTimeMillis(),
                        durationMs = state.recordedDurationMs,
                        journalEntryIds = listOfNotNull(journalEntryId),
                        plaintextFile = file
                    )
                )
                file.delete()
                _uiState.update { it.copy(isSaving = false, phase = AudioPhase.SAVED) }
                onSaved()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        phase = AudioPhase.RECORDED,
                        errorMessage = "Could not encrypt and save. " +
                            "The recording is still here — try again or discard it."
                    )
                }
            }
        }
    }

    fun cancel(onCancelled: () -> Unit) {
        _uiState.value.recordedFile?.delete()
        _uiState.update { it.copy(recordedFile = null, isPlayingPreview = false) }
        onCancelled()
    }

    override fun onCleared() {
        clockJob?.cancel()
        _uiState.value.recordedFile?.delete()
        super.onCleared()
    }
}

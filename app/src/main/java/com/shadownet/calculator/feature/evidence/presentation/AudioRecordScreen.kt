package com.shadownet.calculator.feature.evidence.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.ERROR
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.PAUSED
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.PERMISSION
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.READY
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.RECORDED
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.RECORDING
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.SAVED
import com.shadownet.calculator.feature.evidence.presentation.AudioPhase.SAVING
import java.io.File

/**
 * Protected audio-recording screen (route `evidence/record/audio`).
 *
 * Explicit start/pause/resume/stop via MediaRecorder to an app-private cache
 * temp file (AAC in MPEG-4 container). No background recording: ON_STOP stops
 * and finalizes; the file is offered for save/discard. Microphone permission is
 * requested only when this screen is used.
 */
@Composable
fun AudioRecordScreen(
    viewModel: AudioRecordViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        AudioRecordContent(
            uiState = uiState,
            viewModel = viewModel,
            onBack = onBack,
            onLock = onLock,
            onSaved = onSaved,
            modifier = modifier
        )
    }
}

@Composable
private fun AudioRecordContent(
    uiState: AudioRecordUiState,
    viewModel: AudioRecordViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onPermissionResult(granted) }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.onPermissionResult(true)
        else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun stopRecorder(interrupted: Boolean = false) {
        val rec = recorder ?: return
        recorder = null
        runCatching { rec.stop() }
        runCatching { rec.release() }
        viewModel.onRecordingFinished(recordingFile, interrupted = interrupted)
        recordingFile = null
    }

    // Never keep recording when backgrounded.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                (uiState.phase == RECORDING || uiState.phase == PAUSED)
            ) {
                stopRecorder(interrupted = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            // Release mic resources if the screen leaves composition mid-recording.
            recorder?.let {
                runCatching { it.stop() }
                runCatching { it.release() }
            }
            recorder = null
        }
    }

    var confirmDiscard by remember { mutableStateOf(false) }
    val isRecordingActive = uiState.phase == RECORDING || uiState.phase == PAUSED
    val hasUnSavedRecording = uiState.phase == RECORDED

    // One guarded back path shared by system back and the toolbar button:
    // recording -> stop+finalize; unsaved take -> confirm discard; else leave.
    val guardedBack: () -> Unit = {
        when {
            isRecordingActive -> stopRecorder(interrupted = true)
            hasUnSavedRecording -> confirmDiscard = true
            else -> onBack()
        }
    }

    // Back while recording stops and finalizes first — the clip is then
    // offered for explicit save/discard rather than abandoned. Back with an
    // unsaved recording asks before discarding.
    BackHandler(enabled = isRecordingActive) { stopRecorder(interrupted = true) }
    BackHandler(enabled = hasUnSavedRecording) { confirmDiscard = true }

    ProtectedScreen(
        title = "Record audio",
        onBack = guardedBack,
        onLock = onLock,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(ShadowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (uiState.phase) {
                PERMISSION -> {
                    Spacer(modifier = Modifier.height(ShadowSpacing.xl))
                    CircularProgressIndicator()
                    Text("Requesting microphone access…")
                }
                READY, RECORDING, PAUSED -> RecordControls(
                    uiState = uiState,
                    onStart = {
                        val dir = File(context.cacheDir, "evidence_capture").apply { mkdirs() }
                        val file = File(dir, "audio-${System.currentTimeMillis()}.m4a")
                        val rec = MediaRecorder().apply {
                            setAudioSource(MediaRecorder.AudioSource.MIC)
                            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                            setAudioSamplingRate(44_100)
                            setAudioEncodingBitRate(96_000)
                            setOutputFile(file.absolutePath)
                            prepare()
                            start()
                        }
                        recorder = rec
                        recordingFile = file
                        viewModel.onRecordingStarted()
                    },
                    onPause = {
                        runCatching { recorder?.pause() }
                        viewModel.onPaused()
                    },
                    onResume = {
                        runCatching { recorder?.resume() }
                        viewModel.onResumed()
                    },
                    onStop = { stopRecorder() }
                )
                RECORDED, SAVING, SAVED, ERROR -> RecordedPane(
                    uiState = uiState,
                    viewModel = viewModel,
                    onSaved = onSaved,
                    onNewRecording = viewModel::retake
                )
            }
        }
    }

    if (confirmDiscard) {
        ShadowConfirmDialog(
            title = "Discard recording?",
            message = "The recording has not been saved to the vault. " +
                "Discarding deletes the temporary file from this device.",
            confirmLabel = "Discard",
            onConfirm = {
                confirmDiscard = false
                viewModel.cancel(onSaved)
            },
            onDismiss = { confirmDiscard = false },
            destructive = true
        )
    }
}

@Composable
private fun RecordControls(
    uiState: AudioRecordUiState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit
) {
    Spacer(modifier = Modifier.height(ShadowSpacing.xl))
    val recording = uiState.isRecording
    val paused = uiState.isPaused

    Text(
        when {
            paused -> "Paused"
            recording -> "Recording"
            else -> "Ready"
        },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = when {
            recording -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        }
    )
    Text(
        formatDurationMs(uiState.elapsedMs),
        style = MaterialTheme.typography.displaySmall,
        modifier = Modifier.semantics {
            contentDescription = "Elapsed recording time " + formatDurationMs(uiState.elapsedMs)
        }
    )
    if (recording || paused) {
        Text(
            "The microphone indicator is visible while recording.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(modifier = Modifier.height(ShadowSpacing.lg))

    Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.lg)) {
        if (!recording && !paused) {
            BigRoundButton(
                icon = Icons.Filled.FiberManualRecord,
                label = "Start recording",
                tint = MaterialTheme.colorScheme.error,
                onClick = onStart
            )
        }
        if (recording) {
            BigRoundButton(
                icon = Icons.Filled.Pause,
                label = "Pause",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onPause
            )
            BigRoundButton(
                icon = Icons.Filled.Stop,
                label = "Stop",
                tint = MaterialTheme.colorScheme.error,
                onClick = onStop
            )
        }
        if (paused) {
            BigRoundButton(
                icon = Icons.Filled.PlayArrow,
                label = "Resume",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onResume
            )
            BigRoundButton(
                icon = Icons.Filled.Stop,
                label = "Stop",
                tint = MaterialTheme.colorScheme.error,
                onClick = onStop
            )
        }
    }
    if (uiState.errorMessage != null) {
        Text(uiState.errorMessage, color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BigRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(72.dp)
                .semantics { contentDescription = label }
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(56.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun RecordedPane(
    uiState: AudioRecordUiState,
    viewModel: AudioRecordViewModel,
    onSaved: () -> Unit,
    onNewRecording: () -> Unit
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(uiState.recordedFile) {
        onDispose {
            player?.let { runCatching { it.stop() }; runCatching { it.release() } }
            player = null
            viewModel.setPreviewPlaying(false)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Review recording", style = MaterialTheme.typography.titleMedium)
        uiState.notice?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            IconButton(
                onClick = {
                    val file = uiState.recordedFile ?: return@IconButton
                    if (uiState.isPlayingPreview) {
                        player?.let { runCatching { it.pause() } }
                        viewModel.setPreviewPlaying(false)
                    } else {
                        if (player == null) {
                            player = MediaPlayer().apply {
                                setDataSource(file.absolutePath)
                                prepare()
                                setOnCompletionListener {
                                    viewModel.setPreviewPlaying(false)
                                }
                            }
                        }
                        player?.start()
                        viewModel.setPreviewPlaying(true)
                    }
                },
                modifier = Modifier
                    .size(64.dp)
                    .semantics {
                        contentDescription =
                            if (uiState.isPlayingPreview) "Pause preview" else "Play preview"
                    }
            ) {
                Icon(
                    if (uiState.isPlayingPreview) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp)
                )
            }
            Text(
                formatDurationMs(uiState.recordedDurationMs),
                style = MaterialTheme.typography.titleMedium
            )
        }

        ShadowTextField(
            value = uiState.title,
            onValueChange = viewModel::updateTitle,
            label = "Title (optional)",
            modifier = Modifier.fillMaxWidth()
        )
        ShadowTextField(
            value = uiState.description,
            onValueChange = viewModel::updateDescription,
            label = "Description (optional)",
            singleLine = false,
            modifier = Modifier.fillMaxWidth()
        )
        uiState.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
            ShadowButton(
                text = "Record again",
                onClick = onNewRecording,
                variant = ShadowButtonVariant.SECONDARY,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
            ShadowButton(
                text = if (uiState.isSaving) "Saving…" else "Save to vault",
                onClick = { viewModel.save(onSaved) },
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f)
            )
        }
        ShadowButton(
            text = "Discard recording",
            onClick = { viewModel.cancel(onSaved) },
            variant = ShadowButtonVariant.TEXT,
            enabled = !uiState.isSaving
        )
    }
}

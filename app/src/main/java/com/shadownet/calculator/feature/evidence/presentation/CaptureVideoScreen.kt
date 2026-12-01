package com.shadownet.calculator.feature.evidence.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.PendingRecording
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FiberManualRecord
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
import androidx.compose.ui.viewinterop.AndroidView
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
import com.shadownet.calculator.feature.evidence.presentation.VideoCapturePhase.CAMERA
import com.shadownet.calculator.feature.evidence.presentation.VideoCapturePhase.PERMISSION
import com.shadownet.calculator.feature.evidence.presentation.VideoCapturePhase.RECORDED
import com.shadownet.calculator.feature.evidence.presentation.VideoCapturePhase.RECORDING
import com.shadownet.calculator.feature.evidence.presentation.VideoCapturePhase.SAVING
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Protected video-recording screen (route `evidence/capture/video`).
 *
 * CameraX VideoCapture with a visible recording indicator, elapsed timer and
 * explicit start/stop. RECORD_AUDIO is requested separately on the first
 * record attempt; if declined, CameraX records video without audio. The app
 * never records in the background: ON_STOP finalizes the active recording and
 * the file is offered for explicit save/discard.
 */
@Composable
fun CaptureVideoScreen(
    viewModel: CaptureVideoViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        CaptureVideoContent(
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
private fun CaptureVideoContent(
    uiState: CaptureVideoUiState,
    viewModel: CaptureVideoViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onCameraPermissionResult(granted) }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.onCameraPermissionResult(true)
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    var confirmDiscard by remember { mutableStateOf(false) }
    val hasUnSavedRecording = uiState.phase == RECORDED

    // The preview pane publishes its "stop active recording" action so the
    // toolbar back button can take the same path as system back (SNET-07.2).
    var stopActiveRecording by remember { mutableStateOf<(() -> Unit)?>(null) }

    // One guarded back path shared by system back and the toolbar button:
    // recording -> stop+finalize; unsaved take -> confirm discard; else leave.
    val guardedBack: () -> Unit = {
        when {
            hasUnSavedRecording -> confirmDiscard = true
            stopActiveRecording != null -> stopActiveRecording?.invoke()
            else -> onBack()
        }
    }

    // Back with an unsaved recording asks before discarding.
    BackHandler(enabled = hasUnSavedRecording) { confirmDiscard = true }

    ProtectedScreen(
        title = "Record video",
        onBack = guardedBack,
        onLock = onLock,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(ShadowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            when (uiState.phase) {
                PERMISSION -> MessagePane("Requesting camera access…")
                CAMERA, RECORDING -> VideoPreviewPane(
                    viewModel = viewModel,
                    frontCamera = uiState.frontCamera,
                    onStopActionChanged = { stopActiveRecording = it },
                    modifier = Modifier.weight(1f)
                )
                RECORDED, SAVING -> RecordedPane(
                    uiState = uiState,
                    viewModel = viewModel,
                    onSaved = onSaved
                )
                else -> MessagePane(uiState.errorMessage ?: "Done")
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
private fun MessagePane(text: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(ShadowSpacing.md))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun RecordingIndicator(elapsedMs: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm),
        modifier = Modifier.semantics {
            contentDescription = "Recording in progress, " +
                formatDurationMs(elapsedMs) + " elapsed"
        }
    ) {
        Icon(
            Icons.Filled.FiberManualRecord,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error
        )
        Text(
            "REC ${formatDurationMs(elapsedMs)}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun VideoPreviewPane(
    viewModel: CaptureVideoViewModel,
    frontCamera: Boolean,
    onStopActionChanged: ((() -> Unit)?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var micPrompted by remember { mutableStateOf(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    // Never continue recording in the background: finalize on ON_STOP.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                activeRecording?.let { rec ->
                    activeRecording = null
                    runCatching { rec.stop() }
                    viewModel.onRecordingFinished(null, interrupted = true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
        // Whether granted or denied, start the recording; CameraX includes
        // audio only when the permission is held.
        startRecording(videoCapture, context, executor, hasMicPermission(), viewModel,
            onRecording = { activeRecording = it })
    }

    fun startRecordingNow() {
        if (hasMicPermission() || micPrompted) {
            startRecording(videoCapture, context, executor, hasMicPermission(), viewModel,
                onRecording = { activeRecording = it })
        } else {
            micPrompted = true
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopRecording() {
        activeRecording?.let {
            activeRecording = null
            runCatching { it.stop() }
            // The VideoRecordEvent.Finalize callback reports the file.
        }
    }

    // Back while recording stops and finalizes first — the clip is then
    // offered for explicit save/discard rather than abandoned. The same
    // action is published so the toolbar back button behaves identically.
    BackHandler(enabled = uiState.isRecording) { stopRecording() }
    DisposableEffect(uiState.isRecording) {
        onStopActionChanged(if (uiState.isRecording) ({ stopRecording() }) else null)
        onDispose { onStopActionChanged(null) }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        AndroidView(
            factory = { PreviewView(it).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } },
            modifier = Modifier.fillMaxSize(),
            update = { previewView ->
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    runCatching {
                        val provider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(
                                QualitySelector.from(
                                    Quality.HD,
                                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                                )
                            )
                            .build()
                        val capture = VideoCapture.withOutput(recorder)
                        videoCapture = capture
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            if (frontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                            else CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                        viewModel.cameraReady()
                    }.onFailure {
                        cameraError = "Camera unavailable. Try again later."
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(ShadowSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            cameraError?.let {
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
            val recording = uiState.isRecording
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.toggleCamera() },
                    enabled = activeRecording == null,
                    modifier = Modifier.semantics { contentDescription = "Switch camera" }
                ) {
                    Icon(Icons.Filled.Cameraswitch, contentDescription = null)
                }
                IconButton(
                    onClick = { if (recording) stopRecording() else startRecordingNow() },
                    modifier = Modifier
                        .size(72.dp)
                        .semantics {
                            contentDescription =
                                if (recording) "Stop recording" else "Start recording"
                        }
                ) {
                    Icon(
                        if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        tint = if (recording) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                }
                Spacer(modifier = Modifier.size(48.dp))
            }
            if (recording) {
                RecordingIndicator(elapsedMs = uiState.recordingElapsedMs)
                Text(
                    "Recording — the camera indicator is visible. Tap stop when done.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Tap record to start. Nothing records until you do.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun startRecording(
    videoCapture: VideoCapture<Recorder>?,
    context: android.content.Context,
    executor: ExecutorService,
    withAudio: Boolean,
    viewModel: CaptureVideoViewModel,
    onRecording: (Recording) -> Unit
) {
    val capture = videoCapture ?: return
    if (viewModel.uiState.value.isRecording) return
    val dir = File(context.cacheDir, "evidence_capture").apply { mkdirs() }
    val target = File(dir, "video-${System.currentTimeMillis()}.mp4")
    var pending: PendingRecording = capture.output.prepareRecording(
        context,
        FileOutputOptions.Builder(target).build()
    )
    if (withAudio &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    ) {
        pending = runCatching { pending.withAudioEnabled() }.getOrDefault(pending)
    }
    val recording = pending.start(executor) { event ->
        when (event) {
            is VideoRecordEvent.Start -> viewModel.onRecordingStarted()
            is VideoRecordEvent.Finalize -> {
                // OutputResults only exposes a content Uri in CameraX 1.4;
                // we always record to a known cache file, so use it directly.
                val file = target.takeIf { it.exists() && it.length() > 0 }
                if (event.hasError() || file == null) {
                    target.delete()
                    viewModel.onRecordingFinished(
                        null, interrupted = false,
                        error = "Recording failed (${event.error})."
                    )
                } else {
                    viewModel.onRecordingFinished(file, interrupted = false)
                }
            }
            else -> Unit
        }
    }
    onRecording(recording)
}

@Composable
private fun RecordedPane(
    uiState: CaptureVideoUiState,
    viewModel: CaptureVideoViewModel,
    onSaved: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
    ) {
        Text("Review recording", style = MaterialTheme.typography.titleMedium)
        uiState.notice?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "Stored temporarily on this device — not yet encrypted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
                text = "Retake",
                onClick = viewModel::retake,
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

package com.shadownet.calculator.feature.evidence.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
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
import com.shadownet.calculator.feature.evidence.presentation.CapturePhase.CAMERA
import com.shadownet.calculator.feature.evidence.presentation.CapturePhase.CAPTURED
import com.shadownet.calculator.feature.evidence.presentation.CapturePhase.PERMISSION
import com.shadownet.calculator.feature.evidence.presentation.CapturePhase.SAVING
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Protected photo-capture screen (route `evidence/capture/photo`).
 *
 * CameraX preview + ImageCapture. Permission is requested only when this screen
 * is opened. Captures land in an app-private cache temp file, are previewed,
 * then encrypted into the vault on explicit Save. Nothing is written to
 * MediaStore or the public gallery.
 */
@Composable
fun CapturePhotoScreen(
    viewModel: CapturePhotoViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        CapturePhotoContent(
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
private fun CapturePhotoContent(
    uiState: CapturePhotoUiState,
    viewModel: CapturePhotoViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onPermissionResult(granted) }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.onPermissionResult(true)
        } else if (uiState.phase == PERMISSION) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var confirmDiscard by remember { mutableStateOf(false) }
    val hasUnSavedCapture = uiState.phase == CAPTURED

    // Both navigation paths share one guard: system back AND the toolbar back
    // button ask before discarding an unsaved capture; every other phase
    // leaves normally (camera release is handled by unbinding).
    val guardedBack: () -> Unit = {
        if (hasUnSavedCapture) confirmDiscard = true else onBack()
    }
    BackHandler(enabled = hasUnSavedCapture) { confirmDiscard = true }

    ProtectedScreen(
        title = "Take photo",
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
                PERMISSION -> CenterMessage(
                    "Requesting camera access…",
                    "The camera is only used while this screen is open."
                )
                CAMERA -> CameraPreviewPane(
                    viewModel = viewModel,
                    frontCamera = uiState.frontCamera,
                    flashEnabled = uiState.flashEnabled,
                    modifier = Modifier.weight(1f)
                )
                CAPTURED, SAVING -> CapturedPreviewPane(
                    uiState = uiState,
                    viewModel = viewModel,
                    onSaved = onSaved
                )
                CapturePhase.SAVED, CapturePhase.ERROR -> CenterMessage(
                    uiState.errorMessage ?: "Done",
                    ""
                )
            }
        }
    }

    if (confirmDiscard) {
        ShadowConfirmDialog(
            title = "Discard photo?",
            message = "The captured photo has not been saved to the vault. " +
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
private fun CenterMessage(title: String, supporting: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(ShadowSpacing.md))
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (supporting.isNotBlank()) {
            Text(
                supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CameraPreviewPane(
    viewModel: CapturePhotoViewModel,
    frontCamera: Boolean,
    flashEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    LaunchedEffect(imageCapture, flashEnabled) {
        imageCapture?.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { previewView ->
                val providerFuture = ProcessCameraProvider.getInstance(context)
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build()
                    imageCapture = capture
                    val selector = if (frontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    runCatching {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                        viewModel.cameraReady()
                    }.onFailure {
                        captureError = "Camera unavailable. Try again or import a photo."
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        )

        // Visible capture controls overlay.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(ShadowSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            captureError?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.toggleCamera() },
                    modifier = Modifier.semantics { contentDescription = "Switch camera" }
                ) {
                    Icon(Icons.Filled.Cameraswitch, contentDescription = null)
                }
                CaptureButton(
                    contentDescription = "Take photo",
                    onClick = {
                        val capture = imageCapture ?: return@CaptureButton
                        val dir = File(context.cacheDir, "evidence_capture").apply { mkdirs() }
                        val target = File(dir, "photo-${System.currentTimeMillis()}.jpg")
                        val options = ImageCapture.OutputFileOptions.Builder(target).build()
                        capture.takePicture(
                            options,
                            executor,
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                    viewModel.onPhotoCaptured(target)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    target.delete()
                                    captureError = "Capture failed. Please try again."
                                }
                            }
                        )
                    }
                )
                IconButton(
                    onClick = { viewModel.toggleFlash() },
                    modifier = Modifier.semantics {
                        contentDescription = if (flashEnabled) "Flash on" else "Flash off"
                    }
                ) {
                    Icon(
                        if (flashEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = null
                    )
                }
            }
            Text(
                "Camera is on. Only this screen can see it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CaptureButton(contentDescription: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(72.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Icon(
            Icons.Filled.PhotoCamera,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
    }
}

@Composable
private fun CapturedPreviewPane(
    uiState: CapturePhotoUiState,
    viewModel: CapturePhotoViewModel,
    onSaved: () -> Unit
) {
    val file = uiState.capturedFile
    val bitmap = remember(file) {
        file?.let {
            BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
    ) {
        Text(
            "Review photo",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = "Captured photo preview",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
                contentScale = ContentScale.Fit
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
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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
            text = "Discard photo",
            onClick = { viewModel.cancel(onSaved) },
            variant = ShadowButtonVariant.TEXT,
            enabled = !uiState.isSaving
        )
    }
}

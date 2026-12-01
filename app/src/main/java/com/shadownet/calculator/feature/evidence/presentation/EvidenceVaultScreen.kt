package com.shadownet.calculator.feature.evidence.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ShadowStatusTone
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.data.MediaProbe
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.IntegrityState
import kotlinx.coroutines.launch

/**
 * Evidence Vault (route `ShadowNetRoutes.EVIDENCE`).
 *
 * All capture is explicit and user-initiated; nothing records or uploads in the
 * background. Imports go through the system photo picker / document picker —
 * no broad storage permission is requested and no URI permission is retained.
 */
@Composable
fun EvidenceVaultScreen(
    viewModel: EvidenceVaultViewModel,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onOpenEvidence: (String) -> Unit,
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onRecordAudio: () -> Unit,
    /**
     * SNET-07.1: when true, the document import picker opens once on entry.
     * Used by the workspace "Import files" action so capture/import is a
     * first-class workspace function rather than a vault-only control.
     */
    autoImportFiles: Boolean = false,
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        EvidenceVaultContent(
            uiState = uiState,
            onBack = onBack,
            onLock = onLock,
            onOpenEvidence = onOpenEvidence,
            onCapturePhoto = onCapturePhoto,
            onCaptureVideo = onCaptureVideo,
            onRecordAudio = onRecordAudio,
            autoImportFiles = autoImportFiles,
            onQueryChange = viewModel::setQuery,
            onTypeFilter = viewModel::setTypeFilter,
            onToggleSort = viewModel::toggleSort,
            onDismissNotice = viewModel::dismissNotice,
            onImportUris = { uris ->
                uris.forEach { uri ->
                    scope.launch {
                        importUri(context, uri) { req -> viewModel.commitEvidence(req) }
                    }
                }
            },
            modifier = modifier
        )
    }
}

@Composable
private fun EvidenceVaultContent(
    uiState: EvidenceVaultUiState,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onOpenEvidence: (String) -> Unit,
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onRecordAudio: () -> Unit,
    autoImportFiles: Boolean = false,
    onQueryChange: (String) -> Unit,
    onTypeFilter: (EvidenceType?) -> Unit,
    onToggleSort: () -> Unit,
    onDismissNotice: () -> Unit,
    onImportUris: (List<Uri>) -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris -> if (uris.isNotEmpty()) onImportUris(uris) }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportUris(listOf(uri)) }

    // Workspace "Import files" entry point: open the file picker once.
    // rememberSaveable survives configuration changes so rotation does not
    // re-launch the picker.
    var autoImportLaunched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoImportFiles) {
        if (autoImportFiles && !autoImportLaunched) {
            autoImportLaunched = true
            documentPicker.launch(
                arrayOf(
                    "image/*",
                    "video/*",
                    "audio/*",
                    "application/pdf",
                    "text/plain",
                    "application/msword",
                    "application/vnd.openxmlformats-officedocument.*"
                )
            )
        }
    }

    ProtectedScreen(
        title = "Evidence Vault",
        onBack = onBack,
        onLock = onLock,
        paneTitle = "Evidence vault",
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = ShadowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            Spacer(modifier = Modifier.height(ShadowSpacing.xs))

            PrivacyNoteCard()

            CaptureActionsCard(
                isCommitting = uiState.isCommitting,
                onCapturePhoto = onCapturePhoto,
                onCaptureVideo = onCaptureVideo,
                onRecordAudio = onRecordAudio,
                onImportMedia = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageAndVideo
                        )
                    )
                },
                onImportDocuments = {
                    documentPicker.launch(
                        arrayOf(
                            "audio/*",
                            "application/pdf",
                            "text/plain",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.*"
                        )
                    )
                }
            )

            StorageSummaryCard(uiState = uiState)

            if (uiState.noticeMessage != null) {
                ShadowCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.noticeMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        ShadowButton(
                            text = "Dismiss",
                            onClick = onDismissNotice,
                            variant = ShadowButtonVariant.TEXT
                        )
                    }
                }
            }

            if (uiState.errorMessage != null) {
                ShadowErrorState(message = uiState.errorMessage)
            }

            InventorySection(
                uiState = uiState,
                onQueryChange = onQueryChange,
                onTypeFilter = onTypeFilter,
                onToggleSort = onToggleSort,
                onOpenEvidence = onOpenEvidence
            )

            Spacer(modifier = Modifier.height(ShadowSpacing.md))
        }
    }
}

@Composable
private fun PrivacyNoteCard() {
    ShadowCard {
        Text(
            text = "Encrypted on this device",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        Text(
            text = "Everything in this vault is encrypted with AES-256 before it is " +
                "stored and never appears in your gallery, downloads or backups. " +
                "Nothing is uploaded or shared automatically. Exporting a file " +
                "removes that protection — Shadow Net cannot guarantee secrecy " +
                "on a compromised device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CaptureActionsCard(
    isCommitting: Boolean,
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onRecordAudio: () -> Unit,
    onImportMedia: () -> Unit,
    onImportDocuments: () -> Unit
) {
    ShadowCard {
        ShadowSectionHeader(
            title = "Add evidence",
            supportingText = "Every action is something you choose to do."
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
        ) {
            CaptureAction(
                icon = Icons.Filled.AddPhotoAlternate,
                label = "Photo",
                onClick = onCapturePhoto,
                modifier = Modifier.weight(1f)
            )
            CaptureAction(
                icon = Icons.Filled.Videocam,
                label = "Video",
                onClick = onCaptureVideo,
                modifier = Modifier.weight(1f)
            )
            CaptureAction(
                icon = Icons.Filled.Audiotrack,
                label = "Audio",
                onClick = onRecordAudio,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
        ) {
            CaptureAction(
                icon = Icons.Filled.Image,
                label = "Import media",
                onClick = onImportMedia,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f)
            )
            CaptureAction(
                icon = Icons.Filled.FolderOpen,
                label = "Import files",
                onClick = onImportDocuments,
                enabled = !isCommitting,
                modifier = Modifier.weight(1f)
            )
        }
        if (isCommitting) {
            Spacer(modifier = Modifier.height(ShadowSpacing.xs))
            Text(
                text = "Encrypting and saving…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CaptureAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Icon(imageVector = icon, contentDescription = null)
        Spacer(modifier = Modifier.width(ShadowSpacing.xs))
        Text(label, maxLines = 1)
    }
}

@Composable
private fun StorageSummaryCard(uiState: EvidenceVaultUiState) {
    val usage = uiState.usage
    ShadowCard {
        ShadowSectionHeader(title = "Storage")
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${usage.itemCount} item${if (usage.itemCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatBytes(usage.encryptedBytes),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = "Encrypted size includes authentication data. " +
                formatBytes(usage.freeBytes) + " free on device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (usage.freeBytes in 1 until 200L * 1024 * 1024) {
            Spacer(modifier = Modifier.height(ShadowSpacing.xs))
            Text(
                text = "Device storage is low. Imports and recordings may fail until space is freed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun InventorySection(
    uiState: EvidenceVaultUiState,
    onQueryChange: (String) -> Unit,
    onTypeFilter: (EvidenceType?) -> Unit,
    onToggleSort: () -> Unit,
    onOpenEvidence: (String) -> Unit
) {
    Column {
        ShadowSectionHeader(title = "Vault contents")
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        ShadowTextField(
            value = uiState.query,
            onValueChange = onQueryChange,
            label = "Search evidence",
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = uiState.typeFilter == null,
                onClick = { onTypeFilter(null) },
                label = { Text("All") }
            )
            EvidenceType.entries.forEach { type ->
                FilterChip(
                    selected = uiState.typeFilter == type,
                    onClick = { onTypeFilter(if (uiState.typeFilter == type) null else type) },
                    label = { Text(typeLabel(type)) }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            ShadowButton(
                text = if (uiState.sort == EvidenceSort.NEWEST_FIRST) "Newest" else "Oldest",
                onClick = onToggleSort,
                variant = ShadowButtonVariant.TEXT
            )
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))

        when {
            uiState.isLoading -> ShadowLoadingState(message = "Loading vault")
            uiState.items.isEmpty() -> EmptyVaultCard()
            uiState.filteredItems.isEmpty() -> ShadowCard {
                Text(
                    text = "No evidence matches your search or filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> ShadowCard {
                uiState.filteredItems.forEach { item ->
                    EvidenceRow(item = item, onClick = { onOpenEvidence(item.id) })
                }
            }
        }
    }
}

private fun typeLabel(type: EvidenceType): String = when (type) {
    EvidenceType.PHOTO -> "Photos"
    EvidenceType.VIDEO -> "Videos"
    EvidenceType.AUDIO -> "Audio"
    EvidenceType.DOCUMENT -> "Files"
}

@Composable
private fun EmptyVaultCard() {
    ShadowCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = ShadowSpacing.sm)
            )
            Text(
                text = "Your vault is empty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.xs))
            Text(
                text = "Capture a photo, video or audio recording, or import files " +
                    "you already have. Everything is encrypted before it is saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Imports one content Uri: probes real characteristics, opens a one-shot
 * stream (no persisted permission), and commits through the repository.
 * The original file is never modified or deleted.
 */
private suspend fun importUri(
    context: android.content.Context,
    uri: Uri,
    commit: (EvidenceStoreRequest) -> Unit
) {
    val resolver = context.contentResolver
    val probed = MediaProbe.probe(context, uri)
    val stream = resolver.openInputStream(uri) ?: return
    val request = EvidenceStoreRequest(
        type = probed.type,
        source = EvidenceSource.IMPORT,
        title = probed.displayName?.substringBeforeLast('.') ?: probed.displayName
            ?: "Imported ${typeLabel(probed.type).lowercase()}",
        description = "Imported from device storage. The original file may still " +
            "exist outside Shadow Net and is not protected by vault encryption.",
        originalFileName = probed.displayName,
        mimeType = probed.mimeType,
        eventAtEpochMs = System.currentTimeMillis(),
        sourceTimestampEpochMs = probed.sourceTimestampEpochMs,
        durationMs = probed.durationMs,
        widthPx = probed.widthPx,
        heightPx = probed.heightPx,
        inputStream = stream
    )
    commit(request)
}

// --- Previews ---

private fun previewItem() = EvidenceItem(
    id = "preview",
    type = EvidenceType.PHOTO,
    source = EvidenceSource.CAPTURE_PHOTO,
    title = "Example photo",
    mimeType = "image/jpeg",
    eventAtEpochMs = System.currentTimeMillis(),
    sizeBytes = 2_400_000,
    encryptedSizeBytes = 2_401_100,
    contentSha256Hex = "00",
    integrity = IntegrityState.UNVERIFIED
)

@Preview(name = "Vault — populated", showBackground = true)
@Composable
private fun VaultPopulatedPreview() {
    ShadowNetTheme(themeMode = ThemeMode.LIGHT) {
        EvidenceVaultContent(
            uiState = EvidenceVaultUiState(
                isLoading = false,
                items = listOf(previewItem()),
                usage = com.shadownet.calculator.feature.evidence.domain.EvidenceUsage(
                    itemCount = 1, encryptedBytes = 2_401_100, freeBytes = 5L * 1024 * 1024 * 1024
                )
            ),
            onBack = {}, onLock = {}, onOpenEvidence = {},
            onCapturePhoto = {}, onCaptureVideo = {}, onRecordAudio = {},
            onQueryChange = {}, onTypeFilter = {}, onToggleSort = {},
            onDismissNotice = {}, onImportUris = {}
        )
    }
}

@Preview(name = "Vault — empty (dark)", showBackground = true)
@Composable
private fun VaultEmptyPreview() {
    ShadowNetTheme(themeMode = ThemeMode.DARK) {
        EvidenceVaultContent(
            uiState = EvidenceVaultUiState(isLoading = false),
            onBack = {}, onLock = {}, onOpenEvidence = {},
            onCapturePhoto = {}, onCaptureVideo = {}, onRecordAudio = {},
            onQueryChange = {}, onTypeFilter = {}, onToggleSort = {},
            onDismissNotice = {}, onImportUris = {}
        )
    }
}

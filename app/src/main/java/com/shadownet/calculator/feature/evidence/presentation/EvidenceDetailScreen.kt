package com.shadownet.calculator.feature.evidence.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowStatusChip
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.components.ShadowTopBar
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.evidence.data.EvidenceRepository
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.journal.data.IncidentJournalRepository
import kotlinx.coroutines.launch

/**
 * Evidence detail screen (route `evidence/detail?evidenceId=`).
 *
 * Shows encrypted-vault metadata, integrity status, journal associations and
 * all item actions. Preview/playback open protected viewers that decrypt to
 * short-lived app-private temp files only.
 */
@Composable
fun EvidenceDetailScreen(
    viewModel: EvidenceDetailViewModel,
    repository: EvidenceRepository,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        EvidenceDetailContent(
            uiState = uiState,
            viewModel = viewModel,
            repository = repository,
            onBack = onBack,
            onLock = onLock,
            onDeleted = onDeleted,
            modifier = modifier
        )
    }
}

@Composable
private fun EvidenceDetailContent(
    uiState: EvidenceDetailUiState,
    viewModel: EvidenceDetailViewModel,
    repository: EvidenceRepository,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var playbackItem by remember { mutableStateOf<EvidenceItem?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val item = uiState.item ?: return@launch
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    viewModel.exportTo(out)
                }
            }
        }
    }

    // Prefill edit fields when the dialog opens.
    LaunchedEffect(uiState.showEditDialog, uiState.item?.id) {
        if (uiState.showEditDialog) {
            editTitle = uiState.item?.title ?: ""
            editDescription = uiState.item?.description ?: ""
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = "Evidence details" },
        topBar = {
            ShadowTopBar(title = "Evidence", onBack = onBack, onLock = onLock)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        when {
            uiState.isLoading -> ShadowLoadingState(
                message = "Loading evidence",
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
            uiState.item == null -> ShadowErrorState(
                message = uiState.errorMessage ?: "Evidence not found.",
                onRetry = onBack,
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
            else -> {
                val item = uiState.item
                Column(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
                ) {
                    Spacer(modifier = Modifier.height(ShadowSpacing.xs))

                    DetailsCard(item = item)
                    IntegrityCard(item = item, isBusy = uiState.isBusy,
                        onVerify = viewModel::verifyIntegrity)
                    JournalCard(
                        uiState = uiState,
                        onAttach = { viewModel.setShowAttachDialog(true) },
                        onToggle = viewModel::toggleJournalAssociation
                    )
                    ActionsCard(
                        item = item,
                        onPreview = { playbackItem = item },
                        onEdit = { viewModel.setShowEditDialog(true) },
                        onExport = { viewModel.setShowExportWarning(true) },
                        onDelete = { viewModel.setShowDeleteConfirm(true) }
                    )

                    uiState.notice?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    uiState.errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(ShadowSpacing.md))
                }
            }
        }
    }

    // --- Dialogs ---

    if (uiState.showEditDialog && uiState.item != null) {
        ShadowCardDialog(
            title = "Edit details",
            onDismiss = { viewModel.setShowEditDialog(false) }
        ) {
            ShadowTextField(
                value = editTitle,
                onValueChange = { editTitle = it },
                label = "Title",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.sm))
            ShadowTextField(
                value = editDescription,
                onValueChange = { editDescription = it },
                label = "Description",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(ShadowSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
                ShadowButton(
                    text = "Cancel",
                    onClick = { viewModel.setShowEditDialog(false) },
                    variant = ShadowButtonVariant.SECONDARY,
                    modifier = Modifier.weight(1f)
                )
                ShadowButton(
                    text = "Save",
                    onClick = {
                        viewModel.saveDetails(editTitle, editDescription)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (uiState.showAttachDialog) {
        ShadowCardDialog(
            title = "Attach to journal",
            onDismiss = { viewModel.setShowAttachDialog(false) }
        ) {
            val item = uiState.item
            if (uiState.journalEntries.isEmpty()) {
                Text(
                    "No journal entries yet. Create one in the Incident Journal first.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                uiState.journalEntries.forEach { entry ->
                    val attached = item?.journalEntryIds?.contains(entry.id) == true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = attached,
                            onCheckedChange = { viewModel.toggleJournalAssociation(entry.id) }
                        )
                        Text(
                            entry.title.ifBlank { "Untitled entry" },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(ShadowSpacing.md))
            ShadowButton(
                text = "Done",
                onClick = { viewModel.setShowAttachDialog(false) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (uiState.showExportWarning) {
        ShadowConfirmDialog(
            title = "Export evidence?",
            message = "The exported file will be decrypted and will NO LONGER be " +
                "protected by Shadow Net's encryption. It may be visible to other " +
                "apps once saved. Nothing is sent anywhere automatically.",
            confirmLabel = "Choose destination",
            onConfirm = {
                viewModel.setShowExportWarning(false)
                uiState.item?.let { item ->
                    exportLauncher.launch(
                        item.originalFileName ?: "evidence-${item.id.take(8)}"
                    )
                }
            },
            onDismiss = { viewModel.setShowExportWarning(false) }
        )
    }

    if (uiState.showDeleteConfirm && uiState.item != null) {
        val associationCount = uiState.item.journalEntryIds.size
        ShadowConfirmDialog(
            title = "Delete evidence?",
            message = "This permanently deletes the encrypted file and its metadata " +
                "from this device. " +
                if (associationCount > 0) {
                    "It is attached to $associationCount journal " +
                        "entr${if (associationCount == 1) "y" else "ies"}; those entries " +
                        "will no longer show this attachment. "
                } else "" +
                "This cannot be undone. (Deletion removes the app's copy; it does " +
                "not guarantee forensic erasure from device storage.)",
            confirmLabel = "Delete",
            onConfirm = { viewModel.deleteEvidence(onDeleted) },
            onDismiss = { viewModel.setShowDeleteConfirm(false) },
            destructive = true
        )
    }

    // --- Protected playback overlay ---
    playbackItem?.let { item ->
        EvidencePlaybackHost(
            item = item,
            repository = repository,
            onClose = { playbackItem = null },
            onExportInstead = {
                playbackItem = null
                viewModel.setShowExportWarning(true)
            }
        )
    }
}

@Composable
private fun DetailsCard(item: EvidenceItem) {
    ShadowCard {
        Text(
            item.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        if (item.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(ShadowSpacing.xs))
            Text(
                item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        DetailRow("Type", typeLabel(item.type))
        DetailRow("Source", evidenceSourceLabel(item.source))
        DetailRow("Date", formatTimestamp(item.eventAtEpochMs))
        item.sourceTimestampEpochMs?.let {
            DetailRow("Source timestamp", formatTimestamp(it))
        }
        DetailRow("Size", formatBytes(item.sizeBytes))
        item.durationMs?.let { DetailRow("Duration", formatDurationMs(it)) }
        item.widthPx?.let { w ->
            item.heightPx?.let { h -> DetailRow("Dimensions", "${w}×${h}") }
        }
        item.originalFileName?.let { DetailRow("Original file", it) }
        DetailRow("Format", "Encrypted container v${item.formatVersion}")
    }
}

@Composable
private fun IntegrityCard(item: EvidenceItem, isBusy: Boolean, onVerify: () -> Unit) {
    ShadowCard {
        ShadowSectionHeader(title = "Integrity")
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
        ) {
            ShadowStatusChip(label = item.integrity.label, tone = integrityChipTone(item.integrity))
            Spacer(modifier = Modifier.weight(1f))
            ShadowButton(
                text = if (isBusy) "Verifying…" else "Verify",
                onClick = onVerify,
                variant = ShadowButtonVariant.SECONDARY,
                enabled = !isBusy
            )
        }
        Text(
            "Verification checks the stored fingerprint against the encrypted " +
                "content. It confirms consistency, not that the recording is " +
                "legally authentic.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun JournalCard(
    uiState: EvidenceDetailUiState,
    onAttach: () -> Unit,
    onToggle: (String) -> Unit
) {
    val item = uiState.item ?: return
    val linked = uiState.journalEntries.filter { it.id in item.journalEntryIds }
    ShadowCard {
        ShadowSectionHeader(
            title = "Journal attachments",
            supportingText = "${linked.size} linked entr${if (linked.size == 1) "y" else "ies"}"
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        if (linked.isEmpty()) {
            Text(
                "Not attached to any journal entry.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            linked.forEach { entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        entry.title.ifBlank { "Untitled entry" },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    ShadowButton(
                        text = "Detach",
                        onClick = { onToggle(entry.id) },
                        variant = ShadowButtonVariant.TEXT
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        ShadowButton(
            text = "Attach to journal…",
            onClick = onAttach,
            variant = ShadowButtonVariant.SECONDARY
        )
    }
}

@Composable
private fun ActionsCard(
    item: EvidenceItem,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    ShadowCard {
        ShadowSectionHeader(title = "Actions")
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        ShadowButton(
            text = when (item.type) {
                EvidenceType.PHOTO -> "View photo"
                EvidenceType.VIDEO -> "Play video"
                EvidenceType.AUDIO -> "Play audio"
                EvidenceType.DOCUMENT -> "Preview / open"
            },
            onClick = onPreview,
            variant = ShadowButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        ShadowButton(
            text = "Rename / edit description",
            onClick = onEdit,
            variant = ShadowButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        ShadowButton(
            text = "Export (removes encryption)",
            onClick = onExport,
            variant = ShadowButtonVariant.SECONDARY,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        ShadowButton(
            text = "Delete evidence",
            onClick = onDelete,
            variant = ShadowButtonVariant.DANGER,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun typeLabel(type: EvidenceType): String = when (type) {
    EvidenceType.PHOTO -> "Photo"
    EvidenceType.VIDEO -> "Video"
    EvidenceType.AUDIO -> "Audio"
    EvidenceType.DOCUMENT -> "Document"
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Simple dialog surface matching the app's card styling. */
@Composable
private fun ShadowCardDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Column { content() } },
        confirmButton = {},
        dismissButton = {
            ShadowButton(text = "Close", onClick = onDismiss,
                variant = ShadowButtonVariant.TEXT)
        }
    )
}

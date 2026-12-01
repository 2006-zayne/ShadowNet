package com.shadownet.calculator.feature.journal.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Checkbox
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.evidence.data.EvidenceStoreRequest
import com.shadownet.calculator.feature.evidence.data.MediaProbe
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import java.util.Calendar
import kotlinx.coroutines.launch

/**
 * Create/edit entry screen. `entryId == null` in the ViewModel means create mode.
 *
 * @param viewModel editor state owner; created via [EntryEditorViewModel.factory].
 * @param onSaved called once after a successful save (navigate back to detail/list)
 * @param onCancel abandon editing and return to the previous destination
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorScreen(
    viewModel: EntryEditorViewModel,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    onLock: (() -> Unit)? = null,
    /** SNET-07: navigate to capture flows; the entry ID is passed as a route arg. */
    onCapturePhoto: (String) -> Unit = {},
    onCaptureVideo: (String) -> Unit = {},
    onRecordAudio: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val themeMode = LocalThemeMode.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importNotice by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && uiState.entryId != null) {
            scope.launch {
                val probed = MediaProbe.probe(context, uri)
                val stream = context.contentResolver.openInputStream(uri)
                if (stream == null) {
                    importNotice = "Could not read the selected file."
                    return@launch
                }
                viewModel.importEvidence(
                    EvidenceStoreRequest(
                        type = probed.type,
                        source = EvidenceSource.IMPORT,
                        title = probed.displayName?.substringBeforeLast('.')
                            ?: probed.displayName ?: "Imported file",
                        description = "Imported from device storage. The original file " +
                            "may still exist outside Shadow Net.",
                        originalFileName = probed.displayName,
                        mimeType = probed.mimeType,
                        durationMs = probed.durationMs,
                        widthPx = probed.widthPx,
                        heightPx = probed.heightPx,
                        sourceTimestampEpochMs = probed.sourceTimestampEpochMs,
                        inputStream = stream
                    )
                ) { ok ->
                    importNotice = if (ok) {
                        "Imported into the encrypted vault and attached to this entry."
                    } else {
                        "Import failed. Check available storage and try again."
                    }
                }
            }
        }
    }

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    val occurredAt = uiState.occurredAtEpochMs
    val initialDateMillis = if (occurredAt > 0) occurredAt else System.currentTimeMillis()
    val dateState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
    val cal = remember { Calendar.getInstance() }
    if (occurredAt > 0) cal.timeInMillis = occurredAt
    val timeState = rememberTimePickerState(
        initialHour = cal.get(Calendar.HOUR_OF_DAY),
        initialMinute = cal.get(Calendar.MINUTE),
        is24Hour = true
    )

    Scaffold(
        modifier = Modifier.semantics {
            paneTitle = if (uiState.entryId == null) "New journal entry" else "Edit journal entry"
        },
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(if (uiState.entryId == null) "New entry" else "Edit entry")
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel"
                        )
                    }
                },
                actions = {
                    if (onLock != null) {
                        IconButton(onClick = onLock) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Lock private space"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(ShadowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            ShadowSectionHeader(
                title = "What happened?",
                supportingText = "Record only what you want to remember. " +
                    "Entries are private notes, not verified evidence."
            )

            val invalid = uiState.validation as? com.shadownet.calculator.feature.journal.domain.EntryValidation.Invalid
            ShadowTextField(
                value = uiState.title,
                onValueChange = viewModel::onTitleChange,
                label = "Title",
                supportingText = "Short summary, up to ${IncidentEntry.MAX_TITLE_LENGTH} characters",
                errorText = invalid?.message?.takeIf { uiState.title.isBlank() },
                enabled = !uiState.isSaving
            )

            ShadowTextField(
                value = uiState.notes,
                onValueChange = viewModel::onNotesChange,
                label = "Notes",
                supportingText = "Details, up to ${IncidentEntry.MAX_NOTES_LENGTH} characters",
                errorText = invalid?.message?.takeIf { uiState.title.isNotBlank() },
                singleLine = false,
                enabled = !uiState.isSaving
            )

            ShadowSectionHeader(title = "When did it happen?")

            Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.isSaving
                ) {
                    Text(
                        if (occurredAt > 0)
                            formatEntryDateTime(occurredAt).substringBefore(',')
                        else "Choose date"
                    )
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.isSaving
                ) {
                    Text(
                        if (occurredAt > 0)
                            formatEntryDateTime(occurredAt).substringAfter(',').trim()
                        else "Choose time"
                    )
                }
            }

            // SNET-07: evidence attachments (existing entries only — a new
            // entry needs its stable ID before evidence can be linked).
            if (uiState.entryId != null) {
                ShadowSectionHeader(
                    title = "Evidence",
                    supportingText = "Attach encrypted vault items or capture/import new ones."
                )
                ShadowCard(modifier = Modifier.fillMaxWidth()) {
                    val attached = uiState.vaultEvidence.filter {
                        it.id in uiState.attachedEvidenceIds
                    }
                    if (attached.isEmpty()) {
                        Text(
                            "No evidence attached yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        attached.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${item.type.name.lowercase().replaceFirstChar { it.uppercase() }} · ${formatBytesLocal(item.encryptedSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    viewModel.toggleEvidenceAttachment(item.id)
                                }) { Text("Remove") }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(ShadowSpacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
                        OutlinedButton(
                            onClick = { viewModel.setShowAttachDialog(true) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.weight(1f)
                        ) { Text("Attach existing…") }
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf(
                                        "image/*", "video/*", "audio/*",
                                        "application/pdf", "text/plain",
                                        "application/msword",
                                        "application/vnd.openxmlformats-officedocument.*"
                                    )
                                )
                            },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.weight(1f)
                        ) { Text("Import file…") }
                    }
                    Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
                        OutlinedButton(
                            onClick = { uiState.entryId?.let(onCapturePhoto) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.weight(1f)
                        ) { Text("Photo") }
                        OutlinedButton(
                            onClick = { uiState.entryId?.let(onCaptureVideo) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.weight(1f)
                        ) { Text("Video") }
                        OutlinedButton(
                            onClick = { uiState.entryId?.let(onRecordAudio) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.weight(1f)
                        ) { Text("Audio") }
                    }
                    importNotice?.let {
                        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    "Save this entry first to attach photos, videos, audio or files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            uiState.saveError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            ShadowButton(
                text = if (uiState.isSaving) "Saving…" else "Save entry",
                onClick = viewModel::save,
                enabled = !uiState.isSaving
            )
            ShadowButton(
                text = "Cancel",
                onClick = onCancel,
                variant = ShadowButtonVariant.SECONDARY,
                enabled = !uiState.isSaving
            )
        }
    }

    if (showDatePicker) {
        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { picked ->
                        // Merge picked date with the currently chosen (or current) time.
                        val merge = Calendar.getInstance().apply { timeInMillis = initialDateMillis }
                        val pickedCal = Calendar.getInstance().apply { timeInMillis = picked }
                        merge.set(
                            pickedCal.get(Calendar.YEAR),
                            pickedCal.get(Calendar.MONTH),
                            pickedCal.get(Calendar.DAY_OF_MONTH)
                        )
                        viewModel.onOccurredAtChange(merge.timeInMillis)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
            text = { DatePicker(state = dateState) }
        )
    }

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val merge = Calendar.getInstance().apply {
                        timeInMillis = if (occurredAt > 0) occurredAt else System.currentTimeMillis()
                    }
                    merge.set(Calendar.HOUR_OF_DAY, timeState.hour)
                    merge.set(Calendar.MINUTE, timeState.minute)
                    merge.set(Calendar.SECOND, 0)
                    merge.set(Calendar.MILLISECOND, 0)
                    viewModel.onOccurredAtChange(merge.timeInMillis)
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
            text = { TimePicker(state = timeState) }
        )
    }

    if (uiState.showAttachDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowAttachDialog(false) },
            title = { Text("Attach existing evidence") },
            text = {
                Column {
                    if (uiState.vaultEvidence.isEmpty()) {
                        Text(
                            "Your evidence vault is empty. Capture or import " +
                                "evidence from the Evidence Vault first.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.vaultEvidence.forEach { item ->
                            val attached = item.id in uiState.attachedEvidenceIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.toggleEvidenceAttachment(item.id)
                                    }
                                    .padding(vertical = ShadowSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = attached,
                                    onCheckedChange = null
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${item.type.name.lowercase().replaceFirstChar { it.uppercase() }} · ${formatBytesLocal(item.encryptedSizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setShowAttachDialog(false) }) {
                    Text("Done")
                }
            }
        )
    }
    }
}

private fun formatBytesLocal(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
}

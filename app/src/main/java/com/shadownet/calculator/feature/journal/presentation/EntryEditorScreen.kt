package com.shadownet.calculator.feature.journal.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import java.util.Calendar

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
    onLock: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val themeMode = LocalThemeMode.current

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
    }
}

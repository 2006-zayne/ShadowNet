package com.shadownet.calculator.feature.journal.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.journal.domain.IncidentEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formats epoch millis for journal display. */
internal fun formatEntryDateTime(epochMs: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(epochMs))

/**
 * Journal list screen (route `journal`). Chronological, newest first.
 *
 * @param viewModel list state owner; created by the navigation destination via
 * [JournalViewModel.factory].
 * @param onOpenEntry navigate to `journal/detail?entryId=…`
 * @param onNewEntry navigate to the editor in create mode
 * @param onBack return to the previous destination
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    onOpenEntry: (String) -> Unit,
    onNewEntry: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var pendingDelete by remember { mutableStateOf<IncidentEntry?>(null) }
    val themeMode = LocalThemeMode.current

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    Scaffold(
        modifier = Modifier.semantics { paneTitle = "Incident journal" },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Incident journal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewEntry) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "New entry"
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.isLoading -> ShadowLoadingState(message = "Loading journal")
                uiState.errorMessage != null && uiState.entries.isEmpty() ->
                    ShadowErrorState(
                        message = uiState.errorMessage!!
                    )
                uiState.isEmpty -> ShadowEmptyState(
                    title = "No entries yet",
                    message = "Entries you add stay on this device, encrypted. " +
                        "They are private notes, not verified evidence.",
                    actionLabel = "New entry",
                    onAction = onNewEntry
                )
                else -> JournalEntryList(
                    entries = uiState.entries,
                    onOpenEntry = onOpenEntry,
                    onDeleteEntry = { pendingDelete = it }
                )
            }

            pendingDelete?.let { entry ->
                ShadowConfirmDialog(
                    title = "Delete entry?",
                    message = "\"${entry.title}\" will be permanently deleted from " +
                        "this device. This cannot be undone.",
                    confirmLabel = "Delete",
                    dismissLabel = "Cancel",
                    destructive = true,
                    onConfirm = {
                        viewModel.deleteEntry(entry.id)
                        pendingDelete = null
                    },
                    onDismiss = { pendingDelete = null }
                )
            }
        }
    }
    }
}

@Composable
private fun JournalEntryList(
    entries: List<IncidentEntry>,
    onOpenEntry: (String) -> Unit,
    onDeleteEntry: (IncidentEntry) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ShadowSpacing.md),
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
    ) {
        items(entries, key = { it.id }) { entry ->
            JournalEntryRow(
                entry = entry,
                onClick = { onOpenEntry(entry.id) },
                onDelete = { onDeleteEntry(entry) }
            )
        }
    }
}

@Composable
private fun JournalEntryRow(
    entry: IncidentEntry,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    ShadowCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ShadowMinTouchTarget),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onClick)
                    .semantics(mergeDescendants = true) {
                        contentDescription = buildString {
                            append(entry.title)
                            append(". ")
                            append(formatEntryDateTime(entry.occurredAtEpochMs))
                            if (entry.notes.isNotBlank()) {
                                append(". ")
                                append(entry.notes.take(80))
                            }
                        }
                    }
                    .padding(vertical = ShadowSpacing.xs)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatEntryDateTime(entry.occurredAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete entry: ${entry.title}"
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

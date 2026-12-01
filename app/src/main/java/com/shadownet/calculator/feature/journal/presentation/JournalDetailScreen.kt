package com.shadownet.calculator.feature.journal.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.evidence.domain.EvidenceType

private fun evidenceTypeName(type: EvidenceType): String = when (type) {
    EvidenceType.PHOTO -> "Photo"
    EvidenceType.VIDEO -> "Video"
    EvidenceType.AUDIO -> "Audio"
    EvidenceType.DOCUMENT -> "Document"
}

private fun formatBytesLocal(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
}

@Composable
private fun RowAttachment(
    title: String,
    subtitle: String,
    onOpen: () -> Unit,
    onDetach: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ShadowButton(text = "Open", onClick = onOpen,
            variant = ShadowButtonVariant.TEXT)
        ShadowButton(text = "Detach", onClick = onDetach,
            variant = ShadowButtonVariant.TEXT)
    }
}

/**
 * Read-only entry detail screen (route `journal/detail?entryId=…`).
 *
 * @param viewModel detail state owner; created via [JournalDetailViewModel.factory].
 * @param onEdit navigate to the editor in edit mode for this entry
 * @param onDeleted called after the entry was deleted (navigate back to journal)
 * @param onBack return to the previous destination
 * @param onLock lock the session and return to the calculator
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalDetailScreen(
    viewModel: JournalDetailViewModel,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null,
    /** Opens an attached evidence item in the vault detail screen. */
    onOpenEvidence: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    val themeMode = LocalThemeMode.current

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    Scaffold(
        modifier = Modifier.semantics { paneTitle = "Journal entry" },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Journal entry") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    uiState.entry?.let { entry ->
                        IconButton(onClick = { onEdit(entry.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit entry"
                            )
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete entry"
                            )
                        }
                    }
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
                .padding(ShadowSpacing.md)
        ) {
            when {
                uiState.isLoading -> ShadowLoadingState(message = "Loading entry")
                uiState.errorMessage != null ->
                    ShadowErrorState(message = uiState.errorMessage!!)
                uiState.entry == null -> ShadowEmptyState(
                    title = "Entry not found",
                    message = "This entry may have been deleted."
                )
                else -> {
                    val entry = uiState.entry!!
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        ShadowCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                            Text(
                                text = formatEntryDateTime(entry.occurredAtEpochMs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (entry.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(ShadowSpacing.md))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(ShadowSpacing.md))
                                Text(
                                    text = entry.notes,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(ShadowSpacing.md))

                        // SNET-07: attached vault evidence. Detach removes the
                        // association only — the encrypted evidence is kept.
                        if (uiState.attachments.isNotEmpty()) {
                            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Attached evidence",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                                uiState.attachments.forEach { evidence ->
                                    RowAttachment(
                                        title = evidence.title,
                                        subtitle = "${evidenceTypeName(evidence.type)} · " +
                                            formatBytesLocal(evidence.encryptedSizeBytes),
                                        onOpen = { onOpenEvidence(evidence.id) },
                                        onDetach = { viewModel.detachEvidence(evidence.id) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(ShadowSpacing.md))
                        }

                        Text(
                            text = "Private note stored only on this device. " +
                                "It is not verified evidence.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete && uiState.entry != null) {
        ShadowConfirmDialog(
            title = "Delete entry?",
            message = "\"${uiState.entry!!.title}\" will be permanently deleted " +
                "from this device. This cannot be undone.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                viewModel.deleteEntry(onDeleted = onDeleted)
            },
            onDismiss = { confirmDelete = false }
        )
    }
    }
}

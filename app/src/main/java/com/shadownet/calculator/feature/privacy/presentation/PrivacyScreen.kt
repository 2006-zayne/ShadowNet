package com.shadownet.calculator.feature.privacy.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.feature.privacy.data.AppDataController

/**
 * Privacy & settings screen (route `privacy`).
 *
 * @param viewModel created via [PrivacyViewModel.factory].
 * @param onDeletedAllPrivateData invoked after a successful full wipe — the
 * caller must navigate back to the calculator (session is already locked).
 * @param onBack return to the previous destination.
 * @param onLock lock the session and return to the calculator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(
    viewModel: PrivacyViewModel,
    onDeletedAllPrivateData: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    var confirmJournalDelete by remember { mutableStateOf(false) }
    var confirmAllDelete by remember { mutableStateOf(false) }
    var journalDeleteResult by remember { mutableStateOf<Boolean?>(null) }
    val themeMode = LocalThemeMode.current

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    // Navigate away once the controller confirms the wipe completed.
    LaunchedEffect(uiState.deletionConfirmed) {
        if (uiState.deletionConfirmed) onDeletedAllPrivateData()
    }

    Scaffold(
        modifier = Modifier.semantics { paneTitle = "Privacy and settings" },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Privacy & settings") },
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
                        IconButton(
                            onClick = onLock,
                            enabled = !uiState.isDeleting
                        ) {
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
                .verticalScroll(rememberScrollState())
                .padding(ShadowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            // --- Appearance ---
            ShadowSectionHeader(title = "Appearance")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeRow(
                            label = when (mode) {
                                ThemeMode.SYSTEM -> "System default"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                            },
                            selected = uiState.themeMode == mode,
                            onSelect = { viewModel.onThemeModeSelected(mode) }
                        )
                    }
                }
            }

            // --- Privacy & data ---
            ShadowSectionHeader(
                title = "Privacy & data",
                supportingText = "How your private information is handled"
            )
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
                    InfoText(
                        "Journal entries, trusted contacts and alert records are " +
                            "stored encrypted on this device only. They are never " +
                            "sent to a server."
                    )
                    InfoText(
                        "Private data is excluded from backups and device-to-device " +
                            "transfer. If you uninstall or clear app data, it is gone."
                    )
                    InfoText(
                        "The private space locks when you leave the app or after a " +
                            "period of inactivity, and requires your PIN again."
                    )
                    InfoText(
                        "If you forget your PIN there is no recovery — deleting all " +
                            "private data resets the app and removes everything."
                    )
                }
            }

            ShadowButton(
                text = "Delete journal entries only",
                onClick = { confirmJournalDelete = true },
                variant = ShadowButtonVariant.DANGER,
                enabled = !uiState.isDeleting
            )

            ShadowButton(
                text = "Delete all private data",
                onClick = { confirmAllDelete = true },
                variant = ShadowButtonVariant.DANGER,
                enabled = !uiState.isDeleting
            )

            uiState.deleteError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (journalDeleteResult == true) {
                Text(
                    text = "Journal entries deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --- Session ---
            ShadowSectionHeader(title = "Session")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                InfoText(
                    "A PIN protects the private space. The session locks when the " +
                        "app is backgrounded or after about 3 minutes without use. " +
                        "There is no bypass and no demo credential."
                )
            }

            // --- About ---
            ShadowSectionHeader(title = "About")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
                    Text(
                        text = "Shadow Net — academic prototype",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    InfoText(
                        "This application is an academic demonstration. It is not " +
                            "independently security-certified and is not suitable " +
                            "for unsupervised survivor deployment. Simulated alerts " +
                            "deliver nothing; journal entries are private notes, " +
                            "not verified evidence."
                    )
                }
            }
        }
    }
    }

    if (confirmJournalDelete) {
        ShadowConfirmDialog(
            title = "Delete journal entries?",
            message = "All incident journal entries will be permanently deleted " +
                "from this device. Contacts, alerts and your PIN are not affected. " +
                "This cannot be undone.",
            confirmLabel = "Delete entries",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                confirmJournalDelete = false
                journalDeleteResult = null
                viewModel.deleteJournalEntries { ok -> journalDeleteResult = ok }
            },
            onDismiss = { confirmJournalDelete = false }
        )
    }

    if (confirmAllDelete) {
        val summary by produceState<AppDataController.DeletionSummary?>(initialValue = null) {
            value = runCatching { viewModel.deletionSummary() }.getOrNull()
        }
        ShadowConfirmDialog(
            title = "Delete all private data?",
            message = buildString {
                append("This permanently deletes:\n")
                append("• ${summary?.contactCount ?: "…"} trusted contact(s)\n")
                append("• ${summary?.alertCount ?: "…"} alert record(s)\n")
                append("• ${summary?.journalCount ?: "…"} journal entrie(s)\n")
                append("• Your PIN — you will need to set a new one\n")
                append("• Sign-in throttle state\n\n")
                append("Calculator history and theme are not affected. " +
                    "This cannot be undone.")
            },
            confirmLabel = "Delete everything",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                confirmAllDelete = false
                viewModel.deleteAllPrivateData()
            },
            onDismiss = { confirmAllDelete = false }
        )
    }
}

@Composable
private fun ThemeModeRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton
            )
            .padding(vertical = ShadowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .padding(start = ShadowSpacing.sm)
                .semantics { this.selected = selected }
        )
    }
}

@Composable
private fun InfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

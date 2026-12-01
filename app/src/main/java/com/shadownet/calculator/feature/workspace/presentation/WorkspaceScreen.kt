package com.shadownet.calculator.feature.workspace.presentation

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowNavRow
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowStatusChip
import com.shadownet.calculator.core.designsystem.components.ShadowTopBar
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ShadowStatusTone
import com.shadownet.calculator.core.designsystem.theme.ThemeMode

/**
 * Private workspace dashboard (route `ShadowNetRoutes.WORKSPACE`).
 *
 * Applies [ShadowNetTheme] and [ProtectedWindowEffect] per the protected-screen
 * contract. All navigation is expressed as callbacks so this screen never imports
 * another feature's presentation code; the NavHost owner maps them to routes.
 *
 * @param onLock invoked by the top-bar lock action; host wires it to
 *   `SessionManager.lock()` (and any required navigation to the auth route).
 */
@Composable
fun WorkspaceScreen(
    viewModel: WorkspaceViewModel,
    onLock: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToAlertSetup: () -> Unit,
    onNavigateToAlertStatus: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToEvidence: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val themeMode = LocalThemeMode.current
    val uiState by viewModel.uiState.collectAsState()

    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        WorkspaceDashboard(
            uiState = uiState,
            onRetry = viewModel::refresh,
            onLock = onLock,
            onNavigateToContacts = onNavigateToContacts,
            onNavigateToAlertSetup = onNavigateToAlertSetup,
            onNavigateToAlertStatus = onNavigateToAlertStatus,
            onNavigateToJournal = onNavigateToJournal,
            onNavigateToResources = onNavigateToResources,
            onNavigateToPrivacy = onNavigateToPrivacy,
            onNavigateToEvidence = onNavigateToEvidence,
            modifier = modifier
        )
    }
}

/** Stateless dashboard body. Separated from [WorkspaceScreen] for previews/tests. */
@Composable
internal fun WorkspaceDashboard(
    uiState: WorkspaceUiState,
    onRetry: () -> Unit,
    onLock: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToAlertSetup: () -> Unit,
    onNavigateToAlertStatus: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToEvidence: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = "Private space" },
        topBar = {
            ShadowTopBar(
                title = "Private space",
                onLock = onLock
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                ShadowLoadingState(
                    message = "Loading your private space",
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                )
            }
            uiState.errorMessage != null &&
                uiState.trustedContactCount == 0 &&
                uiState.journalEntryCount == 0 &&
                uiState.pendingAlertCount == 0 -> {
                Column(modifier = Modifier.padding(innerPadding)) {
                    ShadowErrorState(
                        message = uiState.errorMessage,
                        onRetry = onRetry,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            else -> {
                WorkspaceContent(
                    uiState = uiState,
                    onRetry = onRetry,
                    onNavigateToContacts = onNavigateToContacts,
                    onNavigateToAlertSetup = onNavigateToAlertSetup,
                    onNavigateToAlertStatus = onNavigateToAlertStatus,
                    onNavigateToJournal = onNavigateToJournal,
                    onNavigateToResources = onNavigateToResources,
                    onNavigateToPrivacy = onNavigateToPrivacy,
                    onNavigateToEvidence = onNavigateToEvidence,
                    modifier = Modifier
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}

@Composable
private fun WorkspaceContent(
    uiState: WorkspaceUiState,
    onRetry: () -> Unit,
    onNavigateToContacts: () -> Unit,
    onNavigateToAlertSetup: () -> Unit,
    onNavigateToAlertStatus: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToEvidence: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = ShadowSpacing.md),
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
    ) {
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))

        if (uiState.errorMessage != null) {
            ShadowErrorState(
                message = uiState.errorMessage,
                onRetry = onRetry
            )
        }

        DemonstrationActionCard(onStart = onNavigateToAlertSetup)

        SummarySection(uiState = uiState)

        NavigationSection(
            uiState = uiState,
            onNavigateToContacts = onNavigateToContacts,
            onNavigateToAlertStatus = onNavigateToAlertStatus,
            onNavigateToJournal = onNavigateToJournal,
            onNavigateToResources = onNavigateToResources,
            onNavigateToPrivacy = onNavigateToPrivacy,
            onNavigateToEvidence = onNavigateToEvidence
        )

        PrototypeDisclaimer()

        Spacer(modifier = Modifier.height(ShadowSpacing.md))
    }
}

/**
 * Primary safety-related action. Explicitly labeled as a demonstration: it must
 * never imply that a real emergency service is reachable from this prototype.
 */
@Composable
private fun DemonstrationActionCard(onStart: () -> Unit) {
    ShadowCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
        ) {
            Icon(
                imageVector = Icons.Filled.Science,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Demonstration alert",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Practice the alert workflow. This is a simulation only — " +
                        "no real emergency service is contacted and no message is sent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(ShadowSpacing.sm))
        ShadowButton(
            text = "Start demonstration alert",
            onClick = onStart,
            variant = ShadowButtonVariant.PRIMARY
        )
    }
}

@Composable
private fun SummarySection(uiState: WorkspaceUiState) {
    ShadowCard {
        ShadowSectionHeader(
            title = "Summary",
            supportingText = "Live counts from your private data."
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))

        SummaryStat(
            label = "Trusted contacts",
            value = uiState.trustedContactCount,
            supporting = if (uiState.trustedContactCount == 0) {
                "None added yet"
            } else {
                "Ready for alerts"
            }
        )
        SummaryStat(
            label = "Incident journal entries",
            value = uiState.journalEntryCount,
            supporting = if (uiState.journalEntryCount == 0) {
                "No entries yet"
            } else {
                "Private to this device"
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pending alerts",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (uiState.pendingAlertCount == 0) {
                        "None queued"
                    } else {
                        "${uiState.pendingAlertCount} waiting"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (uiState.pendingAlertCount > 0) {
                ShadowStatusChip(
                    label = "${uiState.pendingAlertCount} pending",
                    tone = ShadowStatusTone.WARNING
                )
            }
        }

        uiState.lastAlertStateLabel?.let { label ->
            Spacer(modifier = Modifier.height(ShadowSpacing.sm))
            Text(
                text = "Last alert: $label",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: Int, supporting: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ShadowSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun NavigationSection(
    uiState: WorkspaceUiState,
    onNavigateToContacts: () -> Unit,
    onNavigateToAlertStatus: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToEvidence: () -> Unit = {}
) {
    Column {
        ShadowSectionHeader(title = "Manage")
        ShadowCard {
            ShadowNavRow(
                title = "Trusted contacts",
                supportingText = "People you choose for alerts",
                icon = Icons.Filled.Group,
                trailingText = uiState.trustedContactCount.toString(),
                onClick = onNavigateToContacts
            )
            ShadowNavRow(
                title = "Alert status",
                supportingText = "Review demonstration alert records",
                icon = Icons.Filled.History,
                trailingText = if (uiState.pendingAlertCount > 0) {
                    "${uiState.pendingAlertCount} pending"
                } else {
                    null
                },
                onClick = onNavigateToAlertStatus
            )
            ShadowNavRow(
                title = "Incident journal",
                supportingText = "Private dated entries",
                icon = Icons.Filled.Article,
                trailingText = uiState.journalEntryCount.toString(),
                onClick = onNavigateToJournal
            )
            ShadowNavRow(
                title = "Evidence vault",
                supportingText = "Encrypted photos, video, audio and files",
                icon = Icons.Filled.Image,
                trailingText = uiState.evidenceCount.toString(),
                onClick = onNavigateToEvidence
            )
            ShadowNavRow(
                title = "Support resources",
                supportingText = "Verified or clearly labeled demo content",
                icon = Icons.Filled.Info,
                onClick = onNavigateToResources
            )
            ShadowNavRow(
                title = "Privacy settings",
                supportingText = "Theme, data controls and about",
                icon = Icons.Filled.PrivacyTip,
                onClick = onNavigateToPrivacy
            )
        }
    }
}

@Composable
private fun PrototypeDisclaimer() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ShadowSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xxs)
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Academic prototype. Demonstration data only — this app is not " +
                "a real emergency service and cannot guarantee safety, privacy " +
                "or delivery.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Use the lock action to return to the calculator at any time.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// --- Previews (fictional fixture data only) ---

private fun previewState(
    loading: Boolean = false,
    error: String? = null,
    contacts: Int = 2,
    journal: Int = 3,
    pending: Int = 1,
    lastAlert: String? = "Simulated alert delivery — no real alert was sent"
) = WorkspaceUiState(
    isLoading = loading,
    trustedContactCount = contacts,
    journalEntryCount = journal,
    pendingAlertCount = pending,
    lastAlertStateLabel = lastAlert,
    errorMessage = error
)

@Preview(name = "Workspace — populated (light)", showBackground = true)
@Composable
private fun WorkspaceDashboardPopulatedPreview() {
    ShadowNetTheme(themeMode = ThemeMode.LIGHT) {
        WorkspaceDashboard(
            uiState = previewState(),
            onRetry = {},
            onLock = {},
            onNavigateToContacts = {},
            onNavigateToAlertSetup = {},
            onNavigateToAlertStatus = {},
            onNavigateToJournal = {},
            onNavigateToResources = {},
            onNavigateToPrivacy = {}
        )
    }
}

@Preview(name = "Workspace — empty (dark)", showBackground = true)
@Composable
private fun WorkspaceDashboardEmptyPreview() {
    ShadowNetTheme(themeMode = ThemeMode.DARK) {
        WorkspaceDashboard(
            uiState = previewState(
                contacts = 0,
                journal = 0,
                pending = 0,
                lastAlert = null
            ),
            onRetry = {},
            onLock = {},
            onNavigateToContacts = {},
            onNavigateToAlertSetup = {},
            onNavigateToAlertStatus = {},
            onNavigateToJournal = {},
            onNavigateToResources = {},
            onNavigateToPrivacy = {}
        )
    }
}

@Preview(name = "Workspace — loading", showBackground = true)
@Composable
private fun WorkspaceDashboardLoadingPreview() {
    ShadowNetTheme {
        WorkspaceDashboard(
            uiState = previewState(loading = true),
            onRetry = {},
            onLock = {},
            onNavigateToContacts = {},
            onNavigateToAlertSetup = {},
            onNavigateToAlertStatus = {},
            onNavigateToJournal = {},
            onNavigateToResources = {},
            onNavigateToPrivacy = {}
        )
    }
}

@Preview(name = "Workspace — error", showBackground = true)
@Composable
private fun WorkspaceDashboardErrorPreview() {
    ShadowNetTheme {
        WorkspaceDashboard(
            uiState = previewState(
                error = "Some workspace information could not be loaded. Try again."
            ),
            onRetry = {},
            onLock = {},
            onNavigateToContacts = {},
            onNavigateToAlertSetup = {},
            onNavigateToAlertStatus = {},
            onNavigateToJournal = {},
            onNavigateToResources = {},
            onNavigateToPrivacy = {}
        )
    }
}

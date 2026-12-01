package com.shadownet.calculator.feature.workspace.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SafetyDivider
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowActionCard
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowNavRow
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemeMode

/**
 * Private workspace dashboard (route `ShadowNetRoutes.WORKSPACE`).
 *
 * Evidence capture is a primary function: four prominent actions (photo,
 * video, audio, import) sit above the management navigation. All navigation is
 * expressed as callbacks so this screen never imports another feature's
 * presentation code; the NavHost owner maps them to routes.
 *
 * System back at the workspace root exits the protected session safely
 * (returns to the calculator and locks) — the same path as the lock action.
 *
 * @param onLock invoked by the top-bar lock action and by system back; the
 *   host wires it to `SessionManager.lock()` plus navigation to the
 *   calculator.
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
    onCapturePhoto: () -> Unit = {},
    onCaptureVideo: () -> Unit = {},
    onRecordAudio: () -> Unit = {},
    onImportFiles: () -> Unit = {},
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
            onCapturePhoto = onCapturePhoto,
            onCaptureVideo = onCaptureVideo,
            onRecordAudio = onRecordAudio,
            onImportFiles = onImportFiles,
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
    onCapturePhoto: () -> Unit = {},
    onCaptureVideo: () -> Unit = {},
    onRecordAudio: () -> Unit = {},
    onImportFiles: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Back at the workspace root must not silently leave an unlocked
    // session on the calculator — route it through the lock action. The
    // visible toolbar back button invokes the exact same path, so system
    // back and toolbar back are identical (SNET-07.2).
    BackHandler { onLock() }
    ProtectedScreen(
        title = "Private space",
        onBack = onLock,
        onLock = onLock,
        paneTitle = "Private space",
        modifier = modifier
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
                uiState.pendingAlertCount == 0 &&
                uiState.evidenceCount == 0 -> {
                ShadowErrorState(
                    message = uiState.errorMessage,
                    onRetry = onRetry,
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                )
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
                    onCapturePhoto = onCapturePhoto,
                    onCaptureVideo = onCaptureVideo,
                    onRecordAudio = onRecordAudio,
                    onImportFiles = onImportFiles,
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
    onNavigateToEvidence: () -> Unit,
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onRecordAudio: () -> Unit,
    onImportFiles: () -> Unit,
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

        CaptureSection(
            onCapturePhoto = onCapturePhoto,
            onCaptureVideo = onCaptureVideo,
            onRecordAudio = onRecordAudio,
            onImportFiles = onImportFiles
        )

        ManageSection(
            uiState = uiState,
            onNavigateToContacts = onNavigateToContacts,
            onNavigateToAlertSetup = onNavigateToAlertSetup,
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
 * Primary capture actions. Two columns whenever the available width can fit
 * two readable cards (>=340 dp covers typical phones); single column only on
 * genuinely narrow screens and extreme font scaling, where cards grow
 * vertically instead of clipping. All four actions stay prominent and keep
 * their >=48 dp merged semantics targets in both layouts.
 */
@Composable
private fun CaptureSection(
    onCapturePhoto: () -> Unit,
    onCaptureVideo: () -> Unit,
    onRecordAudio: () -> Unit,
    onImportFiles: () -> Unit
) {
    Column {
        ShadowSectionHeader(
            title = "Capture evidence",
            supportingText = "Photos, video, audio and files are encrypted into " +
                "your vault on this device."
        )
        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
        BoxWithConstraints {
            val twoColumns = maxWidth >= 340.dp
            Column {
            val actions = listOf(
                CaptureActionSpec(
                    title = "Take photo",
                    supportingText = "Open the camera",
                    icon = Icons.Filled.AddPhotoAlternate,
                    onClick = onCapturePhoto
                ),
                CaptureActionSpec(
                    title = "Record video",
                    supportingText = "Video with optional audio",
                    icon = Icons.Filled.Videocam,
                    onClick = onCaptureVideo
                ),
                CaptureActionSpec(
                    title = "Record audio",
                    supportingText = "Voice memo",
                    icon = Icons.Filled.Audiotrack,
                    onClick = onRecordAudio
                ),
                CaptureActionSpec(
                    title = "Import files",
                    supportingText = "Photos, video, audio or documents",
                    icon = Icons.Filled.FolderOpen,
                    onClick = onImportFiles
                )
            )
            if (twoColumns) {
                actions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                    ) {
                        pair.forEach { spec ->
                            ShadowActionCard(
                                title = spec.title,
                                supportingText = spec.supportingText,
                                icon = spec.icon,
                                onClick = spec.onClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(ShadowSpacing.sm))
                }
            } else {
                actions.forEach { spec ->
                    ShadowActionCard(
                        title = spec.title,
                        supportingText = spec.supportingText,
                        icon = spec.icon,
                        onClick = spec.onClick,
                        modifier = Modifier.padding(bottom = ShadowSpacing.sm)
                    )
                }
            }
            }
        }
    }
}

private data class CaptureActionSpec(
    val title: String,
    val supportingText: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit
)

@Composable
private fun ManageSection(
    uiState: WorkspaceUiState,
    onNavigateToContacts: () -> Unit,
    onNavigateToAlertSetup: () -> Unit,
    onNavigateToAlertStatus: () -> Unit,
    onNavigateToJournal: () -> Unit,
    onNavigateToResources: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToEvidence: () -> Unit
) {
    Column {
        ShadowSectionHeader(title = "Manage")
        ShadowCard {
            ShadowNavRow(
                title = "Evidence vault",
                supportingText = "Encrypted photos, video, audio and files",
                icon = Icons.Filled.Image,
                trailingText = uiState.evidenceCount.toString(),
                onClick = onNavigateToEvidence
            )
            ShadowNavRow(
                title = "Incident journal",
                supportingText = "Private dated entries",
                icon = Icons.AutoMirrored.Filled.Article,
                trailingText = uiState.journalEntryCount.toString(),
                onClick = onNavigateToJournal
            )
            ShadowNavRow(
                title = "Trusted contacts",
                supportingText = "People you choose for alerts",
                icon = Icons.Filled.Group,
                trailingText = uiState.trustedContactCount.toString(),
                onClick = onNavigateToContacts
            )
            ShadowNavRow(
                title = "Safety and alerts",
                supportingText = safetySupportingText(uiState),
                icon = Icons.Filled.SafetyDivider,
                trailingText = if (uiState.pendingAlertCount > 0) {
                    "${uiState.pendingAlertCount} pending"
                } else {
                    null
                },
                onClick = onNavigateToAlertSetup
            )
            ShadowNavRow(
                title = "Support resources",
                supportingText = "Verified or clearly labeled demo content",
                icon = Icons.Filled.Info,
                onClick = onNavigateToResources
            )
            ShadowNavRow(
                title = "Privacy and settings",
                supportingText = "Theme, data controls and about",
                icon = Icons.Filled.PrivacyTip,
                onClick = onNavigateToPrivacy
            )
        }
    }
}

private fun safetySupportingText(uiState: WorkspaceUiState): String = when {
    uiState.pendingAlertCount > 0 ->
        "${uiState.pendingAlertCount} demonstration alert(s) pending"
    uiState.lastAlertStateLabel != null -> uiState.lastAlertStateLabel
    else -> "Prepare a demonstration alert — nothing is really sent"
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
            text = "Use the lock action or the Back button to return to the " +
                "calculator at any time.",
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
    evidence: Int = 4,
    lastAlert: String? = "Simulated alert delivery — no real alert was sent"
) = WorkspaceUiState(
    isLoading = loading,
    trustedContactCount = contacts,
    journalEntryCount = journal,
    pendingAlertCount = pending,
    lastAlertStateLabel = lastAlert,
    errorMessage = error,
    evidenceCount = evidence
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
                evidence = 0,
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

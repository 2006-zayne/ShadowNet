package com.shadownet.calculator.feature.alerts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemePreferenceManager
import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState

/**
 * Alert delivery-status screen: latest record, honest status label, history,
 * and explicit retry/cancel/resume-queue actions.
 *
 * Integration contract (see agent04/INTEGRATION_HANDOFF.md):
 * ```
 * AlertStatusScreen(
 *     viewModel = AlertStatusViewModel(alertId = navArgs[NavArgs.ALERT_ID], alertStore),
 *     onBack = { navController.popBackStack() }
 * )
 * ```
 */
@Composable
fun AlertStatusScreen(
    viewModel: AlertStatusViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val themeMode = remember { ThemePreferenceManager.getThemeMode(context) }
    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val queuedCount by viewModel.queuedCount.collectAsStateWithLifecycle()
        val actionError by viewModel.actionError.collectAsStateWithLifecycle()
        var cancelTarget by remember { mutableStateOf<AlertRecord?>(null) }

        Scaffold(
            topBar = { AlertScreenHeader(title = "Alert status", onBack = onBack) }
        ) { padding ->
            when {
                uiState.isLoading -> ShadowLoadingState(message = "Loading alert status")
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                ) {
                    item {
                        LatestRecordCard(
                            uiState = uiState,
                            isBusy = isBusy,
                            onRetry = { viewModel.retry(it) },
                            onCancel = { cancelTarget = it }
                        )
                    }
                    if (actionError != null) {
                        item {
                            ShadowErrorState(
                                message = actionError!!,
                                onRetry = viewModel::consumeActionError
                            )
                        }
                    }
                    if (queuedCount > 0) {
                        item {
                            ShadowButton(
                                text = "Retry queued alerts (simulated)",
                                onClick = viewModel::resumeQueued,
                                enabled = !isBusy,
                                variant = ShadowButtonVariant.SECONDARY
                            )
                        }
                    }
                    item {
                        ShadowSectionHeader(title = "History")
                    }
                    if (uiState.history.isEmpty()) {
                        item {
                            ShadowEmptyState(
                                title = "No alerts yet",
                                message = "Prepared alerts will appear here."
                            )
                        }
                    } else {
                        items(uiState.history, key = { it.alertId }) { record ->
                            HistoryRow(record)
                        }
                    }
                }
            }
        }

        cancelTarget?.let { record ->
            ShadowConfirmDialog(
                title = "Cancel alert?",
                message = "This marks the simulated alert as cancelled. " +
                    "Nothing has been or will be sent.",
                confirmLabel = "Cancel alert",
                dismissLabel = "Keep",
                destructive = true,
                onConfirm = {
                    viewModel.cancel(record.alertId)
                    cancelTarget = null
                },
                onDismiss = { cancelTarget = null }
            )
        }
    }
}

@Composable
private fun LatestRecordCard(
    uiState: AlertStatusUiState,
    isBusy: Boolean,
    onRetry: (alertId: String) -> Unit,
    onCancel: (record: AlertRecord) -> Unit
) {
    val record = uiState.latestRecord ?: run {
        ShadowEmptyState(
            title = "No alerts yet",
            message = "Prepare an alert to see its status here."
        )
        return
    }

    ShadowCard {
        Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AlertStateChip(state = record.state)
                Text(
                    text = formatAlertTimestamp(record.updatedAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = uiState.statusLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Recipients: " + record.recipients.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (record.lastError != null) {
                Text(
                    text = "Error: ${record.lastError}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = record.messagePreview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val canRetry = record.state == AlertState.FAILED ||
                record.state == AlertState.QUEUED
            val canCancel = record.state in setOf(
                AlertState.PREPARING,
                AlertState.QUEUED,
                AlertState.SENDING
            )
            if (canRetry || canCancel) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
                    if (canRetry) {
                        ShadowButton(
                            text = "Retry",
                            onClick = { onRetry(record.alertId) },
                            enabled = !isBusy,
                            variant = ShadowButtonVariant.SECONDARY
                        )
                    }
                    if (canCancel) {
                        ShadowButton(
                            text = "Cancel",
                            onClick = { onCancel(record) },
                            enabled = !isBusy,
                            variant = ShadowButtonVariant.DANGER
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(record: AlertRecord) {
    ShadowCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.recipients.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatAlertTimestamp(record.createdAtEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (record.lastError != null && record.state == AlertState.FAILED) {
                    Text(
                        text = record.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            AlertStateChip(state = record.state)
        }
    }
}

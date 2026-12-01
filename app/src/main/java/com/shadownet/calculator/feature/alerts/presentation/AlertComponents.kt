package com.shadownet.calculator.feature.alerts.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shadownet.calculator.core.designsystem.components.ShadowStatusChip
import com.shadownet.calculator.core.designsystem.theme.ShadowStatusTone
import com.shadownet.calculator.feature.alerts.domain.AlertState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Maps each [AlertState] to an honest label + tone. Text is always shown. */
internal fun alertStateLabel(state: AlertState): String = when (state) {
    AlertState.DRAFT -> "Draft"
    AlertState.PREPARING -> "Preparing"
    AlertState.QUEUED -> "Queued"
    AlertState.SENDING -> "Sending (simulated)"
    AlertState.SIMULATED_DELIVERED -> "Simulated delivered"
    AlertState.FAILED -> "Failed"
    AlertState.CANCELLED -> "Cancelled"
}

internal fun alertStateTone(state: AlertState): ShadowStatusTone = when (state) {
    AlertState.DRAFT -> ShadowStatusTone.NEUTRAL
    AlertState.PREPARING -> ShadowStatusTone.INFO
    AlertState.QUEUED -> ShadowStatusTone.WARNING
    AlertState.SENDING -> ShadowStatusTone.INFO
    AlertState.SIMULATED_DELIVERED -> ShadowStatusTone.SUCCESS
    AlertState.FAILED -> ShadowStatusTone.DANGER
    AlertState.CANCELLED -> ShadowStatusTone.NEUTRAL
}

/** Status chip for alert records. Delegates to the shared [ShadowStatusChip]. */
@Composable
internal fun AlertStateChip(state: AlertState, modifier: Modifier = Modifier) {
    ShadowStatusChip(
        label = alertStateLabel(state),
        tone = alertStateTone(state),
        modifier = modifier
    )
}

internal fun formatAlertTimestamp(epochMs: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(epochMs))

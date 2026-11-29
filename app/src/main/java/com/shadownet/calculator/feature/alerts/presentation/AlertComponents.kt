package com.shadownet.calculator.feature.alerts.presentation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.components.ShadowStatusChip
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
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

/**
 * Simple protected-screen header: back button + pane-titled screen name +
 * optional lock action wired to the session authority by the host.
 */
@Composable
internal fun AlertScreenHeader(title: String, onBack: () -> Unit, onLock: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ShadowMinTouchTarget)
            .padding(horizontal = ShadowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { paneTitle = title }
        )
        if (onLock != null) {
            IconButton(onClick = onLock) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Lock private space",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

internal fun formatAlertTimestamp(epochMs: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(epochMs))

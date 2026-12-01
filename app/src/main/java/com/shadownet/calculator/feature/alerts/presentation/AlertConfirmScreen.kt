package com.shadownet.calculator.feature.alerts.presentation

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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowShapes
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.alerts.domain.AlertState

/**
 * Read-only alert review + "Send (simulated)" confirmation.
 *
 * Integration contract (see agent04/INTEGRATION_HANDOFF.md):
 * ```
 * AlertConfirmScreen(
 *     viewModel = AlertConfirmViewModel(alertId, alertStore, transport),
 *     onBack = { navController.popBackStack() },                    // back to setup
 *     onDispatched = { id -> navController.navigate("$ALERT_STATUS?$ALERT_ID=$id") },
 *     onCancelled = { id -> navController.navigate("$ALERT_STATUS?$ALERT_ID=$id") }
 * )
 * ```
 */
@Composable
fun AlertConfirmScreen(
    viewModel: AlertConfirmViewModel,
    onBack: () -> Unit,
    onDispatched: (alertId: String) -> Unit,
    onCancelled: (alertId: String) -> Unit,
    onLock: (() -> Unit)? = null
) {
    val themeMode = LocalThemeMode.current
    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val recordState by viewModel.recordState.collectAsStateWithLifecycle()
        val isMissing by viewModel.isMissing.collectAsStateWithLifecycle()
        val actionError by viewModel.actionError.collectAsStateWithLifecycle()

        val alertId = viewModel.alertId

        ProtectedScreen(
            title = "Review alert",
            onBack = onBack,
            onLock = onLock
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
                when {
                    isMissing -> ShadowEmptyState(
                        title = "Alert not found",
                        message = "This alert draft is no longer available."
                    )
                    uiState.recipients.isEmpty() -> Unit // still loading
                    else -> {
                        SimulationNotice()

                        ShadowCard {
                            ShadowSectionHeader(title = "Recipients")
                            uiState.recipients.forEach { contact ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = ShadowSpacing.xxs)
                                ) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = contact.phone,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        ShadowCard {
                            ShadowSectionHeader(title = "Message")
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        actionError?.let { error ->
                            ShadowErrorState(message = error)
                        }

                        val inFlight = recordState in setOf(
                            AlertState.PREPARING,
                            AlertState.SENDING
                        ) || uiState.isSending
                        // FAILED stays sendable (explicit retry); only truly
                        // terminal records disable the action.
                        val terminal = recordState in setOf(
                            AlertState.SIMULATED_DELIVERED,
                            AlertState.CANCELLED
                        )

                        ShadowButton(
                            text = "Send (simulated)",
                            onClick = { viewModel.sendSimulated { onDispatched(alertId) } },
                            enabled = !inFlight && !terminal,
                            variant = ShadowButtonVariant.PRIMARY
                        )
                        ShadowButton(
                            text = "Back to edit",
                            onClick = onBack,
                            enabled = !uiState.isSending,
                            variant = ShadowButtonVariant.SECONDARY
                        )
                        ShadowButton(
                            text = "Cancel alert",
                            onClick = { viewModel.cancelAlert { onCancelled(alertId) } },
                            enabled = !uiState.isSending,
                            variant = ShadowButtonVariant.DANGER
                        )
                    }
                }
            }
        }
    }
}

/**
 * Prominent, plainly-worded simulation notice. Rendered as ordinary text so
 * screen readers announce it during normal traversal; it is not conveyed by
 * color or icon alone.
 */
@Composable
private fun SimulationNotice() {
    Surface(
        shape = ShadowShapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ShadowSpacing.md)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = "Simulation notice — this is a demonstration. " +
                    "No real message will be sent, and no emergency service " +
                    "or responder will be contacted.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(start = ShadowSpacing.sm)
            )
        }
    }
}

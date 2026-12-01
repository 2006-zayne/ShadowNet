package com.shadownet.calculator.feature.alerts.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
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
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.alerts.domain.AlertMessage
import com.shadownet.calculator.feature.contacts.domain.TrustedContact

/**
 * Alert composition screen: pick trusted-contact recipients and edit the
 * demonstration message.
 *
 * Integration contract (see agent04/INTEGRATION_HANDOFF.md):
 * ```
 * AlertSetupScreen(
 *     viewModel = AlertSetupViewModel(trustedContacts, alertStore, draftAlertId),
 *     onReviewReady = { alertId -> navController.navigate("$ALERT_CONFIRM?$ALERT_ID=$alertId") },
 *     onManageContacts = { navController.navigate(CONTACTS) },
 *     onBack = { navController.popBackStack() }
 * )
 * ```
 */
@Composable
fun AlertSetupScreen(
    viewModel: AlertSetupViewModel,
    onReviewReady: (alertId: String) -> Unit,
    onManageContacts: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val themeMode = LocalThemeMode.current
    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val isPreparing by viewModel.isPreparing.collectAsStateWithLifecycle()

        ProtectedScreen(
            title = "Prepare alert",
            onBack = onBack,
            onLock = onLock,
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)
                ) {
                    ShadowButton(
                        text = "Review alert",
                        onClick = { viewModel.reviewAlert(onReviewReady) },
                        enabled = uiState.canProceed && !isPreparing,
                        variant = ShadowButtonVariant.PRIMARY
                    )
                    ShadowButton(
                        text = "Manage contacts",
                        onClick = onManageContacts,
                        enabled = !isPreparing,
                        variant = ShadowButtonVariant.SECONDARY
                    )
                }
            }
        ) { padding ->
            when {
                uiState.isLoading -> ShadowLoadingState(message = "Loading contacts")
                uiState.contacts.isEmpty() -> ShadowEmptyState(
                    title = "No trusted contacts yet",
                    message = "Add a trusted contact before preparing an alert.",
                    actionLabel = "Set up contacts",
                    onAction = onManageContacts
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .imePadding(),
                    contentPadding = PaddingValues(ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                ) {
                    item {
                        ShadowSectionHeader(
                            title = "Recipients",
                            supportingText = "Select who the demonstration alert is prepared for."
                        )
                    }
                    items(uiState.contacts, key = { it.id }) { contact ->
                        RecipientRow(
                            contact = contact,
                            selected = contact.id in uiState.selectedContactIds,
                            onToggle = { viewModel.toggleContact(contact.id) }
                        )
                    }
                    item {
                        ShadowSectionHeader(
                            title = "Message",
                            supportingText = "Demonstration text only — nothing is sent for real."
                        )
                    }
                    item {
                        ShadowCard {
                            ShadowTextField(
                                value = uiState.message,
                                onValueChange = viewModel::onMessageChange,
                                label = "Alert message",
                                supportingText =
                                    "${uiState.message.length}/${AlertMessage.MAX_LENGTH} characters",
                                errorText = uiState.validationError,
                                singleLine = false,
                                enabled = !isPreparing
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipientRow(
    contact: TrustedContact,
    selected: Boolean,
    onToggle: () -> Unit
) {
    ShadowCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ShadowMinTouchTarget)
                .clickable(
                    role = Role.Checkbox,
                    onClick = onToggle
                )
                .semantics(mergeDescendants = true) {
                    this.selected = selected
                    contentDescription = buildString {
                        append(if (selected) "Selected. " else "Not selected. ")
                        append(contact.name)
                        append(". ")
                        append(contact.phone)
                        if (contact.relationshipNote.isNotBlank()) {
                            append(". ")
                            append(contact.relationshipNote)
                        }
                    }
                    role = Role.Checkbox
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = null
            )
            Column(modifier = Modifier.padding(start = ShadowSpacing.xs)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = contact.phone,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (contact.relationshipNote.isNotBlank()) {
                    Text(
                        text = contact.relationshipNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

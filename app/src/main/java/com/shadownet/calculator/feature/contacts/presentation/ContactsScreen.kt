package com.shadownet.calculator.feature.contacts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.feature.contacts.domain.TrustedContact

/**
 * Trusted-contacts list screen.
 *
 * Integration contract (see agent04/INTEGRATION_HANDOFF.md):
 * ```
 * ContactsScreen(
 *     viewModel = contactsViewModel,               // ContactsViewModel(repo)
 *     onAddContact = { navController.navigate(CONTACT_EDIT) },
 *     onEditContact = { id -> navController.navigate("$CONTACT_EDIT?$CONTACT_ID=$id") },
 *     onBack = { navController.popBackStack() }
 * )
 * ```
 * Must be composed inside a protected (session-guarded) destination.
 */
@Composable
fun ContactsScreen(
    viewModel: ContactsViewModel,
    onAddContact: () -> Unit,
    onEditContact: (contactId: String) -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val themeMode = LocalThemeMode.current
    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var contactPendingDelete by remember { mutableStateOf<TrustedContact?>(null) }

        Scaffold(
            topBar = {
                ContactsHeader(title = "Trusted contacts", onBack = onBack, onLock = onLock)
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ShadowSpacing.md)
                ) {
                    ShadowButton(
                        text = "Add contact",
                        onClick = onAddContact,
                        variant = ShadowButtonVariant.PRIMARY
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when {
                    uiState.isLoading -> ShadowLoadingState(message = "Loading contacts")
                    uiState.errorMessage != null && uiState.contacts.isEmpty() ->
                        ShadowErrorState(
                            message = uiState.errorMessage!!,
                            onRetry = viewModel::refresh
                        )
                    uiState.contacts.isEmpty() -> ShadowEmptyState(
                        title = "No trusted contacts yet",
                        message = "Add someone you trust so alerts can be prepared for them.",
                        icon = Icons.Default.Person,
                        actionLabel = "Add contact",
                        onAction = onAddContact
                    )
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(ShadowSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                    ) {
                        items(uiState.contacts, key = { it.id }) { contact ->
                            ContactRow(
                                contact = contact,
                                onEdit = { onEditContact(contact.id) },
                                onDelete = { contactPendingDelete = contact }
                            )
                        }
                    }
                }
                uiState.errorMessage?.takeIf { uiState.contacts.isNotEmpty() }?.let { message ->
                    ShadowErrorState(
                        message = message,
                        onRetry = viewModel::refresh,
                        modifier = Modifier.padding(ShadowSpacing.md)
                    )
                }
            }
        }

        contactPendingDelete?.let { contact ->
            ShadowConfirmDialog(
                title = "Delete contact?",
                message = "Remove ${contact.name} from your trusted contacts? " +
                    "This cannot be undone.",
                confirmLabel = "Delete",
                dismissLabel = "Keep",
                destructive = true,
                onConfirm = {
                    viewModel.deleteContact(contact.id)
                    contactPendingDelete = null
                },
                onDismiss = { contactPendingDelete = null }
            )
        }
    }
}

@Composable
private fun ContactsHeader(title: String, onBack: () -> Unit, onLock: (() -> Unit)? = null) {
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

@Composable
private fun ContactRow(
    contact: TrustedContact,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ShadowCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleMedium,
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
            IconButton(
                onClick = onEdit,
                modifier = Modifier.semantics {
                    contentDescription = "Edit ${contact.name}"
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics {
                    contentDescription = "Delete ${contact.name}"
                }
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

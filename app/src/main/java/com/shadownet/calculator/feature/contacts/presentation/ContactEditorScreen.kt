package com.shadownet.calculator.feature.contacts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.feature.contacts.domain.ContactValidation
import com.shadownet.calculator.feature.contacts.domain.TrustedContact

/**
 * Add/edit trusted-contact form.
 *
 * Integration contract (see agent04/INTEGRATION_HANDOFF.md):
 * ```
 * ContactEditorScreen(
 *     viewModel = ContactEditorViewModel(contactId = navArg, repository = repo),
 *     onDone = { navController.popBackStack() },   // called after save or cancel
 *     onBack = { navController.popBackStack() }
 * )
 * ```
 * `contactId == null` renders create mode.
 */
@Composable
fun ContactEditorScreen(
    viewModel: ContactEditorViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val themeMode = LocalThemeMode.current
    ShadowNetTheme(themeMode = themeMode) {
        ProtectedWindowEffect()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(uiState.isSaved) {
            if (uiState.isSaved) onDone()
        }

        val isEdit = uiState.contactId != null
        val title = if (isEdit) "Edit contact" else "Add contact"

        Scaffold(
            topBar = {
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
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)
                ) {
                    ShadowButton(
                        text = if (isEdit) "Save changes" else "Save contact",
                        onClick = viewModel::save,
                        enabled = !uiState.isSaving,
                        variant = ShadowButtonVariant.PRIMARY
                    )
                    ShadowButton(
                        text = "Cancel",
                        onClick = onBack,
                        enabled = !uiState.isSaving,
                        variant = ShadowButtonVariant.SECONDARY
                    )
                }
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
                val invalid = uiState.validation as? ContactValidation.Invalid
                val formStarted = uiState.name.isNotBlank() || uiState.phone.isNotBlank()
                val nameError = invalid?.message
                    ?.takeIf { it.startsWith("Name") }
                    ?.takeIf { formStarted }
                val phoneError = invalid?.message
                    ?.takeIf { !it.startsWith("Name") && !it.startsWith("Relationship") }
                    ?.takeIf { formStarted }
                ShadowTextField(
                    value = uiState.name,
                    onValueChange = viewModel::onNameChange,
                    label = "Name",
                    supportingText = "Who should be contacted? Fictional data only.",
                    errorText = nameError,
                    enabled = !uiState.isSaving
                )
                ShadowTextField(
                    value = uiState.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = "Phone or contact detail",
                    keyboardType = KeyboardType.Phone,
                    supportingText = "A phone number or label, up to ${TrustedContact.MAX_PHONE_LENGTH} characters.",
                    errorText = phoneError,
                    enabled = !uiState.isSaving
                )
                ShadowTextField(
                    value = uiState.relationshipNote,
                    onValueChange = viewModel::onNoteChange,
                    label = "Relationship note (optional)",
                    supportingText = "e.g. sister, neighbour — up to ${TrustedContact.MAX_NOTE_LENGTH} characters.",
                    errorText = if (uiState.relationshipNote.length > TrustedContact.MAX_NOTE_LENGTH) {
                        "Relationship note is too long"
                    } else {
                        null
                    },
                    singleLine = false,
                    enabled = !uiState.isSaving
                )
                uiState.saveError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

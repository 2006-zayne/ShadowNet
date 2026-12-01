package com.shadownet.calculator.feature.contacts.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowTextField
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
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

        ProtectedScreen(
            title = title,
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
                    .imePadding()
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

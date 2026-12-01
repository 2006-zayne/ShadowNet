package com.shadownet.calculator.feature.privacy.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.shadownet.calculator.core.designsystem.components.ProtectedScreen
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowConfirmDialog
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemeMode
import com.shadownet.calculator.core.security.BiometricAvailability
import com.shadownet.calculator.core.security.PinPolicy
import com.shadownet.calculator.feature.auth.presentation.PinPad
import com.shadownet.calculator.feature.privacy.data.AppDataController

/**
 * Privacy & settings screen (route `privacy`).
 *
 * @param viewModel created via [PrivacyViewModel.factory].
 * @param onDeletedAllPrivateData invoked after a successful full wipe — the
 * caller must navigate back to the calculator (session is already locked).
 * @param onBack return to the previous destination.
 * @param onLock lock the session and return to the calculator.
 */
@Composable
fun PrivacyScreen(
    viewModel: PrivacyViewModel,
    onDeletedAllPrivateData: () -> Unit,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val biometricState by viewModel.biometricState.collectAsState()
    var confirmJournalDelete by remember { mutableStateOf(false) }
    var confirmAllDelete by remember { mutableStateOf(false) }
    var journalDeleteResult by remember { mutableStateOf<Boolean?>(null) }
    val themeMode = LocalThemeMode.current
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.refreshBiometrics() }

    // Each verified PIN launches exactly one enrollment prompt.
    LaunchedEffect(uiState.biometricPromptRequestNonce) {
        if (uiState.biometricPromptRequestNonce > 0) {
            (context as? FragmentActivity)?.let(viewModel::launchBiometricEnablePrompt)
        }
    }

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    // Navigate away once the controller confirms the wipe completed.
    LaunchedEffect(uiState.deletionConfirmed) {
        if (uiState.deletionConfirmed) onDeletedAllPrivateData()
    }

    ProtectedScreen(
        title = "Privacy & settings",
        paneTitle = "Privacy and settings",
        onBack = onBack,
        // Lock is unavailable while a deletion is in flight.
        onLock = if (uiState.isDeleting) null else onLock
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
            // --- Appearance ---
            ShadowSectionHeader(title = "Appearance")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeRow(
                            label = when (mode) {
                                ThemeMode.SYSTEM -> "System default"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                            },
                            selected = uiState.themeMode == mode,
                            onSelect = { viewModel.onThemeModeSelected(mode) }
                        )
                    }
                }
            }

            // --- Privacy & data ---
            ShadowSectionHeader(
                title = "Privacy & data",
                supportingText = "How your private information is handled"
            )
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
                    InfoText(
                        "Journal entries, trusted contacts and alert records are " +
                            "stored encrypted on this device only. They are never " +
                            "sent to a server."
                    )
                    InfoText(
                        "Private data is excluded from backups and device-to-device " +
                            "transfer. If you uninstall or clear app data, it is gone."
                    )
                    InfoText(
                        "The private space locks when you leave the app or after a " +
                            "period of inactivity, and requires your PIN again."
                    )
                    InfoText(
                        "If you forget your PIN there is no recovery — deleting all " +
                            "private data resets the app and removes everything."
                    )
                }
            }

            ShadowButton(
                text = "Delete journal entries only",
                onClick = { confirmJournalDelete = true },
                variant = ShadowButtonVariant.DANGER,
                enabled = !uiState.isDeleting
            )

            ShadowButton(
                text = "Delete all private data",
                onClick = { confirmAllDelete = true },
                variant = ShadowButtonVariant.DANGER,
                enabled = !uiState.isDeleting
            )

            uiState.deleteError?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (journalDeleteResult == true) {
                Text(
                    text = "Journal entries deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --- Session ---
            ShadowSectionHeader(title = "Session")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)) {
                    InfoText(
                        "A PIN protects the private space. The session locks when the " +
                            "app is backgrounded or after about 3 minutes without use. " +
                            "There is no bypass and no demo credential."
                    )

                    // SNET-07.2: optional biometric unlock. Disabled by default;
                    // enabling requires PIN verification plus a BIOMETRIC_STRONG
                    // prompt. PIN remains the primary credential and fallback.
                    BiometricUnlockRow(
                        biometricState = biometricState,
                        enabled = biometricState.enabled,
                        onToggle = { wantEnabled ->
                            if (wantEnabled) viewModel.requestBiometricEnable()
                            else viewModel.disableBiometric()
                        }
                    )
                    biometricState.notice?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // --- About ---
            ShadowSectionHeader(title = "About")
            ShadowCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)) {
                    Text(
                        text = "Shadow Net — academic prototype",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    InfoText(
                        "This application is an academic demonstration. It is not " +
                            "independently security-certified and is not suitable " +
                            "for unsupervised survivor deployment. Simulated alerts " +
                            "deliver nothing; journal entries are private notes, " +
                            "not verified evidence."
                    )
                }
            }
        }
    }
    }

    if (confirmJournalDelete) {
        ShadowConfirmDialog(
            title = "Delete journal entries?",
            message = "All incident journal entries will be permanently deleted " +
                "from this device. Contacts, alerts and your PIN are not affected. " +
                "This cannot be undone.",
            confirmLabel = "Delete entries",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                confirmJournalDelete = false
                journalDeleteResult = null
                viewModel.deleteJournalEntries { ok -> journalDeleteResult = ok }
            },
            onDismiss = { confirmJournalDelete = false }
        )
    }

    if (uiState.biometricPinConfirmVisible) {
        BiometricPinConfirmDialog(
            errorMessage = uiState.biometricPinError,
            onSubmit = viewModel::submitBiometricPin,
            onDismiss = viewModel::cancelBiometricEnable
        )
    }

    if (confirmAllDelete) {
        val summary by produceState<AppDataController.DeletionSummary?>(initialValue = null) {
            value = runCatching { viewModel.deletionSummary() }.getOrNull()
        }
        ShadowConfirmDialog(
            title = "Delete all private data?",
            message = buildString {
                append("This permanently deletes:\n")
                append("• ${summary?.contactCount ?: "…"} trusted contact(s)\n")
                append("• ${summary?.alertCount ?: "…"} alert record(s)\n")
                append("• ${summary?.journalCount ?: "…"} journal entrie(s)\n")
                append("• Your PIN — you will need to set a new one\n")
                append("• Sign-in throttle state\n\n")
                append("Calculator history and theme are not affected. " +
                    "This cannot be undone.")
            },
            confirmLabel = "Delete everything",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                confirmAllDelete = false
                viewModel.deleteAllPrivateData()
            },
            onDismiss = { confirmAllDelete = false }
        )
    }
}

/**
 * SNET-07.2 biometric unlock row. The switch reflects [BiometricFeature.UiState.enabled];
 * enabling routes through PIN verification + a BIOMETRIC_STRONG prompt, disabling
 * revokes immediately. When hardware/enrollment is unavailable the row explains
 * that the PIN remains the only credential (PIN-only mode is always preserved).
 */
@Composable
private fun BiometricUnlockRow(
    biometricState: com.shadownet.calculator.core.security.BiometricFeature.UiState,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val available = biometricState.availability == BiometricAvailability.AVAILABLE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ShadowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Fingerprint unlock",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = when {
                    !available ->
                        "Not available on this device — your PIN is the only " +
                            "way to unlock."
                    enabled ->
                        "Optional convenience unlock. Your PIN is still required " +
                            "if biometrics fail or are removed."
                    else ->
                        "Optional convenience unlock, off by default. Requires " +
                            "your PIN to enable. Fingerprint data never leaves " +
                            "the device's secure hardware."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Note: anyone who can reach your unlocked phone may be " +
                    "able to use your fingerprint. If you are ever pressured to " +
                    "unlock, use your PIN instead — PIN-only mode is always " +
                    "available by turning this off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            enabled = available || enabled,
            modifier = Modifier.semantics {
                contentDescription = "Fingerprint unlock"
            }
        )
    }
}

/**
 * PIN gate shown before biometric enrollment. Uses a dedicated [Dialog] rather
 * than [AlertDialog] so the shared [PinPad] gets the full dialog width and a
 * scrollable surface — the AlertDialog text slot clipped the keypad.
 * Entering the 8th digit submits automatically; 6–7 digits use Verify.
 */
@Composable
private fun BiometricPinConfirmDialog(
    errorMessage: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var entry by remember { mutableStateOf("") }

    LaunchedEffect(entry) {
        if (entry.length >= PinPolicy.MAX_PIN_LENGTH) {
            onSubmit(entry)
            entry = ""
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ShadowSpacing.lg),
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(ShadowSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Confirm your PIN",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(ShadowSpacing.sm))
                Text(
                    text = "Enter your PIN to enable fingerprint unlock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(ShadowSpacing.md))
                PinPad(
                    enteredDigitCount = entry.length,
                    onDigitEntered = { digit ->
                        if (entry.length < PinPolicy.MAX_PIN_LENGTH) entry += digit
                    },
                    onDelete = { entry = entry.dropLast(1) },
                    enabled = true,
                    maxDigits = PinPolicy.MAX_PIN_LENGTH
                )
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(ShadowSpacing.sm))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                Spacer(modifier = Modifier.height(ShadowSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            onSubmit(entry)
                            entry = ""
                        },
                        enabled = entry.length >= PinPolicy.MIN_PIN_LENGTH,
                        modifier = Modifier.weight(1f)
                    ) { Text("Verify") }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton
            )
            .padding(vertical = ShadowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .padding(start = ShadowSpacing.sm)
                .semantics { this.selected = selected }
        )
    }
}

@Composable
private fun InfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

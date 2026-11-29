package com.shadownet.calculator.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ThemePreferenceManager
import com.shadownet.calculator.core.security.PinPolicy

/**
 * PIN creation + confirmation screen (routes `pin_setup` and `pin_confirm`).
 *
 * The ViewModel owns the two-step state machine; this screen renders the active
 * step, the masked pad, inline validation errors and the explicit continue action.
 * On [PinSetupStep.DONE] it invokes [onSetupComplete] so the host can route to
 * authentication.
 */
@Composable
fun PinSetupScreen(
    viewModel: PinSetupViewModel,
    onSetupComplete: () -> Unit,
    onReturnToCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val themeMode = remember { ThemePreferenceManager.getThemeMode(context) }

    LaunchedEffect(uiState.step) {
        if (uiState.step == PinSetupStep.DONE) onSetupComplete()
    }

    val isConfirmStep = uiState.step == PinSetupStep.CONFIRM
    val title = if (isConfirmStep) "Confirm your PIN" else "Create your PIN"
    val supporting = if (isConfirmStep) {
        "Re-enter the same PIN to finish setup."
    } else {
        "Choose ${PinPolicy.MIN_PIN_LENGTH} to " +
            "${PinPolicy.MAX_PIN_LENGTH} digits. " +
            "This protects your private space."
    }
    val canContinue =
        PinPolicy.isValidPin(uiState.entry) && !uiState.isSubmitting

    ShadowNetTheme(themeMode = themeMode) {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            PinKeyboardInput(
                enabled = !uiState.isSubmitting,
                onDigitEntered = viewModel::onDigitEntered,
                onDelete = viewModel::onDeletePressed
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ShadowSpacing.lg)
                        .semantics { paneTitle = title },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("pin_setup_lock_icon")
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.md))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    Text(
                        text = supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.xl))

                    PinPad(
                        enteredDigitCount = uiState.entry.length,
                        onDigitEntered = viewModel::onDigitEntered,
                        onDelete = viewModel::onDeletePressed,
                        enabled = !uiState.isSubmitting
                    )

                    Spacer(modifier = Modifier.height(ShadowSpacing.md))

                    uiState.errorMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    ShadowButton(
                        text = if (isConfirmStep) "Confirm PIN" else "Continue",
                        onClick = viewModel::onContinuePressed,
                        enabled = canContinue,
                        modifier = Modifier.testTag("pin_setup_continue")
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    ShadowButton(
                        text = "Return to calculator",
                        onClick = onReturnToCalculator,
                        variant = ShadowButtonVariant.TEXT,
                        modifier = Modifier.testTag("pin_return_to_calculator")
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.lg))
                }
            }
        }
    }
}

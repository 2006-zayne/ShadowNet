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
import androidx.compose.ui.graphics.Color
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
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.security.PinPolicy
import com.shadownet.calculator.core.security.SessionState
import kotlinx.coroutines.flow.StateFlow

/** Verify-success dot color; visible on both light and dark surfaces. */
private val PIN_SUCCESS_COLOR = Color(0xFF66BB6A)

/**
 * PIN authentication / lock screen (route `auth`).
 *
 * - Neutral "Enter PIN" presentation; no hint of what lies beyond.
 * - Generic "Incorrect PIN" feedback plus a polite live-region lockout countdown.
 * - "Return to calculator" is always available, including during lockout.
 * - When [sessionState] becomes [SessionState.UNLOCKED] the screen invokes
 *   [onAuthenticated] exactly once per transition so the host can navigate back to
 *   the interrupted destination or the workspace.
 * - Corrupt/unreadable credentials show a persistent explanatory message and keep
 *   the pad disabled; there is no silent re-enrollment path.
 */
@Composable
fun PinEntryScreen(
    viewModel: PinEntryViewModel,
    sessionState: StateFlow<SessionState>,
    onAuthenticated: () -> Unit,
    onReturnToCalculator: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * SNET-07.2: true only when biometric unlock is enabled, hardware reports
     * BIOMETRIC_STRONG available, and the session is locked. The PIN pad is
     * always the fallback — this is an additional, optional path.
     */
    biometricOffered: Boolean = false,
    biometricNotice: String? = null,
    onBiometricUnlock: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val credentialReady by viewModel.credentialReady.collectAsState()
    val currentSession by sessionState.collectAsState()
    val themeMode = LocalThemeMode.current

    LaunchedEffect(currentSession) {
        if (currentSession == SessionState.UNLOCKED) onAuthenticated()
    }

    val inputEnabled = credentialReady && !uiState.isVerifying && !uiState.isLockedOut
    val canVerify = inputEnabled && PinPolicy.isValidPin(uiState.entry)

    ShadowNetTheme(themeMode = themeMode) {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            PinKeyboardInput(
                enabled = inputEnabled,
                onDigitEntered = viewModel::onDigitEntered,
                onDelete = viewModel::onDeletePressed
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ShadowSpacing.lg)
                        .semantics { paneTitle = "Enter PIN" },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("pin_entry_lock_icon")
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.md))
                    Text(
                        text = "Enter PIN",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    Text(
                        text = "Enter your PIN to continue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(ShadowSpacing.xl))

                    PinPad(
                        enteredDigitCount = uiState.entry.length,
                        onDigitEntered = viewModel::onDigitEntered,
                        onDelete = viewModel::onDeletePressed,
                        enabled = inputEnabled,
                        dotsColor = when (uiState.feedback) {
                            PinEntryFeedback.SUCCESS -> PIN_SUCCESS_COLOR
                            PinEntryFeedback.FAILURE -> MaterialTheme.colorScheme.error
                            PinEntryFeedback.NONE -> null
                        }
                    )

                    Spacer(modifier = Modifier.height(ShadowSpacing.md))

                    if (biometricOffered) {
                        ShadowButton(
                            text = "Unlock with fingerprint",
                            onClick = onBiometricUnlock,
                            variant = ShadowButtonVariant.SECONDARY,
                            enabled = !uiState.isVerifying && !uiState.isLockedOut,
                            modifier = Modifier.testTag("pin_biometric_unlock")
                        )
                        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    }
                    biometricNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                        Spacer(modifier = Modifier.height(ShadowSpacing.xs))
                    }

                    if (uiState.isLockedOut) {
                        Text(
                            text = "Too many attempts. Try again in ${uiState.lockoutSecondsRemaining}s.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pin_lockout_countdown")
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    } else {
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
                    }

                    ShadowButton(
                        text = "Unlock",
                        onClick = viewModel::onVerifyPressed,
                        enabled = canVerify,
                        modifier = Modifier.testTag("pin_entry_unlock")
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

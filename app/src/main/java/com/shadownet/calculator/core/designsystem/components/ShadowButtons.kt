package com.shadownet.calculator.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Minimum touch target for all interactive controls. */
val ShadowMinTouchTarget = 48.dp

/**
 * Button variants for the protected workspace. All variants enforce a 48 dp minimum
 * height and use theme semantic colors — never hardcoded colors.
 */
enum class ShadowButtonVariant { PRIMARY, SECONDARY, TEXT, DANGER }

@Composable
fun ShadowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ShadowButtonVariant = ShadowButtonVariant.PRIMARY,
    enabled: Boolean = true
) {
    val sizedModifier = modifier
        .fillMaxWidth()
        .heightIn(min = ShadowMinTouchTarget)

    when (variant) {
        ShadowButtonVariant.PRIMARY -> Button(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled
        ) { Text(text) }

        ShadowButtonVariant.SECONDARY -> OutlinedButton(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) { Text(text) }

        ShadowButtonVariant.TEXT -> TextButton(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled
        ) { Text(text, color = MaterialTheme.colorScheme.primary) }

        ShadowButtonVariant.DANGER -> Button(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) { Text(text) }
    }
}

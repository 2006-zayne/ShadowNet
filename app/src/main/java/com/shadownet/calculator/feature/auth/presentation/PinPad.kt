package com.shadownet.calculator.feature.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardBackspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.KeyEvent as AndroidKeyEvent
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.security.PinPolicy

/**
 * Shared PIN entry pad used by PIN setup (create/confirm) and PIN authentication.
 *
 * - Renders [maxDigits] masked dot indicators plus a 3-column numeric keypad with a
 *   Delete control. Digits are never displayed as text.
 * - Every key is a native clickable [Role.Button] node with a meaningful
 *   content description ("digit 1" … "digit 0", "Delete") and a >=48 dp target.
 * - The dot row exposes the entry length via [androidx.compose.ui.semantics.stateDescription]
 *   so the count is conveyed without relying on color.
 * - PIN digits themselves are never announced beyond the tapped key's own label.
 */
@Composable
fun PinPad(
    enteredDigitCount: Int,
    onDigitEntered: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxDigits: Int = PinPolicy.MAX_PIN_LENGTH,
    /** Overrides the filled-dot color (e.g. green/red verify feedback). */
    dotsColor: Color? = null
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ShadowSpacing.md)
    ) {
        PinCodeDots(
            enteredDigitCount = enteredDigitCount,
            maxDigits = maxDigits,
            filledColor = dotsColor
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
        ) {
            listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(null, "0", DELETE_SENTINEL)
            ).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                ) {
                    row.forEach { key ->
                        when (key) {
                            null -> Spacer(modifier = Modifier.weight(1f))
                            DELETE_SENTINEL -> PinDeleteKey(
                                onClick = onDelete,
                                enabled = enabled,
                                modifier = Modifier.weight(1f)
                            )
                            else -> PinDigitKey(
                                digit = key,
                                onClick = { onDigitEntered(key) },
                                enabled = enabled,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val DELETE_SENTINEL = "⌫"

/** Masked PIN-length indicator. Conveys count via semantics, never the digits. */
@Composable
private fun PinCodeDots(
    enteredDigitCount: Int,
    maxDigits: Int,
    filledColor: Color? = null
) {
    val countDescription = "$enteredDigitCount of $maxDigits digits entered"
    Row(
        modifier = Modifier
            .testTag("pin_dots")
            .semantics(mergeDescendants = true) {
                contentDescription = countDescription
                stateDescription = countDescription
            },
        horizontalArrangement = Arrangement.spacedBy(ShadowSpacing.xs)
    ) {
        repeat(maxDigits) { index ->
            val filled = index < enteredDigitCount
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(
                        if (filled) {
                            filledColor ?: MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                    .clearAndSetSemantics {}
            )
        }
    }
}

@Composable
private fun PinDigitKey(
    digit: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    PinKeySurface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.testTag("pin_key_$digit"),
        contentDescription = "digit $digit"
    ) {
        Text(
            text = digit,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
private fun PinDeleteKey(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    PinKeySurface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.testTag("pin_key_delete"),
        contentDescription = "Delete",
        containerColor = MaterialTheme.colorScheme.errorContainer
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardBackspace,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier
                .size(26.dp)
                .clearAndSetSemantics {}
        )
    }
}

@Composable
private fun PinKeySurface(
    onClick: () -> Unit,
    enabled: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ShadowMinTouchTarget * 1.4f)
            .clip(shape)
            .clickable(
                enabled = enabled,
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
            },
        shape = shape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.5f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = ShadowSpacing.sm),
            contentAlignment = Alignment.Center,
            content = { content() }
        )
    }
}

/**
 * Wraps PIN screens so hardware keyboard digits (0–9) and DEL/BACKSPACE drive the
 * same ViewModel handlers as touch keys. The wrapper is focusable so key events are
 * received even when no on-screen key holds focus; unhandled keys propagate normally.
 */
@Composable
fun PinKeyboardInput(
    enabled: Boolean,
    onDigitEntered: (String) -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (!enabled ||
                    event.nativeKeyEvent.action != AndroidKeyEvent.ACTION_DOWN
                ) {
                    return@onKeyEvent false
                }
                when (val keyCode = event.nativeKeyEvent.keyCode) {
                    in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> {
                        onDigitEntered((keyCode - AndroidKeyEvent.KEYCODE_0).toString())
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DEL -> {
                        onDelete()
                        true
                    }
                    else -> false
                }
            }
            .semantics {
                contentDescription = "PIN keypad"
            }
    ) {
        content()
        LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
        }
    }
}

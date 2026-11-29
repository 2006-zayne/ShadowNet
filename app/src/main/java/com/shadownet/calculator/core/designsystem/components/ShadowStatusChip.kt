package com.shadownet.calculator.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ShadowStatusTone
import com.shadownet.calculator.core.designsystem.theme.shadowStatusColors

/**
 * Status indicator for alert/journal/session states.
 *
 * Contract (published for Agents 04/05):
 * - Always renders a readable [label]; color is never the only signal.
 * - [tone] selects a frozen semantic pair via [shadowStatusColors].
 * - Non-interactive: it is a status display, not a button. Interactive status
 *   controls must be separate buttons/rows with their own 48 dp targets.
 * - TalkBack announces "Status: <label>" so the tone is not required to
 *   understand the state.
 */
@Composable
fun ShadowStatusChip(
    label: String,
    tone: ShadowStatusTone,
    modifier: Modifier = Modifier
) {
    // shadowStatusColors() takes an explicit isDark flag. Derive it from the active
    // color scheme rather than isSystemInDarkTheme() so forced LIGHT/DARK theme
    // modes (privacy settings) are respected: dark schemes use a light onSurface.
    val isDark = MaterialTheme.colorScheme.onSurface.luminance() > 0.5f
    val (container, content) = shadowStatusColors(tone, isDark)

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Status: $label"
        },
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(
                    horizontal = ShadowSpacing.sm,
                    vertical = ShadowSpacing.xxs
                )
                .clearAndSetSemantics { }
        )
    }
}

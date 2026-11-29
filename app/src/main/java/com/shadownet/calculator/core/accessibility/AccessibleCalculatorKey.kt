package com.shadownet.calculator.core.accessibility

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * Reusable accessible calculator key.
 *
 * Uses native Compose semantics and a native click action:
 * - a meaningful accessibility name,
 * - button role,
 * - optional toggle state description,
 * - a minimum 48 dp interactive target,
 * - a single focusable clickable node.
 *
 * Do not add custom accessibility overlays or gesture-only actions around this component.
 * Long-click actions are intentionally not exposed in WP1 because no calculator action is
 * currently a long-click action; a future long-click must declare matching semantics.
 */
@Composable
fun AccessibleCalculatorKey(
    accessibleName: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape,
    stateDescription: String? = null,
    testTag: String? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tagModifier = if (testTag.isNullOrBlank()) Modifier else Modifier.testTag(testTag)
    val keyModifier = modifier
        .minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(
            enabled = enabled,
            onClickLabel = accessibleName,
            role = Role.Button,
            onClick = onClick
        )
        .then(tagModifier)
        .semantics(mergeDescendants = true) {
            contentDescription = accessibleName
            role = Role.Button
            if (!stateDescription.isNullOrBlank()) {
                this.stateDescription = stateDescription
            }
        }

    Surface(
        modifier = keyModifier,
        shape = shape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

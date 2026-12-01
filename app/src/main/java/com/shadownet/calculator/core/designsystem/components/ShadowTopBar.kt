package com.shadownet.calculator.core.designsystem.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.size
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/**
 * Standard top app bar for protected Shadow Net screens.
 *
 * Contract (published for Agents 02/04/05):
 * - [title] is announced as the pane title for screen readers.
 * - [onBack] renders a leading back arrow when non-null; callers decide whether a
 *   destination needs back navigation (the workspace dashboard does not).
 * - [onLock] renders a trailing lock action (icon button, 48 dp target) that the
 *   host wires to the session authority's `lock()`. Pass `null` on screens where
 *   locking is not appropriate (e.g. the auth screen itself).
 * - [actions] is an optional trailing slot for additional controls; it is placed
 *   before the lock action so the lock action is always the last control.
 *
 * Colors come from [MaterialTheme] only. The bar consumes the status-bar inset via
 * [TopAppBarDefaults.windowInsets]; hosts should place it in a `Scaffold` topBar
 * slot or apply matching insets themselves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShadowTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onLock: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { paneTitle = title }
            )
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(ShadowMinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }
        },
        actions = {
            actions()
            if (onLock != null) {
                IconButton(
                    onClick = onLock,
                    modifier = Modifier.size(ShadowMinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Lock private space"
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

package com.shadownet.calculator.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics

/**
 * Standard scaffold for every protected (post-PIN) screen.
 *
 * Wraps [Scaffold] with the shared [ShadowTopBar] so all private pages get the
 * same accessible back button, pane-titled header, lock action and consistent
 * colors. Edge-to-edge safe areas are handled by the platform insets:
 *
 * - The top bar consumes the status bar / display-cutout inset.
 * - [bottomBar] content is padded by `max(IME, navigation bar)` so primary
 *   actions stay reachable above the keyboard and never hide under gesture or
 *   three-button navigation.
 * - [content] receives the [PaddingValues] produced by the scaffold; callers
 *   must apply it (typically `Modifier.padding(innerPadding)`) and add
 *   `imePadding()` inside scrollable form content where text fields exist.
 *
 * [paneTitle] defaults to [title] and is announced by screen readers.
 */
@Composable
fun ProtectedScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onLock: (() -> Unit)? = null,
    paneTitle: String = title,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: (@Composable () -> Unit)? = null,
    floatingActionButton: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .semantics { this.paneTitle = paneTitle },
        topBar = {
            ShadowTopBar(
                title = title,
                onBack = onBack,
                onLock = onLock,
                actions = actions
            )
        },
        bottomBar = {
            bottomBar?.let { bar ->
                Box(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.ime.union(WindowInsets.navigationBars)
                    )
                ) {
                    bar()
                }
            }
        },
        floatingActionButton = { floatingActionButton?.invoke() },
        containerColor = containerColor
    ) { innerPadding ->
        content(innerPadding)
    }
}

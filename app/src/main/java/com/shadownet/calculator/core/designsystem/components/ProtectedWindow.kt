package com.shadownet.calculator.core.designsystem.components

import android.app.Activity
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Applies FLAG_SECURE to the host window while [enabled] content is composed.
 *
 * Use on every protected screen root so protected content is excluded from
 * screenshots, screen recording and the recents thumbnail while visible. The flag
 * is removed when the last protected composable leaves composition, so the public
 * calculator is unaffected.
 *
 * Ownership: both the navigation guard and feature screens may apply this effect.
 * Acquisition is reference-counted per [Window] so one effect leaving composition
 * (e.g. during protected-to-protected navigation) cannot clear protection while
 * another protected surface is still active.
 *
 * Limitation: FLAG_SECURE does not prevent a camera photographing the physical
 * screen and does not stop all accessibility services from reading semantics.
 * It is one layer of the protected-screen policy, not a guarantee.
 */
@Composable
fun ProtectedWindowEffect(enabled: Boolean = true) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val window = (view.context as? Activity)?.window
        if (enabled && window != null) {
            acquire(window)
        }
        onDispose {
            if (enabled && window != null) {
                release(window)
            }
        }
    }
}

private val windowSecureCounts = mutableMapOf<Window, Int>()

private fun acquire(window: Window) {
    val count = (windowSecureCounts[window] ?: 0) + 1
    windowSecureCounts[window] = count
    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
}

private fun release(window: Window) {
    val count = (windowSecureCounts[window] ?: 1) - 1
    if (count <= 0) {
        windowSecureCounts.remove(window)
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        windowSecureCounts[window] = count
    }
}

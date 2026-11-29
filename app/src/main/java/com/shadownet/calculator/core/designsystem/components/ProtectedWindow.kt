package com.shadownet.calculator.core.designsystem.components

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Applies FLAG_SECURE to the host window while [enabled] content is composed.
 *
 * Use on every protected screen root so protected content is excluded from
 * screenshots, screen recording and the recents thumbnail while visible. The flag
 * is removed when the composable leaves composition, so the public calculator is
 * unaffected.
 *
 * Limitation: FLAG_SECURE does not prevent a camera photographing the physical
 * screen and does not stop all accessibility services from reading semantics.
 * It is one layer of the protected-screen policy, not a guarantee.
 */
@Composable
fun ProtectedWindowEffect(enabled: Boolean = true) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        if (enabled) {
            view.context.let { ctx ->
                (ctx as? android.app.Activity)?.window?.addFlags(
                    WindowManager.LayoutParams.FLAG_SECURE
                )
            }
        }
        onDispose {
            if (enabled) {
                (view.context as? android.app.Activity)?.window?.clearFlags(
                    WindowManager.LayoutParams.FLAG_SECURE
                )
            }
        }
    }
}

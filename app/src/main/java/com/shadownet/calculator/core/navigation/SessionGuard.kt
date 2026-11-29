package com.shadownet.calculator.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.shadownet.calculator.core.security.SessionState

/**
 * Navigation guard contract for protected destinations.
 *
 * Every protected route must wrap its content in [RequireSession] (or the NavHost
 * equivalent that consults [SessionState] before composing). This composable is the
 * reference implementation of the guard semantics:
 *
 * - LOCKED → invoke [onRequireAuth] once and render nothing sensitive.
 * - UNLOCKED → render [content].
 *
 * The guard is UI-level defense in depth. Real protection is enforced because
 * protected ViewModels/repositories are only reachable through routes that pass this
 * guard AND because session state is process-scoped (see SessionManager).
 */
@Composable
fun RequireSession(
    sessionState: SessionState,
    onRequireAuth: () -> Unit,
    content: @Composable () -> Unit
) {
    when (sessionState) {
        SessionState.UNLOCKED -> content()
        SessionState.LOCKED -> {
            LaunchedEffect(Unit) { onRequireAuth() }
            // Render nothing sensitive while locked.
        }
    }
}

package com.shadownet.calculator.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowButton
import com.shadownet.calculator.core.designsystem.components.ShadowButtonVariant
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.navigation.NavArgs
import com.shadownet.calculator.core.navigation.RequireSession
import com.shadownet.calculator.core.navigation.ShadowNetRoutes
import com.shadownet.calculator.feature.auth.presentation.PinEntryScreen
import com.shadownet.calculator.feature.auth.presentation.PinEntryViewModel
import com.shadownet.calculator.feature.auth.presentation.PinSetupScreen
import com.shadownet.calculator.feature.auth.presentation.PinSetupViewModel
import com.shadownet.calculator.feature.calculator.presentation.CalculatorScreen
import com.shadownet.calculator.feature.calculator.presentation.CalculatorViewModel

/**
 * Single-activity host for Shadow Net.
 *
 * Owns the single NavHost, the RequireSession wiring for every protected route and
 * the activity-level interaction hook that feeds the session idle timer. The public
 * calculator is the start destination; PIN setup and PIN entry are reachable without
 * a session; every other route is guarded.
 */
class MainActivity : ComponentActivity() {

    private val dependencies
        get() = (application as ShadowNetApplication).dependencies

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            CompositionLocalProvider(LocalAppDependencies provides dependencies) {
                ShadowNetNavHost(dependencies = dependencies)
            }
        }
    }

    /**
     * Any user interaction (touch, key press, generic motion) refreshes the
     * 180 s idle-session policy. No-op while LOCKED.
     */
    override fun onUserInteraction() {
        dependencies.sessionManager.noteUserInteraction()
        super.onUserInteraction()
    }
}

private val PROTECTED_ROUTES = setOf(
    ShadowNetRoutes.WORKSPACE,
    ShadowNetRoutes.CONTACTS,
    ShadowNetRoutes.CONTACT_EDIT,
    ShadowNetRoutes.ALERT_SETUP,
    ShadowNetRoutes.ALERT_CONFIRM,
    ShadowNetRoutes.ALERT_STATUS,
    ShadowNetRoutes.JOURNAL,
    ShadowNetRoutes.JOURNAL_DETAIL,
    ShadowNetRoutes.RESOURCES,
    ShadowNetRoutes.PRIVACY
)

@Composable
private fun ShadowNetNavHost(dependencies: AppDependencies) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = ShadowNetRoutes.START_DESTINATION
    ) {
        // --- Public calculator (start destination) ---
        composable(ShadowNetRoutes.CALCULATOR) {
            val viewModel: CalculatorViewModel = viewModel(
                factory = remember {
                    CalculatorViewModelFactory(dependencies.calculatorHistoryRepository)
                }
            )
            CalculatorScreen(
                viewModel = viewModel,
                onOpenPrivateSpace = {
                    // Doc 09: enrolled -> AUTH, unenrolled -> PIN_SETUP.
                    val route = if (dependencies.pinCredentialStore.isEnrolled) {
                        ShadowNetRoutes.AUTH
                    } else {
                        ShadowNetRoutes.PIN_SETUP
                    }
                    navController.navigate(route)
                }
            )
        }

        // --- PIN onboarding (reachable without a session) ---
        // PIN_CONFIRM is handled inside PinSetupScreen's step machine; the route is
        // registered so the frozen route table resolves, and lands on CREATE.
        composable(ShadowNetRoutes.PIN_SETUP) {
            PinSetupDestination(navController)
        }
        composable(ShadowNetRoutes.PIN_CONFIRM) {
            PinSetupDestination(navController)
        }

        // --- Authentication gate ---
        composable(ShadowNetRoutes.AUTH) {
            PinEntryDestination(navController)
        }

        // --- Protected destinations ---
        // TEMPORARY (Agent 02): feature screens are delivered by Agents 03–05 and
        // registered by Agent 06. Each route below already enforces RequireSession +
        // ProtectedWindowEffect and shows an honest pending placeholder so the guard
        // contract is exercised end-to-end before integration.
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.WORKSPACE,
            title = "Private space"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.CONTACTS,
            title = "Trusted contacts"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.CONTACT_EDIT,
            title = "Contact editor",
            arguments = listOf(optionalStringArg(NavArgs.CONTACT_ID))
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.ALERT_SETUP,
            title = "Send alert"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.ALERT_CONFIRM,
            title = "Review alert"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.ALERT_STATUS,
            title = "Alert status",
            arguments = listOf(optionalStringArg(NavArgs.ALERT_ID))
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.JOURNAL,
            title = "Incident journal"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.JOURNAL_DETAIL,
            title = "Journal entry",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.RESOURCES,
            title = "Support resources"
        )
        guardedPlaceholder(
            navController = navController,
            dependencies = dependencies,
            route = ShadowNetRoutes.PRIVACY,
            title = "Privacy settings"
        )
    }
}

private fun optionalStringArg(key: String): androidx.navigation.NamedNavArgument =
    navArgument(key) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    }

/** Explicit lock action shared by protected surfaces: leave to calculator, then lock. */
private fun lockAndReturnToCalculator(navController: NavController, dependencies: AppDependencies) {
    navController.navigate(ShadowNetRoutes.CALCULATOR) {
        popUpTo(ShadowNetRoutes.CALCULATOR) { inclusive = true }
    }
    dependencies.sessionManager.lock()
}

/** "Return to calculator" used by auth/setup surfaces; preserves the calculator VM. */
private fun returnToCalculator(navController: NavController) {
    if (!navController.popBackStack(ShadowNetRoutes.CALCULATOR, inclusive = false)) {
        navController.navigate(ShadowNetRoutes.CALCULATOR) {
            popUpTo(0) { inclusive = true }
        }
    }
}

@Composable
private fun PinSetupDestination(navController: NavController) {
    val dependencies = LocalAppDependencies.current
    val viewModel: PinSetupViewModel = viewModel(
        factory = remember {
            viewModelFactory {
                initializer { PinSetupViewModel(dependencies.pinCredentialStore) }
            }
        }
    )
    PinSetupScreen(
        viewModel = viewModel,
        onSetupComplete = { navController.navigate(ShadowNetRoutes.AUTH) },
        onReturnToCalculator = { returnToCalculator(navController) }
    )
}

@Composable
private fun PinEntryDestination(navController: NavController) {
    val dependencies = LocalAppDependencies.current
    val viewModel: PinEntryViewModel = viewModel(
        factory = remember {
            viewModelFactory {
                initializer {
                    PinEntryViewModel(
                        pinCredentialStore = dependencies.pinCredentialStore,
                        authThrottleStore = dependencies.authThrottleStore,
                        sessionManager = dependencies.sessionManager
                    )
                }
            }
        }
    )
    PinEntryScreen(
        viewModel = viewModel,
        sessionState = dependencies.sessionManager.state,
        onAuthenticated = {
            val previousRoute =
                navController.previousBackStackEntry?.destination?.route
            if (previousRoute != null && previousRoute in PROTECTED_ROUTES) {
                // Guard redirected an interrupted protected destination: pop back to it.
                navController.popBackStack()
            } else {
                // Fresh entry (calculator or setup): land on the workspace.
                navController.navigate(ShadowNetRoutes.WORKSPACE) {
                    popUpTo(ShadowNetRoutes.CALCULATOR)
                }
            }
        },
        onReturnToCalculator = { returnToCalculator(navController) }
    )
}

/**
 * Registers one protected route wrapped in [RequireSession] + [ProtectedWindowEffect].
 * While Agents 03–05 deliver their screens this renders [TemporaryProtectedPlaceholder];
 * Agent 06 replaces the placeholder call with the real screen at integration.
 */
private fun NavGraphBuilder.guardedPlaceholder(
    navController: NavController,
    dependencies: AppDependencies,
    route: String,
    title: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList()
) {
    composable(route, arguments = arguments) {
        val sessionState by dependencies.sessionManager.state.collectAsState()
        RequireSession(
            sessionState = sessionState,
            onRequireAuth = {
                // Only redirect when a protected destination is actually on top;
                // avoids redirect loops while the calculator or auth is showing.
                val current = navController.currentBackStackEntry?.destination?.route
                if (current != null &&
                    current != ShadowNetRoutes.CALCULATOR &&
                    current != ShadowNetRoutes.AUTH
                ) {
                    navController.navigate(ShadowNetRoutes.AUTH) { launchSingleTop = true }
                }
            }
        ) {
            ProtectedWindowEffect()
            TemporaryProtectedPlaceholder(
                title = title,
                onLock = { lockAndReturnToCalculator(navController, dependencies) }
            )
        }
    }
}

/**
 * TEMPORARY integration placeholder (Agent 02). Rendered only inside RequireSession,
 * so unauthorized users never see it. Agent 06 removes this composable and wires the
 * real feature screens delivered by Agents 03–05.
 */
@Composable
private fun TemporaryProtectedPlaceholder(
    title: String,
    onLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    ShadowNetTheme {
        androidx.compose.foundation.layout.Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp)
                .semantics { paneTitle = title }
        ) {
            androidx.compose.material3.Text(
                text = title,
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge
            )
            androidx.compose.material3.Text(
                text = "This private area is being integrated and is not available yet.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
            androidx.compose.foundation.layout.Spacer(
                modifier = Modifier.weight(1f)
            )
            ShadowButton(
                text = "Lock",
                onClick = onLock,
                variant = ShadowButtonVariant.DANGER
            )
        }
    }
}

package com.shadownet.calculator.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.navigation.NavArgs
import com.shadownet.calculator.core.security.BiometricAvailability
import com.shadownet.calculator.core.navigation.RequireSession
import com.shadownet.calculator.core.navigation.ShadowNetRoutes
import com.shadownet.calculator.feature.alerts.presentation.AlertConfirmScreen
import com.shadownet.calculator.feature.alerts.presentation.AlertConfirmViewModel
import com.shadownet.calculator.feature.alerts.presentation.AlertSetupScreen
import com.shadownet.calculator.feature.alerts.presentation.AlertSetupViewModel
import com.shadownet.calculator.feature.alerts.presentation.AlertStatusScreen
import com.shadownet.calculator.feature.alerts.presentation.AlertStatusViewModel
import com.shadownet.calculator.feature.auth.presentation.PinEntryScreen
import com.shadownet.calculator.feature.auth.presentation.PinEntryViewModel
import com.shadownet.calculator.feature.auth.presentation.PinSetupScreen
import com.shadownet.calculator.feature.auth.presentation.PinSetupViewModel
import com.shadownet.calculator.feature.calculator.presentation.CalculatorScreen
import com.shadownet.calculator.feature.calculator.presentation.CalculatorViewModel
import com.shadownet.calculator.feature.contacts.presentation.ContactEditorScreen
import com.shadownet.calculator.feature.contacts.presentation.ContactEditorViewModel
import com.shadownet.calculator.feature.contacts.presentation.ContactsScreen
import com.shadownet.calculator.feature.contacts.presentation.ContactsViewModel
import com.shadownet.calculator.feature.evidence.presentation.AudioRecordScreen
import com.shadownet.calculator.feature.evidence.presentation.AudioRecordViewModel
import com.shadownet.calculator.feature.evidence.presentation.CapturePhotoScreen
import com.shadownet.calculator.feature.evidence.presentation.CapturePhotoViewModel
import com.shadownet.calculator.feature.evidence.presentation.CaptureVideoScreen
import com.shadownet.calculator.feature.evidence.presentation.CaptureVideoViewModel
import com.shadownet.calculator.feature.evidence.presentation.EvidenceDetailScreen
import com.shadownet.calculator.feature.evidence.presentation.EvidenceDetailViewModel
import com.shadownet.calculator.feature.evidence.presentation.EvidenceVaultScreen
import com.shadownet.calculator.feature.evidence.presentation.EvidenceVaultViewModel
import com.shadownet.calculator.feature.journal.presentation.EntryEditorScreen
import com.shadownet.calculator.feature.journal.presentation.EntryEditorViewModel
import com.shadownet.calculator.feature.journal.presentation.JournalDetailScreen
import com.shadownet.calculator.feature.journal.presentation.JournalDetailViewModel
import com.shadownet.calculator.feature.journal.presentation.JournalScreen
import com.shadownet.calculator.feature.journal.presentation.JournalViewModel
import com.shadownet.calculator.feature.privacy.presentation.PrivacyScreen
import com.shadownet.calculator.feature.privacy.presentation.PrivacyViewModel
import com.shadownet.calculator.feature.resources.presentation.ResourcesScreen
import com.shadownet.calculator.feature.resources.presentation.ResourcesViewModel
import com.shadownet.calculator.feature.workspace.presentation.WorkspaceScreen
import com.shadownet.calculator.feature.workspace.presentation.WorkspaceViewModel
import com.shadownet.calculator.feature.workspace.presentation.WorkspaceViewModelFactory

/**
 * Single-activity host for Shadow Net.
 *
 * Owns the single NavHost, the RequireSession wiring for every protected route and
 * the activity-level interaction hook that feeds the session idle timer. The public
 * calculator is the start destination; PIN setup and PIN entry are reachable without
 * a session; every other route is guarded.
 */
class MainActivity : FragmentActivity() {

    private val dependencies
        get() = (application as ShadowNetApplication).dependencies

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After process death the task may restore a back stack containing a
        // protected route; with a locked session the guard would surface the
        // lock screen. On a cold process start always land on the calculator.
        // The companion flag survives config changes but resets per process.
        val coldProcessStart = savedInstanceState != null &&
            !ShadowNetApplication.activityHasRun
        ShadowNetApplication.activityHasRun = true
        enableEdgeToEdge()

        setContent {
            CompositionLocalProvider(LocalAppDependencies provides dependencies) {
                val themeMode by dependencies.themePreferenceStore.mode.collectAsState()
                CompositionLocalProvider(LocalThemeMode provides themeMode) {
                    ShadowNetNavHost(
                        dependencies = dependencies,
                        resetToCalculatorOnStart = coldProcessStart
                    )
                }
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
    ShadowNetRoutes.JOURNAL_EDITOR,
    ShadowNetRoutes.RESOURCES,
    ShadowNetRoutes.PRIVACY,
    ShadowNetRoutes.EVIDENCE,
    ShadowNetRoutes.EVIDENCE_DETAIL,
    ShadowNetRoutes.EVIDENCE_CAPTURE_PHOTO,
    ShadowNetRoutes.EVIDENCE_CAPTURE_VIDEO,
    ShadowNetRoutes.EVIDENCE_RECORD_AUDIO
)

@Composable
private fun ShadowNetNavHost(
    dependencies: AppDependencies,
    resetToCalculatorOnStart: Boolean = false
) {
    val navController = rememberNavController()

    if (resetToCalculatorOnStart) {
        // Runs before the restored destinations' guard effects: clears any
        // restored protected/auth entries so the calculator is the only screen.
        LaunchedEffect(Unit) {
            navController.navigate(ShadowNetRoutes.CALCULATOR) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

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

        // --- Protected workspace (Agent 03) ---
        composable(ShadowNetRoutes.WORKSPACE) {
            GuardedDestination(navController, dependencies) {
                val viewModel: WorkspaceViewModel = viewModel(
                    factory = remember {
                        WorkspaceViewModelFactory(
                            trustedContactRepository = dependencies.trustedContactRepository,
                            incidentJournalRepository = dependencies.incidentJournalRepository,
                            pendingAlertStore = dependencies.pendingAlertStore,
                            evidenceRepository = dependencies.evidenceRepository
                        )
                    }
                )
                WorkspaceScreen(
                    viewModel = viewModel,
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onNavigateToContacts = { navController.navigate(ShadowNetRoutes.CONTACTS) },
                    onNavigateToAlertSetup = { navController.navigate(ShadowNetRoutes.ALERT_SETUP) },
                    onNavigateToAlertStatus = { navController.navigate(ShadowNetRoutes.ALERT_STATUS) },
                    onNavigateToJournal = { navController.navigate(ShadowNetRoutes.JOURNAL) },
                    onNavigateToResources = { navController.navigate(ShadowNetRoutes.RESOURCES) },
                    onNavigateToPrivacy = { navController.navigate(ShadowNetRoutes.PRIVACY) },
                    onNavigateToEvidence = { navController.navigate(ShadowNetRoutes.EVIDENCE) },
                    onCapturePhoto = {
                        navController.navigate(ShadowNetRoutes.EVIDENCE_CAPTURE_PHOTO)
                    },
                    onCaptureVideo = {
                        navController.navigate(ShadowNetRoutes.EVIDENCE_CAPTURE_VIDEO)
                    },
                    onRecordAudio = {
                        navController.navigate(ShadowNetRoutes.EVIDENCE_RECORD_AUDIO)
                    },
                    onImportFiles = {
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE}?${NavArgs.AUTO_IMPORT}=true"
                        )
                    }
                )
            }
        }

        // --- Trusted contacts (Agent 04) ---
        composable(ShadowNetRoutes.CONTACTS) {
            GuardedDestination(navController, dependencies) {
                val viewModel: ContactsViewModel = viewModel(
                    factory = remember {
                        viewModelFactory {
                            initializer {
                                ContactsViewModel(dependencies.trustedContactRepository)
                            }
                        }
                    }
                )
                ContactsScreen(
                    viewModel = viewModel,
                    onAddContact = { navController.navigate(ShadowNetRoutes.CONTACT_EDIT) },
                    onEditContact = { contactId ->
                        navController.navigate(
                            "${ShadowNetRoutes.CONTACT_EDIT}?${NavArgs.CONTACT_ID}=$contactId"
                        )
                    },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.CONTACT_EDIT}?${NavArgs.CONTACT_ID}={${NavArgs.CONTACT_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.CONTACT_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val contactId = backStackEntry.arguments?.getString(NavArgs.CONTACT_ID)
                val viewModel: ContactEditorViewModel = viewModel(
                    factory = remember(contactId) {
                        viewModelFactory {
                            initializer {
                                ContactEditorViewModel(
                                    contactId = contactId,
                                    repository = dependencies.trustedContactRepository
                                )
                            }
                        }
                    }
                )
                ContactEditorScreen(
                    viewModel = viewModel,
                    onDone = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }

        // --- Alert workflow (Agent 04) ---
        composable(ShadowNetRoutes.ALERT_SETUP) {
            GuardedDestination(navController, dependencies) {
                val viewModel: AlertSetupViewModel = viewModel(
                    factory = remember {
                        viewModelFactory {
                            initializer {
                                AlertSetupViewModel(
                                    trustedContacts = dependencies.trustedContactRepository,
                                    alertStore = dependencies.pendingAlertStore
                                )
                            }
                        }
                    }
                )
                AlertSetupScreen(
                    viewModel = viewModel,
                    onReviewReady = { alertId ->
                        navController.navigate(
                            "${ShadowNetRoutes.ALERT_CONFIRM}?${NavArgs.ALERT_ID}=$alertId"
                        )
                    },
                    onManageContacts = { navController.navigate(ShadowNetRoutes.CONTACTS) },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.ALERT_CONFIRM}?${NavArgs.ALERT_ID}={${NavArgs.ALERT_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ALERT_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val alertId = backStackEntry.arguments?.getString(NavArgs.ALERT_ID) ?: ""
                val viewModel: AlertConfirmViewModel = viewModel(
                    factory = remember(alertId) {
                        viewModelFactory {
                            initializer {
                                AlertConfirmViewModel(
                                    alertId = alertId,
                                    alertStore = dependencies.pendingAlertStore,
                                    transport = dependencies.simulatedAlertTransport,
                                    workflow = dependencies.alertWorkflow
                                )
                            }
                        }
                    }
                )
                AlertConfirmScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onDispatched = { dispatchedId ->
                        navController.navigate(
                            "${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}=$dispatchedId"
                        ) {
                            popUpTo(ShadowNetRoutes.ALERT_SETUP)
                        }
                    },
                    onCancelled = { cancelledId ->
                        navController.navigate(
                            "${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}=$cancelledId"
                        )
                    },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}={${NavArgs.ALERT_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ALERT_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val alertId = backStackEntry.arguments?.getString(NavArgs.ALERT_ID)
                val viewModel: AlertStatusViewModel = viewModel(
                    factory = remember(alertId) {
                        viewModelFactory {
                            initializer {
                                AlertStatusViewModel(
                                    alertId = alertId,
                                    alertStore = dependencies.pendingAlertStore,
                                    transport = dependencies.simulatedAlertTransport,
                                    workflow = dependencies.alertWorkflow
                                )
                            }
                        }
                    }
                )
                AlertStatusScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }

        // --- Incident journal (Agent 05) ---
        composable(ShadowNetRoutes.JOURNAL) {
            GuardedDestination(navController, dependencies) {
                val viewModel: JournalViewModel = viewModel(
                    factory = remember {
                        JournalViewModel.factory(dependencies.incidentJournalRepository)
                    }
                )
                JournalScreen(
                    viewModel = viewModel,
                    onOpenEntry = { entryId ->
                        navController.navigate(
                            "${ShadowNetRoutes.JOURNAL_DETAIL}?${NavArgs.ENTRY_ID}=$entryId"
                        )
                    },
                    onNewEntry = { navController.navigate(ShadowNetRoutes.JOURNAL_EDITOR) },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.JOURNAL_DETAIL}?${NavArgs.ENTRY_ID}={${NavArgs.ENTRY_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val entryId = backStackEntry.arguments?.getString(NavArgs.ENTRY_ID) ?: ""
                val viewModel: JournalDetailViewModel = viewModel(
                    factory = remember(entryId) {
                        JournalDetailViewModel.factory(
                            entryId = entryId,
                            repository = dependencies.incidentJournalRepository,
                            evidenceRepository = dependencies.evidenceRepository
                        )
                    }
                )
                JournalDetailScreen(
                    viewModel = viewModel,
                    onEdit = { editedId ->
                        navController.navigate(
                            "${ShadowNetRoutes.JOURNAL_EDITOR}?${NavArgs.ENTRY_ID}=$editedId"
                        )
                    },
                    onDeleted = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onOpenEvidence = { evidenceId ->
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE_DETAIL}?${NavArgs.EVIDENCE_ID}=$evidenceId"
                        )
                    }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.JOURNAL_EDITOR}?${NavArgs.ENTRY_ID}={${NavArgs.ENTRY_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val entryId = backStackEntry.arguments?.getString(NavArgs.ENTRY_ID)
                val viewModel: EntryEditorViewModel = viewModel(
                    factory = remember(entryId) {
                        EntryEditorViewModel.factory(
                            entryId = entryId,
                            repository = dependencies.incidentJournalRepository,
                            evidenceRepository = dependencies.evidenceRepository
                        )
                    }
                )
                EntryEditorScreen(
                    viewModel = viewModel,
                    onSaved = { navController.popBackStack() },
                    onCancel = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onCapturePhoto = { journalEntryId ->
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE_CAPTURE_PHOTO}?" +
                                "${NavArgs.ENTRY_ID}=$journalEntryId"
                        )
                    },
                    onCaptureVideo = { journalEntryId ->
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE_CAPTURE_VIDEO}?" +
                                "${NavArgs.ENTRY_ID}=$journalEntryId"
                        )
                    },
                    onRecordAudio = { journalEntryId ->
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE_RECORD_AUDIO}?" +
                                "${NavArgs.ENTRY_ID}=$journalEntryId"
                        )
                    }
                )
            }
        }

        // --- Support resources (Agent 05) ---
        composable(ShadowNetRoutes.RESOURCES) {
            GuardedDestination(navController, dependencies) {
                val viewModel: ResourcesViewModel = viewModel(
                    factory = remember {
                        ResourcesViewModel.factory(dependencies.supportResourceRepository)
                    }
                )
                ResourcesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }

        // --- Privacy settings (Agent 05) ---
        composable(ShadowNetRoutes.PRIVACY) {
            GuardedDestination(navController, dependencies) {
                val viewModel: PrivacyViewModel = viewModel(
                    factory = remember {
                        PrivacyViewModel.factory(
                            appDataController = dependencies.appDataController,
                            themeGateway = dependencies.themePreferenceGateway,
                            pinCredentialStore = dependencies.pinCredentialStore,
                            // The wipe locks the session first, which navigates
                            // away and can clear this ViewModel — run it on the
                            // application scope so deletion always completes.
                            deletionScope = dependencies.appScope,
                            onPrivateDataWiped = {
                                navigateToCalculatorOnMain(navController)
                            },
                            biometricFeature = dependencies.biometricFeature
                        )
                    }
                )
                PrivacyScreen(
                    viewModel = viewModel,
                    onDeletedAllPrivateData = {
                        navigateToCalculatorOnMain(navController)
                    },
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) }
                )
            }
        }

        // --- Evidence vault (SNET-07) ---
        composable(
            route = "${ShadowNetRoutes.EVIDENCE}?${NavArgs.AUTO_IMPORT}={${NavArgs.AUTO_IMPORT}}",
            arguments = listOf(optionalStringArg(NavArgs.AUTO_IMPORT))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val autoImport = backStackEntry.arguments
                    ?.getString(NavArgs.AUTO_IMPORT) == "true"
                val viewModel: EvidenceVaultViewModel = viewModel(
                    factory = remember {
                        viewModelFactory {
                            initializer {
                                EvidenceVaultViewModel(dependencies.evidenceRepository)
                            }
                        }
                    }
                )
                EvidenceVaultScreen(
                    viewModel = viewModel,
                    autoImportFiles = autoImport,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onOpenEvidence = { evidenceId ->
                        navController.navigate(
                            "${ShadowNetRoutes.EVIDENCE_DETAIL}?${NavArgs.EVIDENCE_ID}=$evidenceId"
                        )
                    },
                    onCapturePhoto = { navController.navigate(ShadowNetRoutes.EVIDENCE_CAPTURE_PHOTO) },
                    onCaptureVideo = { navController.navigate(ShadowNetRoutes.EVIDENCE_CAPTURE_VIDEO) },
                    onRecordAudio = { navController.navigate(ShadowNetRoutes.EVIDENCE_RECORD_AUDIO) }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.EVIDENCE_DETAIL}?${NavArgs.EVIDENCE_ID}={${NavArgs.EVIDENCE_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.EVIDENCE_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val evidenceId = backStackEntry.arguments?.getString(NavArgs.EVIDENCE_ID) ?: ""
                val viewModel: EvidenceDetailViewModel = viewModel(
                    factory = remember(evidenceId) {
                        EvidenceDetailViewModel.factory(
                            evidenceId = evidenceId,
                            repository = dependencies.evidenceRepository,
                            journalRepository = dependencies.incidentJournalRepository
                        )
                    }
                )
                EvidenceDetailScreen(
                    viewModel = viewModel,
                    repository = dependencies.evidenceRepository,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onDeleted = { navController.popBackStack() }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.EVIDENCE_CAPTURE_PHOTO}?${NavArgs.ENTRY_ID}={${NavArgs.ENTRY_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val journalEntryId = backStackEntry.arguments?.getString(NavArgs.ENTRY_ID)
                val viewModel: CapturePhotoViewModel = viewModel(
                    factory = remember(journalEntryId) {
                        viewModelFactory {
                            initializer {
                                CapturePhotoViewModel(
                                    repository = dependencies.evidenceRepository,
                                    journalEntryId = journalEntryId
                                )
                            }
                        }
                    }
                )
                CapturePhotoScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.EVIDENCE_CAPTURE_VIDEO}?${NavArgs.ENTRY_ID}={${NavArgs.ENTRY_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val journalEntryId = backStackEntry.arguments?.getString(NavArgs.ENTRY_ID)
                val viewModel: CaptureVideoViewModel = viewModel(
                    factory = remember(journalEntryId) {
                        viewModelFactory {
                            initializer {
                                CaptureVideoViewModel(
                                    repository = dependencies.evidenceRepository,
                                    journalEntryId = journalEntryId
                                )
                            }
                        }
                    }
                )
                CaptureVideoScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
        composable(
            route = "${ShadowNetRoutes.EVIDENCE_RECORD_AUDIO}?${NavArgs.ENTRY_ID}={${NavArgs.ENTRY_ID}}",
            arguments = listOf(optionalStringArg(NavArgs.ENTRY_ID))
        ) { backStackEntry ->
            GuardedDestination(navController, dependencies) {
                val journalEntryId = backStackEntry.arguments?.getString(NavArgs.ENTRY_ID)
                val viewModel: AudioRecordViewModel = viewModel(
                    factory = remember(journalEntryId) {
                        viewModelFactory {
                            initializer {
                                AudioRecordViewModel(
                                    repository = dependencies.evidenceRepository,
                                    journalEntryId = journalEntryId
                                )
                            }
                        }
                    }
                )
                AudioRecordScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onLock = { lockAndReturnToCalculator(navController, dependencies) },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun optionalStringArg(key: String): androidx.navigation.NamedNavArgument =
    navArgument(key) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    }

/**
 * Wraps one protected destination in [RequireSession] + [ProtectedWindowEffect].
 * While the session is LOCKED nothing sensitive composes and the guard routes to
 * AUTH; [ProtectedWindowEffect] is reference-counted so feature screens that also
 * apply it cannot clear protection early.
 */
@Composable
private fun GuardedDestination(
    navController: NavController,
    dependencies: AppDependencies,
    content: @Composable () -> Unit
) {
    val sessionState by dependencies.sessionManager.state.collectAsState()
    RequireSession(
        sessionState = sessionState,
        onRequireAuth = {
            // Only redirect when a protected destination is actually on top;
            // avoids redirect loops while the calculator or auth is showing.
            val current = navController.currentBackStackEntry?.destination?.route
            if (current != null &&
                current != ShadowNetRoutes.CALCULATOR &&
                current != ShadowNetRoutes.AUTH &&
                current != ShadowNetRoutes.PIN_SETUP &&
                current != ShadowNetRoutes.PIN_CONFIRM
            ) {
                navController.navigate(ShadowNetRoutes.AUTH) { launchSingleTop = true }
            }
        }
    ) {
        ProtectedWindowEffect()
        content()
    }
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

/**
 * Post-wipe navigation. May be invoked from the application coroutine scope
 * (deletion continues after the privacy ViewModel is cleared), so hop to the
 * main thread before touching the NavController.
 */
private fun navigateToCalculatorOnMain(navController: NavController) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
        navController.navigate(ShadowNetRoutes.CALCULATOR) {
            popUpTo(0) { inclusive = true }
        }
    } else {
        Handler(Looper.getMainLooper()).post {
            navController.navigate(ShadowNetRoutes.CALCULATOR) {
                popUpTo(0) { inclusive = true }
            }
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
    // SNET-07.2: optional biometric unlock. The feature can only call
    // sessionManager.unlock() — the same transition a verified PIN produces.
    val biometricState by dependencies.biometricFeature.uiState.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { dependencies.biometricFeature.refresh() }
    PinEntryScreen(
        viewModel = viewModel,
        sessionState = dependencies.sessionManager.state,
        biometricOffered = biometricState.enabled &&
            biometricState.availability == BiometricAvailability.AVAILABLE,
        biometricNotice = biometricState.notice,
        onBiometricUnlock = {
            (context as? FragmentActivity)?.let {
                dependencies.biometricFeature.beginUnlock(it)
            }
        },
        onAuthenticated = {
            // destination.route is the route PATTERN (e.g. "contacts/edit?contactId={contactId}"),
            // so compare on the base route before any query string.
            val previousRoute =
                navController.previousBackStackEntry?.destination?.route
                    ?.substringBefore('?')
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

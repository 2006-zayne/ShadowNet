package com.shadownet.calculator.app

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.shadownet.calculator.core.designsystem.theme.ThemePreferenceStore
import com.shadownet.calculator.core.security.AndroidBiometricKeyGuard
import com.shadownet.calculator.core.security.AndroidKeystoreAesProtector
import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.BiometricAvailabilityChecker
import com.shadownet.calculator.core.security.BiometricCredentialStore
import com.shadownet.calculator.core.security.BiometricFeature
import com.shadownet.calculator.core.security.FileSecureStore
import com.shadownet.calculator.core.security.PinBlobProtector
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.core.security.SharedPreferencesAuthThrottleStore
import com.shadownet.calculator.core.security.SharedPreferencesBiometricCredentialStore
import com.shadownet.calculator.core.security.SharedPreferencesPinCredentialStore
import com.shadownet.calculator.feature.alerts.data.SecureStorePendingAlertStore
import com.shadownet.calculator.feature.alerts.data.SimulatedAlertTransport
import com.shadownet.calculator.feature.alerts.domain.AlertWorkflow
import com.shadownet.calculator.feature.calculator.data.CalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.data.SharedPreferencesCalculatorHistoryRepository
import com.shadownet.calculator.feature.contacts.data.SecureStoreTrustedContactRepository
import com.shadownet.calculator.feature.evidence.data.AndroidEvidenceKeyManager
import com.shadownet.calculator.feature.evidence.data.FileEvidenceRepository
import com.shadownet.calculator.feature.journal.data.SecureStoreIncidentJournalRepository
import com.shadownet.calculator.feature.privacy.data.SecureStoreAppDataController
import com.shadownet.calculator.feature.privacy.data.SharedPreferencesThemePreferenceGateway
import com.shadownet.calculator.feature.resources.data.BundledSupportResourceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual composition root. No DI framework is used; this object is the single place
 * where process-scoped singletons are constructed.
 *
 * Ownership rules:
 * - Core/security singletons live here (session, credential store, throttle, secure
 *   store) so there is exactly one session authority and one credential store.
 * - Feature repositories and services are also singletons here so every
 *   destination observes the SAME StateFlow-backed instances — no split caches.
 * - ViewModels remain destination-scoped and are created by factories at the
 *   navigation destination using the dependencies exposed here.
 */
class AppDependencies(context: Context) {

    private val appContext = context.applicationContext

    /** Application-scoped coroutine scope for session timers and background work. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val pinBlobProtector: PinBlobProtector = AndroidKeystoreAesProtector()

    val pinCredentialStore: PinCredentialStore =
        SharedPreferencesPinCredentialStore(appContext, pinBlobProtector)

    val authThrottleStore: AuthThrottleStore =
        SharedPreferencesAuthThrottleStore(appContext)

    /** Single protected-session authority for the whole process. */
    val sessionManager: SessionManager = SessionManager(appScope)

    /**
     * Optional biometric unlock (SNET-07.2). Disabled by default; enabling
     * requires a verified PIN plus a BIOMETRIC_STRONG prompt. The feature can
     * only call [SessionManager.unlock] — it is not a second session authority.
     */
    val biometricCredentialStore: BiometricCredentialStore =
        SharedPreferencesBiometricCredentialStore(appContext)

    val biometricKeyGuard = AndroidBiometricKeyGuard()

    val biometricFeature = BiometricFeature(
        store = biometricCredentialStore,
        keyGuard = biometricKeyGuard,
        pinCredentialStore = pinCredentialStore,
        sessionManager = sessionManager,
        availabilityProbe = BiometricAvailabilityChecker(appContext)::check,
        ioDispatcher = Dispatchers.Default
    )

    /** Encrypted key-value store shared by journal, contacts and alert-draft features. */
    val secureStore: SecureStore = FileSecureStore(appContext, pinBlobProtector)

    val calculatorHistoryRepository: CalculatorHistoryRepository =
        SharedPreferencesCalculatorHistoryRepository(appContext)

    // --- Shared feature graph (single instance each; screens must not duplicate) ---

    val trustedContactRepository = SecureStoreTrustedContactRepository(secureStore)

    val pendingAlertStore = SecureStorePendingAlertStore(secureStore)

    /** Demonstration transport only — never performs network or SMS I/O. */
    val simulatedAlertTransport = SimulatedAlertTransport()

    /**
     * Single alert-workflow owner shared by the confirm/status ViewModels and the
     * privacy wipe hook, so cancellation and dispatch state are coordinated.
     */
    val alertWorkflow = AlertWorkflow(pendingAlertStore, simulatedAlertTransport)

    val incidentJournalRepository = SecureStoreIncidentJournalRepository(secureStore)

    /**
     * Encrypted evidence vault (SNET-07). Content key is a dedicated
     * Keystore-wrapped AES-256 key under filesDir/evidence; metadata rides the
     * shared [secureStore]. Session lock cancels in-flight ops and deletes
     * decrypted playback plaintext.
     */
    val evidenceKeyManager = AndroidEvidenceKeyManager(appContext)

    val evidenceRepository = FileEvidenceRepository(
        rootDir = java.io.File(appContext.filesDir, "evidence"),
        secureStore = secureStore,
        keyProvider = evidenceKeyManager,
        sessionManager = sessionManager,
        scope = appScope
    )

    val supportResourceRepository = BundledSupportResourceRepository()

    /** Authoritative observable theme preference for the whole app. */
    val themePreferenceStore = ThemePreferenceStore(appContext)

    val themePreferenceGateway = SharedPreferencesThemePreferenceGateway(appContext)

    /**
     * Privacy/data controller. The alert-cancellation hook drains cancellable
     * alert records through the shared workflow; cache invalidation drops the
     * repositories' in-memory snapshots after the secure store is wiped.
     */
    val appDataController = SecureStoreAppDataController(
        secureStore = secureStore,
        sessionManager = sessionManager,
        pinCredentialStore = pinCredentialStore,
        authThrottleStore = authThrottleStore,
        journalRepository = incidentJournalRepository,
        trustedContactRepository = trustedContactRepository,
        pendingAlertStore = pendingAlertStore,
        evidenceRepository = evidenceRepository,
        alertCancellation = { alertWorkflow.cancelAllPending() },
        // SNET-07.2: biometric authorization is private data — wipe revokes it.
        privateDataCleanup = { biometricFeature.onPrivateDataWiped() },
        cacheInvalidation = {
            trustedContactRepository.invalidate()
            pendingAlertStore.invalidate()
            evidenceRepository.invalidateCache()
        }
    )
}

/** CompositionLocal providing [AppDependencies] to the composition tree. */
val LocalAppDependencies = staticCompositionLocalOf<AppDependencies> {
    error("AppDependencies not provided. Wrap content in ShadowNetApp.")
}

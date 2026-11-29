package com.shadownet.calculator.app

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import com.shadownet.calculator.core.security.AndroidKeystoreAesProtector
import com.shadownet.calculator.core.security.AuthThrottleStore
import com.shadownet.calculator.core.security.FileSecureStore
import com.shadownet.calculator.core.security.PinBlobProtector
import com.shadownet.calculator.core.security.PinCredentialStore
import com.shadownet.calculator.core.security.SecureStore
import com.shadownet.calculator.core.security.SessionManager
import com.shadownet.calculator.core.security.SharedPreferencesAuthThrottleStore
import com.shadownet.calculator.core.security.SharedPreferencesPinCredentialStore
import com.shadownet.calculator.feature.calculator.data.CalculatorHistoryRepository
import com.shadownet.calculator.feature.calculator.data.SharedPreferencesCalculatorHistoryRepository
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
 * - Feature repositories and ViewModels are created by their own factories at the
 *   navigation destination, using the dependencies exposed here.
 * - Do not add feature-specific singletons here; features own their graph.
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

    /** Encrypted key-value store shared by journal, contacts and alert-draft features. */
    val secureStore: SecureStore = FileSecureStore(appContext, pinBlobProtector)

    val calculatorHistoryRepository: CalculatorHistoryRepository =
        SharedPreferencesCalculatorHistoryRepository(appContext)
}

/** CompositionLocal providing [AppDependencies] to the composition tree. */
val LocalAppDependencies = staticCompositionLocalOf<AppDependencies> {
    error("AppDependencies not provided. Wrap content in ShadowNetApp.")
}

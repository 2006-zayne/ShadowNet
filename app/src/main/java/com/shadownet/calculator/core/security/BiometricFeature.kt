package com.shadownet.calculator.core.security

import android.os.Build
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.SecureRandom
import javax.crypto.Cipher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Abstraction over the auth-bound Keystore key so [BiometricFeature] logic is
 * unit-testable without Android Keystore.
 */
interface BiometricKeyGuard {
    val isSupportedApi: Boolean
    fun hasKey(): Boolean
    fun ensureKey(): Boolean
    fun deleteKey()
    fun newEncryptCipher(): Cipher
    fun newDecryptCipher(sealedToken: ByteArray): Cipher
    fun ivOf(sealedToken: ByteArray): ByteArray
    fun ciphertextOf(sealedToken: ByteArray): ByteArray

    companion object {
        /**
         * True when [t] indicates the auth-bound key was permanently invalidated
         * (biometric enrollment changed, device credential reset). Callers must
         * revoke biometric authorization on this.
         */
        fun isKeyInvalidated(t: Throwable): Boolean =
            t is android.security.keystore.UserNotAuthenticatedException ||
                t is java.security.InvalidKeyException ||
                (t.cause?.let(::isKeyInvalidated) == true)
    }
}

/**
 * Optional biometric unlock feature (SNET-07.2).
 *
 * This class is the ONLY biometric entry point. It never creates a session
 * itself — a successful prompt merely calls [SessionManager.unlock], the exact
 * same transition a verified PIN produces. If anything about the feature is
 * uncertain (hardware, enrollment, key state, PIN binding) it fails closed to
 * the PIN path.
 *
 * Lifecycle contract:
 * - Disabled by default; enabled only after a successful PIN verification
 *   ([verifyPinForEnable]) followed by a successful BIOMETRIC_STRONG prompt.
 * - Authorization is revoked (store cleared + Keystore key deleted) on:
 *   explicit disable, private-data wipe, PIN verifier change, biometric
 *   enrollment change (key invalidation), or unreadable sealed state.
 * - At most one prompt is in flight; stale callbacks are dropped via an attempt
 *   counter. A callback that arrives after revocation, after the session is
 *   already unlocked, or for a superseded attempt is ignored.
 */
class BiometricFeature(
    private val store: BiometricCredentialStore,
    private val keyGuard: BiometricKeyGuard,
    private val pinCredentialStore: PinCredentialStore,
    private val sessionManager: SessionManager,
    private val availabilityProbe: () -> BiometricAvailability,
    private val secureRandom: SecureRandom = SecureRandom(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    data class UiState(
        /** Hardware/enrollment status; drives whether controls are shown at all. */
        val availability: BiometricAvailability = BiometricAvailability.UNKNOWN,
        /** Feature enabled AND still bound to the current PIN verifier. */
        val enabled: Boolean = false,
        /** A BiometricPrompt is currently showing. */
        val isPrompting: Boolean = false,
        /** Non-sensitive user-facing notice (errors, revocation explanations). */
        val notice: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    /** Monotonic attempt counter — stale prompt callbacks are ignored. */
    private var attemptSeq = 0

    // --- Availability -----------------------------------------------------

    fun checkAvailability(): BiometricAvailability = availabilityProbe()

    /** Current fingerprint of the enrolled PIN verifier, or null if unreadable. */
    private fun currentPinFingerprint(): String? =
        pinCredentialStore.loadVerifier()?.let(BiometricPinBinding::fingerprint)

    /**
     * Recomputes observable state and enforces revocation invariants:
     * - enabled flag is only reported when the stored PIN fingerprint still
     *   matches the current verifier;
     * - a stored-but-unbound credential is wiped immediately (PIN changed,
     *   wipe in progress, or credential store reset).
     */
    fun refresh() {
        val availability = checkAvailability()
        val stored = store.load()
        val fingerprint = currentPinFingerprint()
        val bound = stored != null && fingerprint != null &&
            stored.pinFingerprint == fingerprint
        if (stored != null && !bound) {
            // Authorization is no longer valid — revoke completely.
            revoke("Biometric unlock was reset because your PIN changed. " +
                "You can enable it again in Privacy & settings.")
        }
        _uiState.update {
            it.copy(
                availability = availability,
                enabled = bound && availability == BiometricAvailability.AVAILABLE
            )
        }
    }

    /** True when the unlock prompt should be offered on the PIN entry screen. */
    fun isUnlockOffered(): Boolean {
        refresh()
        return _uiState.value.enabled &&
            _uiState.value.availability == BiometricAvailability.AVAILABLE &&
            sessionManager.state.value == SessionState.LOCKED
    }

    // --- Enablement ---------------------------------------------------------

    /**
     * Verifies [pin] against the enrolled verifier. Runs the KDF off the main
     * thread. Returns false for any mismatch, missing credential or error —
     * callers must treat false as "do not enable".
     */
    suspend fun verifyPinForEnable(pin: String): Boolean = withContext(ioDispatcher) {
        val verifier = pinCredentialStore.loadVerifier() ?: return@withContext false
        runCatching { PinKdf.verify(pin, verifier) }.getOrDefault(false)
    }

    /**
     * Starts the enrollment prompt. MUST only be called after
     * [verifyPinForEnable] returned true for the current session.
     *
     * Flow: ensure auth-bound key → ENCRYPT cipher → BiometricPrompt → on
     * success seal a random token → persist store record bound to the current
     * PIN fingerprint. Any failure leaves biometrics disabled.
     */
    fun beginEnable(activity: FragmentActivity) {
        if (_uiState.value.isPrompting) return
        if (checkAvailability() != BiometricAvailability.AVAILABLE) {
            _uiState.update {
                it.copy(notice = "Fingerprint unlock is not available on this device.")
            }
            return
        }
        if (!keyGuard.ensureKey()) {
            _uiState.update {
                it.copy(notice = "Fingerprint unlock could not be initialized. Try again.")
            }
            return
        }
        val fingerprint = currentPinFingerprint()
        if (fingerprint == null) {
            _uiState.update {
                it.copy(notice = "Your PIN could not be verified. Try again.")
            }
            return
        }

        val attempt = ++attemptSeq
        val cipher = runCatching { keyGuard.newEncryptCipher() }.getOrNull()
        if (cipher == null) {
            _uiState.update {
                it.copy(notice = "Fingerprint unlock could not be initialized. Try again.")
            }
            return
        }
        launchPrompt(
            activity = activity,
            attempt = attempt,
            title = "Enable fingerprint unlock",
            subtitle = "Confirm your fingerprint to allow it as an unlock option. " +
                "Your PIN remains required if this is removed.",
            cryptoObject = BiometricPrompt.CryptoObject(cipher),
            onAuthenticated = {
                runCatching {
                    val token = ByteArray(TOKEN_BYTES).also(secureRandom::nextBytes)
                    val sealed = cipher.iv + cipher.doFinal(token)
                    store.save(
                        Base64.encodeToString(sealed, Base64.NO_WRAP),
                        fingerprint
                    )
                }.onSuccess {
                    _uiState.update {
                        it.copy(enabled = true, notice = null)
                    }
                }.onFailure {
                    _uiState.update {
                        it.copy(notice = "Fingerprint unlock was not enabled. Try again.")
                    }
                }
            },
            onFinished = { prompting ->
                _uiState.update { it.copy(isPrompting = prompting) }
            },
            mapErrorToNotice = { failure ->
                when (failure) {
                    BiometricFailure.CANCELLED -> null
                    BiometricFailure.LOCKOUT ->
                        "Too many fingerprint attempts. Try again later or use your PIN."
                    BiometricFailure.LOCKOUT_PERMANENT ->
                        "Fingerprint unlock is locked. Use your PIN, then check " +
                            "device security settings."
                    else -> "Fingerprint unlock is unavailable. You can keep using your PIN."
                }
            }
        )
    }

    // --- Unlock --------------------------------------------------------------

    /**
     * Offers fingerprint unlock on the PIN entry screen. On success the session
     * is unlocked through [SessionManager.unlock] — identical to PIN success.
     * Cancellation and failures leave the session LOCKED; the PIN pad remains.
     */
    fun beginUnlock(activity: FragmentActivity) {
        if (_uiState.value.isPrompting) return
        if (!isUnlockOffered()) return
        val stored = store.load() ?: return
        val sealed = runCatching {
            Base64.decode(stored.sealedTokenBase64, Base64.NO_WRAP)
        }.getOrNull() ?: run {
            revoke("Biometric unlock data was unreadable and has been reset.")
            return
        }
        val cipher = runCatching { keyGuard.newDecryptCipher(sealed) }.getOrNull()
        if (cipher == null) {
            handleKeyInvalidated()
            return
        }

        val attempt = ++attemptSeq
        launchPrompt(
            activity = activity,
            attempt = attempt,
            title = "Unlock private space",
            subtitle = "Confirm your fingerprint to continue",
            cryptoObject = BiometricPrompt.CryptoObject(cipher),
            onAuthenticated = {
                // The decrypt only succeeds if the Keystore released the key,
                // which requires this exact authentication. A stale callback or
                // a revoked feature can never reach session unlock.
                val plain = runCatching {
                    cipher.doFinal(keyGuard.ciphertextOf(sealed))
                }.getOrNull()
                val stillValid = attempt == attemptSeq &&
                    store.isEnabled &&
                    sessionManager.state.value == SessionState.LOCKED &&
                    !activity.isFinishing && !activity.isDestroyed
                if (plain != null && stillValid) {
                    sessionManager.unlock()
                } else if (plain == null) {
                    handleKeyInvalidated()
                }
            },
            onFinished = { prompting ->
                _uiState.update { it.copy(isPrompting = prompting) }
            },
            mapErrorToNotice = { failure ->
                when (failure) {
                    BiometricFailure.CANCELLED -> null
                    BiometricFailure.LOCKOUT ->
                        "Too many fingerprint attempts. Use your PIN."
                    BiometricFailure.LOCKOUT_PERMANENT ->
                        "Fingerprint unlock is locked. Use your PIN."
                    BiometricFailure.KEY_INVALIDATED -> {
                        handleKeyInvalidated()
                        null
                    }
                    else -> "Fingerprint unlock failed. Use your PIN."
                }
            }
        )
    }

    // --- Revocation ------------------------------------------------------------

    /** Explicit user disable from settings. */
    fun disable() {
        revoke(null)
    }

    /** Called by the privacy wipe path; identical revocation semantics. */
    fun onPrivateDataWiped() {
        revoke(null)
    }

    /**
     * Clears stored authorization and destroys the Keystore key so every sealed
     * token becomes permanently undecryptable.
     */
    private fun revoke(notice: String?) {
        attemptSeq++ // invalidate any in-flight prompt callback
        store.clear()
        keyGuard.deleteKey()
        _uiState.update {
            it.copy(
                enabled = false,
                isPrompting = false,
                notice = notice ?: it.notice
            )
        }
    }

    private fun handleKeyInvalidated() {
        revoke("Fingerprint unlock was reset (biometrics changed on this " +
            "device). Use your PIN; you can re-enable it in settings.")
    }

    // --- Prompt plumbing -------------------------------------------------------

    private fun launchPrompt(
        activity: FragmentActivity,
        attempt: Int,
        title: String,
        subtitle: String,
        cryptoObject: BiometricPrompt.CryptoObject,
        onAuthenticated: () -> Unit,
        onFinished: (Boolean) -> Unit,
        mapErrorToNotice: (BiometricFailure) -> String?
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // setAllowedAuthenticators/BIOMETRIC_STRONG require API 30; the
            // feature is unreachable below it but guard defensively.
            _uiState.update {
                it.copy(notice = "Fingerprint unlock is unavailable. Use your PIN.")
            }
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (attempt != attemptSeq) return
                    onFinished(false)
                    onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (attempt != attemptSeq) return
                    onFinished(false)
                    val failure = when (errorCode) {
                        BiometricPrompt.ERROR_CANCELED,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_TIMEOUT -> BiometricFailure.CANCELLED
                        BiometricPrompt.ERROR_LOCKOUT -> BiometricFailure.LOCKOUT
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                            BiometricFailure.LOCKOUT_PERMANENT
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE,
                        BiometricPrompt.ERROR_NO_SPACE,
                        BiometricPrompt.ERROR_UNABLE_TO_PROCESS,
                        BiometricPrompt.ERROR_SECURITY_UPDATE_REQUIRED ->
                            BiometricFailure.UNAVAILABLE
                        else -> BiometricFailure.ERROR
                    }
                    mapErrorToNotice(failure)?.let { notice ->
                        _uiState.update { it.copy(notice = notice) }
                    }
                }

                override fun onAuthenticationFailed() {
                    // Wrong biometric — the prompt stays up for retry; no UI
                    // state change and no session effect.
                }
            })

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Cancel")
            .build()

        _uiState.update { it.copy(isPrompting = true, notice = null) }
        runCatching { prompt.authenticate(info, cryptoObject) }
            .onFailure {
                // authenticate() can throw synchronously (e.g. fragment state).
                onFinished(false)
                _uiState.update {
                    it.copy(notice = "Fingerprint unlock is unavailable. Use your PIN.")
                }
            }
    }

    private companion object {
        const val TOKEN_BYTES = 32
    }
}

/**
 * Real [BiometricAvailability] probe backed by [BiometricManager]. Separated
 * from [BiometricFeature] so the feature stays unit-testable.
 */
class BiometricAvailabilityChecker(private val context: android.content.Context) {
    fun check(): BiometricAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return BiometricAvailability.UNSUPPORTED_API
        }
        val manager = BiometricManager.from(context)
        return when (
            manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        ) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.HW_UNAVAILABLE
            else -> BiometricAvailability.UNKNOWN
        }
    }
}

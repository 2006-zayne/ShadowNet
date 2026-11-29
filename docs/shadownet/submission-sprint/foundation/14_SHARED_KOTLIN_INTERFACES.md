# 14 — Shared Kotlin Interfaces (contract source of truth)

All contracts below are **implemented and compiling** on
`feat/shadownet-submission-foundation`. Agents consume; they do not redefine.

## core/security

```kotlin
// PinPolicy.kt — object PinPolicy { MIN_PIN_LENGTH=6, MAX_PIN_LENGTH=8,
//   KDF_ALGORITHM, KDF_ITERATIONS=120_000, SALT_BYTES=32, HASH_BYTES=32,
//   MAX_ATTEMPTS_BEFORE_BACKOFF=3, BASE_BACKOFF_MS=5_000, MAX_BACKOFF_MS=300_000,
//   IDLE_LOCK_TIMEOUT_MS=180_000, LOCK_ON_BACKGROUND=true,
//   isValidPin(pin), pinsMatch(a,b) }

// PinVerifier.kt
data class PinVerifier(salt: ByteArray, iterations: Int, hash: ByteArray)
object PinKdf { fun newSalt(); fun derive(pin,salt,iterations): ByteArray;
                fun createVerifier(pin, salt=newSalt()): PinVerifier;
                fun verify(pin, verifier): Boolean }

// PinBlobProtector.kt
interface PinBlobProtector { fun seal(plain: ByteArray): ByteArray; fun open(blob): ByteArray }
class AndroidKeystoreAesProtector(keyAlias=DEFAULT_KEY_ALIAS) : PinBlobProtector

// PinCredentialStore.kt
interface PinCredentialStore { val isEnrolled: Boolean;
    fun saveVerifier(v: PinVerifier); fun loadVerifier(): PinVerifier?; fun clear() }
class SharedPreferencesPinCredentialStore(context, protector=...) : PinCredentialStore

// AuthThrottle.kt
interface AuthThrottleStore { var consecutiveFailures: Int; var lockoutUntilElapsedMs: Long;
    fun recordFailure(nowElapsedMs); fun recordSuccess(); fun isLockedOut(now): Boolean }
class SharedPreferencesAuthThrottleStore(context) : AuthThrottleStore
object AuthThrottlePolicy { fun backoffMs(failureCount): Long; fun remainingLockoutMs(until, now): Long }

// SessionManager.kt
enum class SessionState { LOCKED, UNLOCKED }
class SessionManager(scope: CoroutineScope, policy: SessionPolicy=SessionPolicy()) {
    val state: StateFlow<SessionState>; val isUnlocked: Boolean
    fun unlock(); fun lock(); fun onAppBackgrounded(); fun onAppForegrounded(); fun noteUserInteraction() }

// SecureStore.kt
interface SecureStore { fun read(key): String?; fun write(key,value); fun remove(key); fun clear() }
class FileSecureStore(context, protector=...) : SecureStore
```

## core/navigation

```kotlin
object ShadowNetRoutes { CALCULATOR, PIN_SETUP, PIN_CONFIRM, AUTH, WORKSPACE,
    CONTACTS, CONTACT_EDIT, ALERT_SETUP, ALERT_CONFIRM, ALERT_STATUS, JOURNAL,
    JOURNAL_DETAIL, RESOURCES, PRIVACY, START_DESTINATION=CALCULATOR }
object NavArgs { CONTACT_ID, ENTRY_ID, ALERT_ID }
@Composable fun RequireSession(sessionState: SessionState, onRequireAuth: ()->Unit, content)
```

## core/designsystem

```kotlin
// theme/: CalculatorTheme, ShadowNetTheme(themeMode, content), ThemeMode{SYSTEM,LIGHT,DARK},
//   Typography, ShadowShapes, ShadowSpacing{xxs..xxl}, shadowStatusColors(tone,isDark),
//   ShadowStatusTone{NEUTRAL,INFO,SUCCESS,WARNING,DANGER}, ThemePreferenceManager
// components/:
ShadowButton(text,onClick,variant:ShadowButtonVariant{PRIMARY,SECONDARY,TEXT,DANGER},enabled)
ShadowCard{content}; ShadowSectionHeader(title,supportingText?)
ShadowNavRow(title,onClick,icon?,supportingText?,trailingText?)
ShadowTextField(value,onValueChange,label,supportingText?,errorText?,keyboardType?,...)
ShadowSecretField(...)
ShadowLoadingState(message?); ShadowEmptyState(title,message?,icon?,actionLabel?,onAction?)
ShadowErrorState(message,onRetry?); ShadowConfirmDialog(title,message,confirmLabel,
  onConfirm,onDismiss,dismissLabel?,destructive?); ShadowInfoDialog(...)
ProtectedWindowEffect(enabled=true)
val ShadowMinTouchTarget = 48.dp
```

## app

```kotlin
class AppDependencies(context) { appScope, pinBlobProtector, pinCredentialStore,
    authThrottleStore, sessionManager, secureStore, calculatorHistoryRepository }
val LocalAppDependencies = staticCompositionLocalOf<AppDependencies>
class ShadowNetApplication : Application { lateinit var dependencies }
```

## feature contracts

- **auth**: `PinSetupStep{CREATE,CONFIRM,DONE}`; `PinSetupUiState`, `PinEntryUiState`.
- **contacts**: `TrustedContact` + `ContactValidation` + `TrustedContact.validate`;
  `TrustedContactRepository` (Flow + suspend add/update/remove/get);
  `ContactsUiState`, `ContactEditorUiState`.
- **alerts**: `AlertState{DRAFT,PREPARING,QUEUED,SENDING,SIMULATED_DELIVERED,FAILED,
  CANCELLED}`; `AlertRecipient`, `AlertMessage`, `AlertRequest`, `AlertReceipt`,
  `AlertRecord`; `AlertTransport{transportId,isSimulation,deliver}`, 
  `AlertDeliveryException`; `PendingAlertStore`; `AlertSetupUiState`,
  `AlertConfirmUiState`, `AlertStatusUiState`.
- **journal**: `IncidentEntry` + `EntryValidation`; `IncidentJournalRepository`;
  `JournalUiState`, `EntryEditorUiState`.
- **resources**: `SupportResource(id,title,detail,category,verified,demoOnly)`;
  `SupportResourceRepository.observeResources(): Flow`.
- **privacy**: `AppDataController{deletionSummary(),deleteAllPrivateData(),
  deleteAllJournalEntries()}`; `PrivacySettingsUiState`.
- **workspace**: `WorkspaceUiState`.

## ViewModel/file naming convention

`feature/<name>/presentation/<Screen>ViewModel.kt` exposing
`StateFlow<<Name>UiState>`; screen composable `<Name>Screen.kt` in same package;
repository impls in `feature/<name>/data/`; factories either
`ViewModelProvider.Factory` classes or `viewModelFactory{initializer{}}` at the
destination. Tests mirror packages under `app/src/test` / `app/src/androidTest`.

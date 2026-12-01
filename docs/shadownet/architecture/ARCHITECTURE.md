# ShadowNet Architecture

> **SNET-07.2 update (current).** Sections 1–8 below describe the WP1 foundation
> and remain useful history, but the app has since grown the full protected
> vertical slice. The authoritative current-state summary is
> [§9 Current architecture (SNET-07.2)](#9-current-architecture-snet-072).

Status: **implemented foundation for review**. This document describes the repository as it
exists after WP1, plus explicitly marked future boundaries. It does not describe emergency
features as available.

## 1. Current architecture

The application is a single Gradle module (`:app`) with logical package boundaries. Keeping one
module avoids speculative module plumbing while still preventing the calculator from depending on
future protected features.

```text
com.shadownet.calculator
├── app
│   ├── MainActivity.kt                 # Android host; edge-to-edge Compose entry point
│   └── CalculatorViewModelFactory.kt   # host-level dependency construction
├── core
│   ├── accessibility
│   │   └── AccessibleCalculatorKey.kt  # reusable native Compose key semantics
│   └── designsystem
│       └── theme                       # Casio palette, typography, ThemeMode preference
└── feature
    └── calculator
        ├── domain
        │   ├── ExpressionParser.kt     # pure Kotlin math engine + AngleUnit/EvaluationResult
        │   └── CalculationHistoryItem.kt
        ├── data
        │   └── CalculatorHistoryRepository.kt
        └── presentation
            ├── CalculatorUiState.kt
            ├── CalculatorViewModel.kt
            ├── CalculatorScreen.kt
            └── components            # display, keypad, history overlay, appearance dialog
```

Resource and test layout:

- `app/src/main/res/` contains launcher assets, theme resources and the backup exclusion rules.
- `app/src/test/` contains JVM tests (expression engine and ViewModel regressions).
- `app/src/androidTest/` contains Compose instrumentation tests (semantics and calculator flow).
- `docs/shadownet/` contains the audit, architecture, security and implementation records.

### Deviations from the proposed package direction

The WP1 prompt suggested `core/security` and `core/testing`. They are intentionally **not
created** yet:

- Empty placeholder packages were prohibited, and no production security control exists in WP1.
- Test tags and semantics assertions currently live with the code/tests that use them; a dedicated
  `core/testing` package would be speculative until shared test utilities are needed.

Future protected work should add `core/security` and a `feature/protection` boundary rather than
placing security state inside the calculator feature. This is a documented deviation, not an
implemented protected destination.

## 2. Feature boundaries and dependency direction

Allowed direction:

```text
app  ───────────────►  feature/calculator/presentation
 │                              │
 │                              ├──► feature/calculator/domain
 │                              ├──► feature/calculator/data ──► domain
 │                              ├──► core/accessibility
 │                              └──► core/designsystem
 └────────────────────────────────────────────────────────────────► Android framework
```

Rules currently enforced by package structure and imports:

1. `feature/calculator/domain` has no Android UI or storage dependency. `ExpressionParser` remains
   a pure Kotlin object and is independently unit-tested.
2. `feature/calculator/data` depends on `domain` models and Android `SharedPreferences` only.
3. `feature/calculator/presentation` depends on `domain`, the repository interface and shared
   design/accessibility packages. It does not construct Android storage itself.
4. `app` constructs the repository and ViewModel factory. This keeps Android lifecycle wiring out
   of the ViewModel and makes the ViewModel testable on the JVM.
5. `core/accessibility` and `core/designsystem` do not depend on calculator-specific state.
6. There is no dependency from calculator code to a future protection or alerting feature, so no
   protected route can be opened from the calculator in WP1.

## 3. Calculator state flow

```text
Keypad / display control
        │  callback (digit, operator, function, equals, ...)
        ▼
CalculatorViewModel
        │  _uiState.update { ... }          (StateFlow)
        ├── updatePreview() -> ExpressionParser.evaluate(...)
        ├── onEqualsClick() -> ExpressionParser.evaluate(...)
        │       └── CalculatorHistoryRepository.saveHistory(...)
        ▼
StateFlow<CalculatorUiState>
        │  collectAsState()
        ▼
CalculatorScreen -> DisplaySection / KeypadSection / HistoryOverlay
```

`CalculatorUiState` contains only calculator presentation state: expression, preview, angle unit,
error, history, scientific-mode flag and SHIFT/ALPHA modifiers. It deliberately contains no
authentication, interception, protected-session or emergency state.

History is capped at 20 items in the ViewModel. The repository is an interface with a
`SharedPreferences` implementation for this prototype. The calculator history is **plaintext**.

## 4. Application lifecycle

1. Android launches `app.MainActivity` (the only exported component).
2. `MainActivity` enables edge-to-edge rendering and creates `CalculatorViewModel` via
   `CalculatorViewModelFactory`.
3. The factory constructs `SharedPreferencesCalculatorHistoryRepository` with the application
   context.
4. The ViewModel loads history synchronously, exposes `StateFlow<CalculatorUiState>`, and is
   retained across configuration changes.
5. `CalculatorScreen` collects state and renders the calculator. Theme mode is persisted by
   `ThemePreferenceManager`; theme selection is applied through `CalculatorTheme`.
6. Pressing Home/back follows normal Android background/destruction behavior. No protected-session
   lifecycle exists in WP1; there is no sensitive screen to clear and no `FLAG_SECURE` policy yet.

Known lifecycle gap: the expression buffer is not saved with `SavedStateHandle`, so process death
can discard an in-progress calculation. This is acceptable for WP1 and noted as technical debt.

## 5. Accessibility architecture

`core/accessibility/AccessibleCalculatorKey` is the shared foundation:

- native Compose `clickable` with `Role.Button`, not a custom accessibility service or overlay;
- explicit accessible name and optional state description;
- one focusable clickable node with a native accessibility click action;
- `minimumInteractiveComponentSize()` for a 48 dp target;
- text uses `sp`, so system font scaling applies;
- no required voice input, multi-finger gesture or long press.

Representative controls use the component: equals, digits, operators, AC, DEL and the SHIFT/ALPHA
modifiers. SHIFT and ALPHA expose `"On"`/`"Off"` state descriptions. The angle control exposes
`"Degrees"`/`"Radians"`. Test tags support Compose semantics tests without changing the accessible
labels.

WP1 is **not** a full accessibility audit. The full keypad labels, responsive layout, large-font
behavior, contrast review, screen-reader flow and device verification belong to WP2. See the
implementation report for current results.

## 6. Future protected-feature integration (design only)

When a protection work package is approved, the following boundaries are proposed:

- `core/security`: credential verification contracts, Keystore-backed key handling, attempt
  policy and protected-session primitives.
- `feature/protection`: onboarding, silent activation result handling, protected destination and
  safe lifecycle policy.
- The host (`app`) owns the session/activation coordinator. The calculator remains a calculator and
  must not render authentication, interception or duress state.
- Activation must be asynchronous and result-bearing (success, cancelled, rate-limited, error,
  duress), not a boolean hidden in calculator state.
- No protected screen may be navigated to before a successful, explicit session gate. This is not
  implemented in WP1.

## 7. Backend integration boundaries (not implemented)

No backend provider has been selected or approved. No network permission, client, endpoint,
Firebase configuration, SMS integration or alert queue exists in this build.

A future design should define provider-agnostic interfaces before selecting infrastructure, for
example:

- `AlertGateway` for submission and cancellation;
- `ResponderDirectory` for trusted-responder metadata;
- `DeliveryStatusSource` for delivery/acknowledgement status.

Those names are boundary proposals, not production APIs. Security requirements for authentication,
transport, idempotency, replay protection, data minimization and retention are recorded in
`docs/shadownet/security/SECURITY_ARCHITECTURE.md`. Selecting a backend requires explicit owner
approval and a separate threat-model review.

## 8. Known technical debt

1. The calculator key map still contains miswired/decorative keys and some shift functions produce
   invalid expressions (`SHIFT` + `log`/`ln`). These are WP2 items and were intentionally not
   rewritten in WP1.
2. The display and keypad use a fixed-height layout; large font scaling and small screens need
   responsive remediation in WP2.
3. Scientific mode is still a dead flag; MODE and DEG/RAD both currently toggle the angle unit.
4. Calculator history is plaintext. It must never hold survivor evidence or emergency records.
5. No screenshot/recents policy exists for a protected session, because no protected session
   exists. Ordinary calculator screenshots remain enabled.
6. No saved-state restoration for the expression buffer.
7. Full TalkBack/Switch Access/keyboard verification and WCAG contrast audit are incomplete.
8. No release signing, release CI, backend, authentication or emergency capability is present.

## 9. Current architecture (SNET-07.2)

The WP1 document above is retained for history. The shipped architecture now
includes PIN onboarding, a single session authority, the protected workspace,
evidence vault, journal, contacts/alerts and privacy controls, plus the
SNET-07.2 optional biometric unlock.

### 9.1 Package map (current)

```text
com.shadownet.calculator
├── app
│   ├── MainActivity.kt                 # FragmentActivity host; edge-to-edge; NavHost
│   ├── ShadowNetApplication.kt         # constructs AppDependencies, app-scope coroutines
│   └── AppDependencies.kt              # manual composition root (see 9.3)
├── core
│   ├── accessibility                  # AccessibleCalculatorKey (focusable+clickable)
│   ├── designsystem                   # theme tokens, ProtectedScreen, Shadow* components
│   ├── navigation                     # ShadowNetRoutes, RequireSession, guards
│   └── security                       # PIN KDF/store, SessionManager, throttle,
│                                      #   SecureStore, BiometricFeature (9.4)
└── feature
    ├── auth                           # PIN setup/entry presentation (PinPad)
    ├── calculator                     # expression engine, history, keypad/display
    ├── evidence                       # photo/video/audio capture + encrypted vault
    ├── journal                        # encrypted incident journal
    ├── contacts / alerts              # trusted contacts, simulated alert workflow
    ├── resources                      # labeled demonstration support resources
    ├── privacy                        # theme pref, deletion controller, settings UI
    └── workspace                      # protected home dashboard
```

### 9.2 Session authority

`core.security.SessionManager` is the ONLY session authority. Protected routes
are wrapped in `RequireSession`; `GuardedDestination` redirects to the
calculator + `sessionManager.lock()` when the session is not unlocked.
Lifecycle policy: `LOCK_ON_BACKGROUND = true`, idle timeout
`PinPolicy.IDLE_LOCK_TIMEOUT_MS` (3 min), `onUserInteraction()` refreshes the
idle timer, explicit lock returns to the calculator. There is no second
session store and no auth bypass.

### 9.3 Composition root

`AppDependencies` (constructed once in `ShadowNetApplication.onCreate`) wires
every repository, store, feature controller and `SessionManager` into a single
graph exposed via `LocalAppDependencies`. ViewModels are created per-destination
with `viewModelFactory` initializers that receive slices of the graph. No
service locator, no duplicated stores.

### 9.4 Biometric unlock (SNET-07.2, optional, disabled by default)

`core.security.BiometricFeature` is the only biometric entry point:

- Enabled only from Privacy settings after a successful PIN verification
  (`verifyPinForEnable`) plus a `BIOMETRIC_STRONG` `BiometricPrompt`.
- Cryptographic binding: an AES-256-GCM Android Keystore key
  (`AndroidBiometricKeyGuard`, alias `shadownet_biometric_unlock_v1`) requires
  fresh biometric authentication per use
  (`setUserAuthenticationParameters(0, AUTH_BIOMETRIC_STRONG)`, API 30+;
  `setInvalidatedByBiometricEnrollment(true)`). Only `BIOMETRIC_STRONG` is
  requested — device credential fallback is never offered.
- What is stored (`SharedPreferencesBiometricCredentialStore`): an `enabled`
  flag, a random 32-byte unlock token sealed under the auth-bound key
  (`iv || AES-GCM ciphertext || tag`, base64), and a SHA-256 fingerprint of
  the enrolled `PinVerifier`. No fingerprint data, no PIN material.
- A successful prompt only calls `SessionManager.unlock()` — identical to PIN
  success. `isUnlockOffered()` additionally requires `SessionState.LOCKED`.
- Revocation (store cleared + Keystore key deleted): explicit disable,
  private-data wipe (`SecureStoreAppDataController.privateDataCleanup`),
  PIN-verifier change (fingerprint mismatch detected in `refresh()`),
  biometric-enrollment key invalidation, unreadable sealed state.
- Stale-callback safety: a monotonic `attemptSeq` drops callbacks from
  superseded/revoked attempts; the unlock path re-checks `attempt`,
  `store.isEnabled`, session state and activity liveness before unlocking.
- PIN fallback is always preserved; PIN-only mode is the default.

### 9.5 UI/navigation contract

- `ProtectedScreen` is the shared scaffold for protected destinations
  (`ShadowTopBar` with onBack/onLock, 48 dp targets, `paneTitle` semantics,
  `ime ∪ navigationBars` padding — no double inset padding; Scaffold's
  `contentWindowInsets` excludes IME so `.imePadding()` on scroll content is
  correct and non-duplicative).
- Workspace root shows a visible back button that invokes the same path as
  system back (`BackHandler` → `onLock`).
- Capture/editor screens route BOTH toolbar back and system back through one
  guarded path: active recording → stop+finalize; unsaved media/journal →
  `ShadowConfirmDialog` discard confirmation; otherwise leave.
- Calculator keys use `AccessibleCalculatorKey`: `clickable()` (which is
  `FocusableInNonTouchMode`) + merged semantics. Compose gates programmatic
  focus requests while the window is in touch mode; real keyboard/Switch
  Access users pass that gate automatically via key/dpad events, and the
  focus regression tests enter keyboard input mode explicitly — see SNET-07.2
  report 04. A process-death cold start always lands on the calculator: a
  process-scoped flag in `ShadowNetApplication` distinguishes recreation from
  config changes and `ShadowNetNavHost` resets the restored back stack to
  `CALCULATOR` so the lock screen never appears on relaunch.

# 08 — PIN and Authentication Contract

## Policy (frozen in `core/security/PinPolicy.kt`)

- User-created PIN; **6–8 numeric digits** (`isValidPin`).
- Setup = create + confirm; exact match required; mismatch restarts creation.
- No universal/default credential, no hardcoded verifier, no bypass, no restored
  demo trigger (TriggerEvaluator stays deleted).
- Raw PIN never persisted, logged, or placed in saved state/Bundle.

## Cryptographic contract (implemented — `core/security/`)

- `PinKdf.createVerifier(pin)` → `PinVerifier(salt, iterations=120_000, hash)`
  via **PBKDF2-HMAC-SHA256**, 32-byte salt (`SecureRandom`), 32-byte output.
- `PinKdf.verify(pin, verifier)` → constant-time `MessageDigest.isEqual`.
- `PinCredentialStore` persists **only** the verifier sealed by
  `AndroidKeystoreAesProtector` (AES-256-GCM, non-exportable Keystore key,
  `iv‖ct‖tag`). Tamper/corruption → `loadVerifier()` returns null (fail closed).
- `AuthThrottleStore` + `AuthThrottlePolicy`: failures ≥3 → exponential backoff
  `5s·2^n` capped at 300 s; state persists across process death; success resets.
- `SessionManager`: single `StateFlow<SessionState>` authority; starts LOCKED;
  `unlock()` only after verified PIN; `lock()` on background (policy) and after
  180 s idle; `noteUserInteraction()` resets idle timer.

## Flow contract

### First launch / setup incomplete
App start → calculator (start destination). Entry affordance (doc 09) opens
`PIN_SETUP` (CREATE) → `PIN_SETUP` (CONFIRM) → on match: save verifier via
`PinCredentialStore.saveVerifier`, then route to `AUTH`; successful immediate
verify (or direct `sessionManager.unlock()` post-enrollment — Agent 02 chooses,
but the session must end UNLOCKED only via verified path or fresh enrollment)
→ `WORKSPACE`.

### PIN creation / confirmation
`PinSetupViewModel` holds `PinSetupUiState` (provided). Validates via
`PinPolicy.isValidPin`/`pinsMatch`; on success calls store; on mismatch shows
inline error and returns to CREATE. Never stores partial PIN.

### Incorrect PIN
`PinEntryViewModel` verifies via `PinKdf.verify(pin, store.loadVerifier())`.
Failure → `authThrottleStore.recordFailure(now)` → UiState shows generic
"Incorrect PIN" + lockout countdown when `isLockedOut`. Success →
`recordSuccess()` + `sessionManager.unlock()` + navigate back.

### Forgotten PIN
**No recovery/backdoor in this submission.** Documented limitation: the only
recovery is uninstall/reinstall (data loss) — stated honestly in privacy screen.
Do NOT implement a universal reset.

### Session expiration / backgrounding / process death
`ShadowNetApplication` → `SessionManager.onAppBackgrounded()` locks on ON_STOP;
idle timeout locks after 180 s. Process death → new `SessionManager` starts
LOCKED. NavController restores back stack; `RequireSession` guards bounce any
protected destination to `AUTH`.

### Return to calculator
AUTH screen always offers "Return to calculator" → `navController.popBackStack`
to CALCULATOR (or `navigate(CALCULATOR)` with popUpTo). Workspace offers "Lock"
→ `sessionManager.lock()` + navigate CALCULATOR.

## Files (Agent 02 owns)

- `feature/auth/presentation/PinSetupScreen.kt`, `PinSetupViewModel.kt`,
  `PinEntryScreen.kt` (route AUTH), `PinEntryViewModel.kt`, `PinPad.kt`
  (shared pad composable used by all three screens).
- May modify: `app/MainActivity.kt` (NavHost), `feature/calculator/**` (defects),
  `feature/auth/**`, `app/src/test/**` additions.
- May NOT modify: `core/security/*` (report bugs instead), theme tokens,
  `AndroidManifest.xml` (no new components needed), Gradle files.

## Accessibility requirements for auth

PIN pad keys: ≥48 dp, `Role.Button`, contentDescription "digit N"/"Delete";
dots convey length via `stateDescription` ("4 of 6 digits") not color alone;
lockout announced via polite live region; no timed interaction; hardware
keyboard digits must work (use `clickable`/focusable keys, not custom gestures).

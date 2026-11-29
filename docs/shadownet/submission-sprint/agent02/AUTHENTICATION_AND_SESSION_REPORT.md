# Agent 02 — Authentication & Session Report

## PIN setup (`pin_setup` / `pin_confirm`)

- `PinSetupViewModel` implements CREATE → CONFIRM → DONE. First PIN held only in a
  private in-memory `pendingPin` field; cleared on mismatch, process-safe by design
  (process death restarts at CREATE — pending PIN is intentionally unrecoverable).
- `PinPolicy.isValidPin` (6–8 digits) gates CREATE→CONFIRM; `pinsMatch` gates enrollment.
- PBKDF2-HMAC-SHA256 (120k iterations, 32-byte salt, 32-byte hash) via `PinKdf.createVerifier`
  runs on `Dispatchers.Default` — off the UI thread.
- Only the `PinVerifier` is persisted through `PinCredentialStore.saveVerifier`
  (Keystore-sealed blob). Raw PIN never touches state that survives composition,
  `SavedStateHandle`, logs or nav args.
- `isEnrolled` guard blocks re-setup over an existing credential with an inline error.
- `PinSetupScreen`: masked dot indicators (count via semantics `stateDescription`,
  digits never rendered), per-step titles, inline live-region errors, explicit
  Continue/Confirm action, "Return to calculator" always available, hardware-keyboard
  input via `PinKeyboardInput`.

## PIN entry (`auth`)

- `PinEntryViewModel` loads the sealed verifier once at init (`loadVerifier()`;
  `null` → fail closed).
- `PinKdf.verify` (constant-time `MessageDigest.isEqual`) on `Dispatchers.Default`;
  injectable `verifyCredential` for tests.
- Duplicate submissions rejected via `isVerifying` + generation counter discards stale results.
- Failures → `AuthThrottleStore.recordFailure(elapsedRealtimeMs)`; ≥3 failures →
  `5s·2^n` backoff capped 300 s, persisted in SharedPreferences (survives process death).
- Lockout UI: generic "Incorrect PIN." plus polite live-region countdown
  ("Try again in Ns"), refreshed by a bounded ticker; input and verify disabled while locked.
- Success → `recordSuccess()` + `sessionManager.unlock()`; screen observes
  `SessionManager.state` and navigates on UNLOCKED.
- Corrupt/unreadable credential or missing enrollment → `credentialReady=false`,
  explanatory message, pad disabled, only "Return to calculator" offered.
  **No silent re-enrollment path** — protects existing private data from orphaning.
- No universal reset PIN, no bypass, no demo credential.

## Session lifecycle

- `SessionManager` (core, frozen) starts LOCKED every process; `ShadowNetApplication`
  already wires `ProcessLifecycleOwner` ON_STOP → `onAppBackgrounded()` (locks,
  `LOCK_ON_BACKGROUND=true`).
- Idle lock: `SessionManager`'s own 180 s timer is reset by
  `MainActivity.onUserInteraction()` → `noteUserInteraction()` (fires for touch,
  key and generic-motion events; no-op while LOCKED). Verified the hook compiles and
  lint passes (an earlier `dispatchKeyEvent` override was replaced — restricted API).
- Explicit lock: protected placeholder "Lock" action → navigate to calculator +
  `sessionManager.lock()`. Real feature screens get the same contract via
  `NAVIGATION_INTEGRATION_CONTRACT.md`.
- Process-death recovery: session is in-memory LOCKED on restart; NavController
  restores the back stack, `RequireSession` re-guards protected destinations and
  redirects to `auth`.

## Test coverage (unit, JVM)

`PinViewModelTest` — invalid length, mismatch recovery, successful enrollment
(verifier shape, no raw PIN), max-length cap, already-enrolled block; correct/incorrect
auth, generic error, persistent lockout + countdown + restart persistence + expiry,
locked-out submission rejection, corrupt credential, unenrolled, short PIN.
All 48 unit tests pass (see TEST_RESULTS.md).

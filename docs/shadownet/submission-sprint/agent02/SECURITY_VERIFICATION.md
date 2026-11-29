# Agent 02 — Security Verification

Scope: authentication, session, protected navigation, calculator. Verified by source
review + unit tests; device-level verification pending (no authorized device).

## Credential handling

- [x] Raw PIN never persisted — only `PinVerifier` (salt + iterations + PBKDF2 hash)
      via `PinCredentialStore`; blob additionally sealed by `AndroidKeystoreAesProtector`.
- [x] Raw PIN never logged — no `Log.*`/`println` of PIN anywhere in `feature/auth`.
- [x] Raw PIN never in `SavedStateHandle`, navigation arguments, or `PinSetupUiState`/
      `PinEntryUiState` durable fields (entry length only via dot semantics).
- [x] First PIN held in private VM field only during CONFIRM; cleared on mismatch/DONE.
- [x] KDF: PBKDF2-HMAC-SHA256, 120 000 iterations, 32-byte salt/hash (`PinPolicy`).
- [x] Verification uses constant-time `MessageDigest.isEqual`.
- [x] Expensive derivation off UI thread (`Dispatchers.Default` in both VMs).

## Throttling & lockout

- [x] `AuthThrottleStore` persists `consecutiveFailures` + `lockoutUntilElapsedMs`
      in SharedPreferences — survives process death (verified by restart-equivalent test).
- [x] Backoff `5s·2^n` capped 300 s after ≥3 failures (`AuthThrottlePolicy`).
- [x] Lockout countdown visible + accessible (live region); input/verify disabled.
- [x] `recordSuccess()` clears counters on valid PIN.

## Session & navigation

- [x] `SessionManager` starts LOCKED; `unlock()` only after `PinKdf.verify` success.
- [x] Background lock via `ShadowNetApplication` → `ProcessLifecycleOwner` ON_STOP.
- [x] Idle lock 180 s via `SessionManager` timer reset by `MainActivity.onUserInteraction()`.
- [x] Every protected route wrapped in `RequireSession` (renders nothing while LOCKED)
      + `ProtectedWindowEffect` (FLAG_SECURE).
- [x] Unauthorized deep-link/process-restore lands on guard → redirect to `AUTH`.
- [x] Explicit lock action returns to calculator and locks.
- [x] "Return to calculator" always available on setup/entry screens.

## Fail-closed conditions

- [x] `loadVerifier() == null` (corrupt/tampered/missing) → pad disabled, explanatory
      message, no re-enrollment offered, session cannot unlock.
- [x] Unenrolled user reaching `auth` → blocked message, no bypass.
- [x] `isEnrolled` guard prevents overwriting an existing credential via setup.
- [x] No universal PIN, demo credential, hidden gesture, or back-door anywhere
      (grep-verified: no `7777`, no hardcoded verifier).

## Calculator privacy

- [x] Calculator is public surface; expression state in `SavedStateHandle` is
      non-sensitive by design.
- [x] History remains plaintext SharedPreferences — documented foundation limitation,
      unchanged (protected features must use `SecureStore`, not this repo).

## Foundation-defect report to Agent 06

None found in `core/security` primitives. Two integration notes (not defects):

1. `SharedPreferencesPinCredentialStore.loadVerifier()` fails closed on corruption —
   good; but `isEnrolled` remains `true` (prefs key still present), so the calculator
   lock icon routes to `auth`, which then shows the blocked state. Consistent UX.
2. `SpokenMath` (core/accessibility) does not know `exp/sec/csc/cot/sinh/cosh/tanh`;
   new keys will be spoken literally. Cosmetic; flag for Agent 06 if aliases wanted.

## Not verified here

- FLAG_SECURE behavior on device, TalkBack traversal, throttle timing under real
  elapsed-realtime, Keystore behavior across reinstall — require instrumented/device
  acceptance by Agent 06/owner.

# SNET-07.2 — Report 01: Biometric Authentication Architecture

Baseline: `3b24aa9` (SNET-07.1). Scope: optional fingerprint unlock layered on
the existing PIN/session architecture. PIN remains the primary credential;
biometrics are disabled by default and are never a second session authority.

## Components (`core.security`)

| Type | Responsibility |
|---|---|
| `BiometricAuth.kt` | `BiometricAvailability` probe enum (API level, `BIOMETRIC_STRONG` hardware check, enrollment check via `BiometricManager`), `BiometricPinBinding.fingerprint` (SHA-256 of the serialized `PinVerifier`), prompt result/failure types. |
| `AndroidBiometricKeyGuard.kt` | `BiometricKeyGuard` implementation. Android Keystore AES-256-GCM key, alias `shadownet_biometric_unlock_v1`, `setInvalidatedByBiometricEnrollment(true)`, `setUserAuthenticationParameters(0, BIOMETRIC_STRONG)` (API 30+; below that the feature reports unavailable rather than weakening). Seals/opens a 32-byte random unlock token as `iv(12) ‖ ciphertext ‖ tag`. `isKeyInvalidated` detects `UserNotAuthenticatedException`/`InvalidKeyException` recursively. |
| `BiometricCredentialStore.kt` | `SharedPreferencesBiometricCredentialStore`: `enabled` flag, sealed token (base64), PIN-verifier fingerprint. No fingerprint data, no PIN material, no plaintext secrets beyond the already-sealed token. |
| `BiometricFeature.kt` | Orchestrator. Injectable `availabilityProbe` + `BiometricKeyGuard` for JVM testing. `verifyPinForEnable`, `beginUnlock`, `beginEnable`, `disable`, `refresh`, `onPrivateDataWiped`, `isUnlockOffered()`. Monotonic `attemptSeq` drops stale prompt callbacks. |

## Flow

1. **Enable (Privacy settings → "Fingerprint unlock" switch):** requires
   `BiometricAvailability.AVAILABLE` → PIN re-verification dialog
   (`BiometricPinConfirmDialog`, full-screen `Dialog` + shared `PinPad`, not
   the clipped `AlertDialog` text slot) → `BiometricPrompt` with a
   `CryptoObject` over the auth-bound key → on success the random token is
   sealed and `enabled=true`.
2. **Unlock (PIN entry screen, "Unlock with fingerprint" button — also the
   entry window itself, per owner request):** shown only when enabled +
   hardware available + session `LOCKED`. `beginUnlock` authenticates and
   opens the sealed token; success calls `SessionManager.unlock()` — the
   identical transition a verified PIN produces. `onAuthenticated` then
   navigates exactly as PIN success does.
3. **Revoke:** `disable()`, `onPrivateDataWiped()` (wired through
   `SecureStoreAppDataController.privateDataCleanup`), PIN change
   (verifier fingerprint mismatch on `refresh()`), biometric-enrollment
   change (Keystore invalidation → key unusable → treated as revoked),
   unreadable/corrupt sealed state.

## Security properties

- `BIOMETRIC_STRONG` only; `DEVICE_CREDENTIAL` / `BIOMETRIC_WEAK` are never
  requested — no silent fallback to device PIN/pattern.
- The Keystore key requires fresh user authentication per crypto operation;
  successful decrypt *is* the proof. `setInvalidatedByBiometricEnrollment`
  makes enrollment changes invalidate the key automatically.
- Stored state contains no fingerprint data and no PIN; the token is random
  and sealed — copying prefs yields ciphertext that cannot be opened without
  the device Keystore key + live biometric.
- Stale-callback safety: each prompt attempt gets a sequence number; late
  callbacks from cancelled/superseded/revoked attempts are dropped, and the
  unlock path re-checks `attempt`, `store.isEnabled`, session state and
  activity liveness before calling `unlock()`.
- PIN-only mode is the default and always available; the settings copy
  explains biometric coercion risk explicitly.
- `MainActivity` is now `FragmentActivity` (required by `BiometricPrompt`).

## PIN entry UX changes (owner request)

- PIN entry auto-submits: 8 digits verify immediately; 6–7 digits verify
  after a 700 ms pause (allows longer PINs). Correct → dots turn green and
  the workspace opens automatically; wrong → dots turn red for ~900 ms,
  "Incorrect PIN" live-region message, entry clears for retry. The explicit
  "Unlock" button remains as a fallback path.
- Lock screen content is vertically centered (`Arrangement.Center`, removed
  the bottom-weight spacer).
- Cold start: `ShadowNetApplication.activityHasRun` (process-scoped) detects
  process-death recreation vs config change; `ShadowNetNavHost` then resets
  the restored back stack to `CALCULATOR`, so reopening the app never lands
  on the lock screen.

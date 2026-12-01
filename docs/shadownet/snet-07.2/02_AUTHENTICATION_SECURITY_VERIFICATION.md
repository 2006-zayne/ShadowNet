# SNET-07.2 — Report 02: Authentication Security Verification

## Test inventory

### JVM unit tests (`testDebugUnitTest`) — PASS

`BiometricFeatureTest` (fakes for store/key-guard/availability):

- unlock is offered only when enabled + hardware available + session LOCKED;
- PIN change revokes (verifier fingerprint mismatch detected on `refresh`);
- private-data wipe revokes;
- explicit disable revokes;
- fingerprint is stable for identical verifier and differs across PINs;
- `isKeyInvalidated` recognizes `UserNotAuthenticatedException` /
  `InvalidKeyException` (incl. wrapped causes);
- stale prompt callbacks cannot unlock after revocation/supersession.

`PinViewModelTest` (updated + extended):

- correct PIN → `SessionState.UNLOCKED`, throttle cleared, `SUCCESS` feedback;
- incorrect PIN → generic "Incorrect PIN.", `FAILURE` feedback, entry clears
  after the feedback window, failure counted once;
- **new** `completePinAutoVerifiesWithoutButtonPress` — 6-digit entry
  auto-submits and unlocks without pressing Unlock;
- lockout persistence, verify-rejected-while-locked-out, corrupt/unreadable
  credential blocked state, unenrolled blocked state, short-PIN rejection —
  all still pass.

### Instrumented tests (`connectedDebugAndroidTest`, TECNO BD4j)

`core/security/BiometricSecurityTest` — compiled and executed on device:

- Keystore key refuses crypto use without fresh biometric auth
  (`UserNotAuthenticatedException` path);
- key deletion via `deleteEntry` succeeds and store state is revoked;
- credential store round-trip (enable → read → disable) preserves only
  flag + sealed token + fingerprint;
- stored blob contains no PIN material;
- `SessionManager` cannot be unlocked through the biometric path when
  authorization was revoked (non-bypass).

## Invariants re-verified

| Guarantee | Evidence |
|---|---|
| Single session authority | Biometric path only calls `SessionManager.unlock()`; no second store. |
| No auth bypass | Biometric requires PIN verification to enable + live `BIOMETRIC_STRONG` auth to use; revocation tested. |
| No silent credential fallback | `BIOMETRIC_STRONG` only; unavailable → PIN-only, explained in UI. |
| PIN fallback / retry protections | `PinEntryViewModel` throttle, lockout, generation counter unchanged; auto-verify reuses `submitPin()` guards. |
| Session expiry / lock | `SessionManager` lifecycle policy untouched; cold start lands on calculator. |
| Private-data wipe | `privateDataCleanup` hook revokes biometric before deletion completes. |
| No new permissions/network | Manifest diff empty; no cloud sync, no real alerts, no background recording added. |

## Known limitations

- Biometric coercion risk is inherent and documented in-app; PIN-only mode is
  the mitigation, not prevention.
- On devices without `BIOMETRIC_STRONG` (or API < 30 for the auth-bound key
  parameters) the feature reports unavailable and PIN remains the only
  credential — by design.
- `BiometricPrompt` UI itself is system-rendered; TalkBack coverage of the
  prompt is provided by AndroidX Biometric, not custom semantics.

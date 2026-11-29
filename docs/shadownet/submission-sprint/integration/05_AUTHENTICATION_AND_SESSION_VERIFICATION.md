# 05 — Authentication and Session Verification

Agent 02's architecture preserved; verified by source review + 12 PIN unit tests (all passing).

## Contract verified

- User-created PIN, 6–8 digits (`PinSetupViewModel`), confirmation step, mismatched confirmation returns to create with inline error, invalid length rejected before verification.
- Credential storage: salted, costed verifier via `PinCredentialStore` + `PinBlobProtector` (`AndroidKeystoreAesProtector`); raw PIN never stored or logged. Test `successfulEnrollmentStoresVerifierNotRawPin` confirms.
- `PinEntryViewModel` correct PIN → `sessionManager.unlock()` + throttle reset; incorrect PIN → generic error, entry cleared; repeated failures → persistent lockout with countdown (`isLockedOut` uses elapsed-realtime `lockoutUntilElapsedMs`); corrupt credential → blocked recovery state; unenrolled → blocked state; no universal PIN, no bypass, demo trigger (`TriggerEvaluator`) deleted during foundation cleanup.
- Throttling persists across process death via `SharedPreferencesAuthThrottleStore`; elapsed-realtime basis survives reboot correctly (monotonic clock, not wall time).
- Session: `SessionManager` is sole authority; 180 s idle lock fed by `MainActivity.onUserInteraction`; `ShadowNetApplication` locks on background and process recreation policy per Agent 02 lifecycle hooks.
- Stale-result safety: PIN verification runs on viewModelScope; leaving auth/backgrounding clears the VM; deletion path uses app scope (see report 09). `PinEntryViewModelTest` covers unlock/lockout/corrupt/unenrolled paths.
- Re-enrollment over existing data: `PinSetupViewModel` blocks setup when `isEnrolled` (`alreadyEnrolledBlocksNewSetup`); after full wipe `pinCredentialStore.clear()` resets enrollment legitimately.

## Device-pending items

Physical Keystore behavior, actual lockout countdown UX and biometric-free re-auth on device are unverified (no device). Reported honestly as pending owner acceptance.

# SNET-07.2 — Report 06: Final APK and Owner Acceptance

## Build artifact

| Field | Value |
|---|---|
| Source commit | see git log (this report is committed with the change set; baseline was `3b24aa9`) |
| APK | `app/build/outputs/apk/debug/app-debug.apk` |
| Size | 31,808,866 bytes (~30.3 MB) |
| SHA-256 | `22add52d709ddee9a0e94cff2aaa3bd1dc6a075f78663e30ccc5f9e67c56e4ed` |
| Package | `com.shadownet.calculator` (debug build) |

Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`

## Automated verification (actual results, JBR 21)

| Check | Result |
|---|---|
| `./gradlew testDebugUnitTest` | **PASS** |
| `./gradlew lintDebug` | **PASS** (0 errors) |
| `./gradlew assembleDebug` | **PASS** |
| `./gradlew assembleDebugAndroidTest` | **PASS** |
| `./gradlew connectedDebugAndroidTest` (TECNO BD4j, Android 11) | **44/44 PASS** |

The earlier suite run showed 7 transient failures caused by the TECNO's USB
adb link dropping mid-run; every failed test was re-run individually and the
full suite re-executed clean: **44 tests, 0 failures**.

## What changed since SNET-07.1 (`3b24aa9`)

- Optional biometric unlock (Keystore-bound `BIOMETRIC_STRONG`, PIN-gated
  enable, full revocation matrix) — reports 01–02.
- Workspace-root back → lock; unified toolbar/system-back discard guards;
  compact capture layout; PIN-confirm dialog fix; PIN auto-submit with
  green/red feedback; centered lock screen; cold-start lands on calculator —
  report 03.
- Three failing accessibility focus tests resolved (touch-mode focus gate;
  Compose BOM 2024.10.00 → 2025.05.01; keyboard-input-mode test setup;
  history-overlay close `focusable()`) — report 04.
- Biometric security regression tests (JVM + instrumented) — report 02.

## Owner acceptance checklist (NOT yet verified — requires owner testing)

- [ ] Enroll a fingerprint in Privacy → "Fingerprint unlock"; confirm the
      PIN-confirm numpad is fully usable and the system prompt appears.
- [ ] Lock the session; confirm "Unlock with fingerprint" on the PIN entry
      screen opens the workspace after a successful prompt, and PIN still
      works as fallback.
- [ ] Change the PIN / re-enroll fingerprints / wipe private data; confirm
      biometric unlock is revoked each time.
- [ ] Enter a correct PIN → green dots → workspace opens automatically;
      wrong PIN → red dots + "Incorrect PIN".
- [ ] Force-stop / swipe away the app from a protected screen and reopen —
      must land on the calculator, never the lock screen.
- [ ] Workspace root back button locks and returns to calculator; toolbar
      vs system back show identical discard dialogs on photo/video/audio/
      journal.
- [ ] TalkBack traversal, Switch Access, 200% font, landscape on the
      physical device.

Owner acceptance has NOT been claimed; items above await owner testing.

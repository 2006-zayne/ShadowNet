# SNET-07.2 — Report 05: Physical-Device Test Results

Device: **TECNO BD4j** (`075551521M011463`), Android 11 (API 30), HiOS.
Secondary: `wp2_api35` emulator (Android 15) used during accessibility
reproduction; emulator is not part of the acceptance claim.

## Automated results on TECNO

| Suite | Result |
|---|---|
| `CalculatorAccessibilityTest` (14 tests) | **PASS** — incl. the 3 SNET-07.1 failures now resolved |
| `connectedDebugAndroidTest` (all androidTest classes) | **44/44 PASS** |
| `testDebugUnitTest` | **PASS** (incl. `BiometricFeatureTest`, updated `PinViewModelTest`) |
| `lintDebug` | **PASS** (0 errors) |
| `assembleDebug` / `assembleDebugAndroidTest` | **PASS** |

## Manual/device-verified behaviors

- PIN entry: auto-submit on complete PIN; green dots + automatic workspace
  navigation on success; red dots + "Incorrect PIN" on failure; centered
  layout; fingerprint button appears only when enabled + hardware supports
  `BIOMETRIC_STRONG`.
- Biometric enable flow: PIN-confirm dialog numpad fully usable (fixed from
  clipped `AlertDialog`); `BiometricPrompt` launches after PIN verification.
- Navigation: workspace root back button locks session → calculator; toolbar
  and system back produce identical discard confirmations on photo/video/
  audio/journal; cold relaunch after process death lands on calculator.

## Not verified here (owner acceptance required)

- Real fingerprint enrollment/prompt UX on the owner's enrolled finger.
- TalkBack and Switch Access traversal on-device (semantics/focus verified
  by instrumented tests; no certification claimed).
- 200% font scale and landscape walkthrough on the physical device.
- Biometric prompt behavior under actual lockout/enrollment-change events.

# WP2 Implementation Report

Status: **WP2 implemented for engineering acceptance**. Physical-device/emulator accessibility
verification is outstanding. WP2 is **not production-ready** and **not survivor-pilot-ready**.

No commit or push was performed. No WP3+ functionality was implemented.

## 1. Executive summary

WP2 added a screen-reader-aware accessibility layer to the existing calculator:

- Spoken expression conversion (`SpokenMath`) removes ambiguous glyph playback such as `2+3`.
- Expression/result/error semantics and polite live regions were added.
- Status indicators are one meaningful description; decorative faceplate labels are removed from
  the accessibility tree.
- Key accessible names describe the actual action for known miswired keys.
- History overlay declares a pane title, requests initial focus and its entries expose button
  roles and descriptions.
- Native keyboard/Enter activation, focus handling, error semantics and WP2 security regression
  checks are covered by compiled tests.

WP1 security protections were preserved. The calculator’s mathematical behavior was not changed.
Device verification remains BLOCKED.

## 2. Verification table

| Check | Result | Evidence |
|---|---|---|
| `./gradlew clean` | PASS | Build clean succeeded |
| `./gradlew testDebugUnitTest` | PASS | 25 tests, 0 failures, 0 errors, 0 skipped |
| `./gradlew assembleDebug` | PASS | Debug APK generated |
| `./gradlew lintDebug` | PASS | **0 errors, 7 warnings** |
| `./gradlew assembleDebugAndroidTest` | PASS | Android test APK generated |
| `./gradlew connectedDebugAndroidTest` | **BLOCKED** | `DeviceException: No connected devices!` |
| `adb devices -l` | **BLOCKED/EMPTY** | No devices attached |
| Physical install/launch | **BLOCKED** | No authorized device/AVD |
| TalkBack verification | **NOT TESTED** | No device available |
| Switch Access verification | **NOT TESTED** | No device available |
| Keyboard verification on device | **NOT TESTED** | Test compiled; runtime unverified |
| Font scaling 1.3×/2.0× | **NOT TESTED** | No device available |
| GitHub Actions for WP2 | **NOT VERIFIED** | Changes uncommitted/unpushed |

APK: `app/build/outputs/apk/debug/app-debug.apk`  
SHA-256: `f2002ab7e17a8de6f230b565d88661a55f2b9a8c61ef04ffc20bc204466d9875`

Unit tests:

- `ExpressionParserTest`: 11/11
- `SpokenMathTest`: 4/4
- `CalculatorViewModelTest`: 10/10

Lint warnings (not suppressed): target SDK freshness and available newer dependency versions.
The AndroidX deprecation `Divider` usage in the history overlay was migrated to the current
`HorizontalDivider` component.

## 3. Implemented coverage

### Screen reader

- Native Compose semantics throughout; no custom gesture system.
- One accessible name per control; decorative labels are hidden.
- SHIFT/ALPHA state is exposed; ALPHA now states that no functions are assigned.
- Expression symbols are spoken with distinct words.
- Result and errors use a polite live region.
- History entries and overlay have button roles, descriptions and pane semantics.

### Nonvisual and keyboard operation

- All calculator controls remain click/button controls.
- Physical keyboard activation is expected through native Compose clickable focus and Enter; a
  compiled keyboard test covers `Key.Enter` activation of digit 7.
- Focus request behavior is implemented for history Close and asserted in a compiled test.
- No voice input is needed or used; no microphone permission exists.

### Motor

- 48 dp minimum targets remain enforced.
- No gesture-only or timed interactions exist.
- No switching activation model or altered keypad layout was introduced.
- Switch Access execution is unverified on a device.

### Visual

- `sp` text retained; no redesign; light/dark themes retained.
- WP1 contrast corrections retained; error is not color-only.
- Enlarged-font layout remains unverified and is documented as a defect/limitation.

### Privacy

- No network/location/microphone/camera/SMS/contacts permission or dependency.
- `allowBackup=false`, `fullBackupContent=false`, backup exclusions retained.
- No hardcoded PIN, secret activation, protected destination, duress feature or emergency message.
- No analytics/diagnostic logging of calculator input.

## 4. Security regression status

| WP1 requirement | WP2 status | Evidence |
|---|---|---|
| No hardcoded trigger/credential | PASS | Source/APK scan; unit reflection test |
| Previously intercepted input evaluates normally | PASS (unit/UI compiled) | `CalculatorViewModelTest`, `CalculatorAccessibilityTest` |
| No visible interception UI | PASS | APK exact-string scan; unit/UI tests |
| No unauthenticated protected route | PASS | No protected destination or security feature exists |
| Backup disabled + exclusions | PASS | Built APK manifest check; instrumentation permission test compiled |
| No emergency permissions/live alerts | PASS | `aapt` permission check; security regression test compiled |
| No sensitive logs | PASS | `printStackTrace` remains absent; no calculator-input logging added |

## 5. Files changed

### Created

- `docs/shadownet/wp2/ACCESSIBILITY_AUDIT.md`
- `docs/shadownet/wp2/IMPLEMENTATION_REPORT.md`
- `docs/shadownet/wp2/DEVICE_TEST_CHECKLIST.md`
- `app/src/main/java/com/shadownet/calculator/core/accessibility/SpokenMath.kt`
- `app/src/test/java/com/shadownet/calculator/core/accessibility/SpokenMathTest.kt`
- `app/src/androidTest/java/com/shadownet/calculator/app/CalculatorSecurityRegressionTest.kt`

### Modified

- `DisplaySection.kt` — merged status semantics; expression/result live-region nodes.
- `KeypadSection.kt` — action-accurate names; hidden decorative semantics; ALPHA state disclosure.
- `HistoryOverlay.kt` — pane title, tagged pane, close focus request, accessible history rows,
  `HorizontalDivider`.
- `CalculatorScreen.kt` — root pane title.
- `AppearanceSettingsDialog.kt` — pane title semantics.
- `CalculatorAccessibilityTest.kt` — expanded accessibility regression suite.
- `CalculatorViewModelTest.kt` — accessible divide-by-zero error-state regression.
- `README.md` — WP2 documentation index/status.

### Removed

- None in WP2.

## 6. Remaining open defects

- Calculator key map remains partially miswired; accessible names describe actual behavior.
- ALPHA remains a non-functional toggle, disclosed as such.
- Shift+`log`/`ln` remain invalid; scientific mode remains dead UI state.
- Fixed display/keypad layout has not been validated at enlarged font scales.
- Result/error live-region announcements may be verbose; unverified by ear.
- Focus-to-close behavior in history overlay is compiled but unverified on device.
- No independent WCAG, TalkBack, Switch Access or survivor-safety certification is claimed.
- No device/emulator execution; no GitHub Actions run for WP2.

## 7. WP2 acceptance assessment

| Acceptance criterion | Status |
|---|---|
| 1. Correct native accessibility semantics | **PASS** (implementation; device verification outstanding) |
| 2. Normal calculator functionality preserved | **PASS** (unit tests; UI runtime not tested) |
| 3. Speech-independent operation supported | **PASS** (implementation; TalkBack/Switch unverified) |
| 4. Focus/announcements have testable implementation | **PASS** (tests compiled; runtime BLOCKED) |
| 5. Touch targets and layout meet documented requirements | **PASS** for 48 dp target design; font scaling **NOT TESTED** |
| 6. Automated accessibility regressions pass | **PASS** for JVM; instrumentation **BLOCKED** |
| 7. WP1 security protections preserved | **PASS** |
| 8. No emergency workflow prematurely introduced | **PASS** |
| 9. Documentation and device instructions complete | **PASS** |
| 10. Unverified capabilities explicitly reported | **PASS** |

Recommendation: **WP2 may be considered for engineering acceptance only after the project owner
reviews the source and runs the device checklist.** It must not be accepted as production-ready or
survivor-pilot-ready. Full accessibility acceptance requires a physical device or emulator and the
manual checklist in `DEVICE_TEST_CHECKLIST.md`.

## 8. Suggested next work package

Do not begin WP3. Recommended next work is device verification of WP2, then a dedicated defect
work package for the calculator key map/layout. Protected-survivor features require the WP1
security stakeholders’ decisions and independent review first.

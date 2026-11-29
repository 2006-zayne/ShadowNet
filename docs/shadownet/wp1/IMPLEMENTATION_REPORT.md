# WP1 Implementation Report

Status: **implemented for engineering acceptance**. No commit or push was performed. The project
owner must review the working tree and perform the first commit.

## 1. Executive summary

WP1 establishes the engineering foundation without rewriting the existing Kotlin/Compose
calculator:

- Gradle wrapper pinned to 8.13 with the official distribution checksum and regenerated wrapper
  files; AGP 8.7.2, Kotlin 2.0.21 and the existing Compose BOM were retained.
- The demo credential trigger, interception banner/states, associated callbacks and the hidden
  SHIFT+AC exit were removed. Previously intercepted four-digit input now evaluates normally.
- Logical package boundaries separate the Android host, shared accessibility/design system and the
  calculator domain/data/presentation layers.
- A reusable native Compose accessible key foundation was added, including a native equals click
  action, accessible names/state descriptions, 48 dp targets and representative key semantics.
- Backup is disabled and app data excluded from backup/device transfer; no sensitive logging or
  dangerous permissions were added.
- Unit/regression tests, Compose UI test infrastructure, a wrapper-only deployment script, a
  pinned GitHub Actions workflow, architecture/security documentation and this report were added.

No WP2 or emergency-assistance functionality was implemented. Device installation and UI test
execution are **BLOCKED** because no authorized device or runnable AVD is available.

## 2. Files created, modified and removed

### Created

- `.github/workflows/android-ci.yml`
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/androidTest/java/com/shadownet/calculator/app/CalculatorAccessibilityTest.kt`
- `app/src/test/java/com/shadownet/calculator/feature/calculator/presentation/CalculatorViewModelTest.kt`
- `app/src/main/java/com/shadownet/calculator/app/CalculatorViewModelFactory.kt`
- `app/src/main/java/com/shadownet/calculator/core/accessibility/AccessibleCalculatorKey.kt`
- `app/src/main/java/com/shadownet/calculator/feature/calculator/domain/CalculationHistoryItem.kt`
- `docs/shadownet/architecture/ARCHITECTURE.md`
- `docs/shadownet/architecture/DECISIONS.md`
- `docs/shadownet/security/THREAT_MODEL.md`
- `docs/shadownet/security/SECURITY_ARCHITECTURE.md`
- `docs/shadownet/wp1/IMPLEMENTATION_REPORT.md` (this file)
- Regenerated `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar`

### Modified

- `gradle/wrapper/gradle-wrapper.properties`, `gradlew` (Gradle 8.13 + checksum)
- `app/src/main/AndroidManifest.xml` (activity package, backup policy)
- `app/src/main/java/com/shadownet/calculator/app/MainActivity.kt`
- `feature/calculator/presentation/{CalculatorUiState,CalculatorViewModel,CalculatorScreen}.kt`
- `feature/calculator/presentation/components/{DisplaySection,KeypadSection,HistoryOverlay}.kt`
- `core/designsystem/theme/Color.kt`
- Test package/import updates in the existing parser test
- `deploy_to_device.sh`, `.gitignore`, `README.md`

### Moved / architectural renames

- `MainActivity.kt` → `app/MainActivity.kt`
- `engine/ExpressionParser.kt` → `feature/calculator/domain/ExpressionParser.kt`
- `ui/theme/*` → `core/designsystem/theme/*`
- `ui/{CalculatorUiState,CalculatorViewModel,CalculatorScreen}.kt` →
  `feature/calculator/presentation/*`
- `ui/components/*` → `feature/calculator/presentation/components/*`
- `ui/HistoryPersistenceManager.kt` → `feature/calculator/data/CalculatorHistoryRepository.kt`
  (rewritten as an injectable interface + SharedPreferences implementation)

### Removed

- `app/src/main/java/com/shadownet/calculator/security/TriggerEvaluator.kt`
- Hardcoded demo credential and `SampleSecurityTriggerEvaluator` wiring
- Interception banner, lock icon, `SECURITY HOOK TRIGGERED`, `INTERCEPTED`, `isIntercepted`,
  `interceptionMessage` and related colors/callbacks
- Hidden SHIFT+AC exit behavior and the misleading `OFF` secondary label
- `printStackTrace()` in history loading
- Generated `.gradle/`, `.idea/`, `build/` and `app/build/` files from Git tracking; `local.properties`
  is no longer tracked. Files remain on disk where useful.

No commits or pushes were made.

## 3. Build-system changes

- Wrapper distribution: `gradle-8.13-bin.zip`.
- Official SHA-256:
  `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`.
- Wrapper JAR regenerated with Gradle 8.13; SHA-256
  `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`.
- `./gradlew` is the canonical build path. The deployment script no longer selects a global
  Gradle or a hard-coded Gradle distribution.
- AGP 8.7.2, Kotlin 2.0.21, Compose BOM 2024.10.00 and existing dependency versions were retained.
  No unrelated dependency upgrade was made.
- JDK requirement: JDK 17+; verified with JetBrains Runtime 21.0.11. Android SDK platform 35 is
  required. `local.properties` may contain the local `sdk.dir` and is intentionally untracked.
- Lint dependencies resolve through the declared repositories; lint was executed, not disabled or
  suppressed.
- The old `gradlew` script was regenerated because the prior script incorrectly concatenated
  multiple command-line arguments.

## 4. Security trigger removal

- Removed `TriggerEvaluator.kt`, `SampleSecurityTriggerEvaluator`, the hardcoded numeric credential
  and all `MainActivity` wiring.
- Removed interception state from `CalculatorUiState`, all ViewModel branches, the visible banner,
  lock content description, interception colors and the `INTERCEPTED` result path.
- Removed the unused equals long-press callback/gesture path; equals now uses a native click.
- Removed hidden SHIFT+AC task-exit behavior. SHIFT then AC now clears calculator state only.
- Previously intercepted four-digit input (`1234` in the regression test) is ordinary input and
  evaluates normally.
- No replacement PIN, secret sequence, authentication gate, protected destination or emergency
  feature was added. No debug flag retains the demo.
- Exact APK scan found none of: `SECURITY HOOK TRIGGERED`, `INTERCEPTED`, `Security Intercepted`,
  `SampleSecurityTriggerEvaluator`, `TriggerEvaluator`, `isIntercepted`, `interceptionMessage`.
  A case-insensitive scan finds generic Kotlin coroutine symbols containing the substring
  “intercepted”; those are unrelated to the removed demo.

## 5. Architecture changes

Implemented structure:

```text
com.shadownet.calculator
├── app                 # MainActivity + ViewModel factory
├── core
│   ├── accessibility   # AccessibleCalculatorKey
│   └── designsystem    # theme, colors, typography, theme preference
└── feature/calculator
    ├── domain          # pure expression engine + history model
    ├── data            # history repository interface + SharedPreferences implementation
    └── presentation    # state, ViewModel, screen/components
```

- `CalculatorViewModel` is now a plain `ViewModel` with an injected
  `CalculatorHistoryRepository`; Android storage construction moved to the app factory. This keeps
  the ViewModel JVM-testable.
- Domain code has no Android/UI dependency; data depends only on domain; presentation depends on
  domain/data interfaces; app composes the graph.
- `core/security` and `core/testing` were intentionally not created because WP1 has no production
  security implementation and empty placeholder packages were prohibited. The future location is
  documented in the architecture/decisions files.

See `docs/shadownet/architecture/ARCHITECTURE.md` and `DECISIONS.md`.

## 6. Accessibility foundation

- Added `core/accessibility/AccessibleCalculatorKey` using native Compose `clickable`,
  `Role.Button`, explicit content descriptions, optional state descriptions,
  `minimumInteractiveComponentSize()` and a single focusable clickable node.
- Applied it to equals, digits, operators, AC/DEL and SHIFT/ALPHA/MODE/angle controls.
- Equals now exposes accessible name **“Equals”**, a native click action and a 48 dp target.
  It no longer relies on pointer gestures or long-press state.
- SHIFT and ALPHA expose accessible names and `"On"`/`"Off"` state descriptions; the angle control
  exposes `"Degrees"`/`"Radians"`.
- Representative keys have stable test tags and explicit names such as `7`, `Plus`,
  `All clear`, `Delete`.
- Text uses `sp`; controls do not rely on color alone (active modifiers also change border/state
  text and expose semantics).
- Contrast tokens were corrected for ALPHA, DEL, AC and error text; ALPHA and DEL/AC now use dark
  text on their accent backgrounds. This is a foundation correction, not a complete contrast audit.
- No mandatory voice interaction or complex gesture was introduced.

**Not claimed:** full WCAG conformance, complete TalkBack/Switch Access flow, responsive large-font
layout, or full keypad label correctness. These remain WP2 work.

## 7. Privacy protections

- `android:allowBackup="false"` and `android:fullBackupContent="false"` in the manifest.
- `data_extraction_rules.xml` excludes shared preferences, files and databases from cloud backup
  and device-to-device transfer. This was verified in the built APK manifest
  (`allowBackup=0x0`, `fullBackupContent=0x0`, data-extraction resource present).
- No sensitive logging: removed `printStackTrace`; history parse failures return an empty list
  without logging calculator contents.
- Permissions: no dangerous permissions. `aapt dump permissions` shows only the AndroidX-generated
  `com.shadownet.calculator.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- Exported components: the app manifest exports only the launcher activity. Debug dependencies add
  exported `PreviewActivity`/test `ComponentActivity` entries to the debug APK; the merged manifest
  shows them as debug-only tooling and the app declares no protected destination.
- `local.properties`, generated build outputs, IDE state, keystores, private keys, credentials,
  APKs and capture directories are excluded. The wrapper JAR is explicitly excepted from `*.jar`.
- Existing calculator history is documented as **plaintext**. Backup/transfer exclusion reduces
  propagation but does not encrypt it or protect a compromised/rooted device.
- Ordinary calculator screenshots remain enabled. Future protected-session screenshot,
  recent-app and lifecycle policies are documented as requirements only.

The initial repository history contained tracked `.gradle/`, `.idea/`, `build/`, `app/build/` and
`local.properties`. WP1 removes them from the index for the next commit; the existing commit/remote
history cannot be rewritten without the owner's explicit decision. The `local.properties` path in
history is only the local SDK path, not a secret, but it should not be published further.

## 8. Test results and exact commands

Environment: JDK 21 (verified with JetBrains Runtime 21.0.11), Android SDK platform/build-tools 35.

| Command | Result |
|---|---|
| `./gradlew --version` | **PASS** — Gradle 8.13, Kotlin 2.0.21, launcher/daemon JVM 21.0.11 |
| `./gradlew clean` | **PASS** — `BUILD SUCCESSFUL` after generated build directories were removed |
| `./gradlew testDebugUnitTest` | **PASS** — `BUILD SUCCESSFUL`, 20 tests, 0 failures, 0 errors, 0 skipped |
| `./gradlew assembleDebug` | **PASS** — `BUILD SUCCESSFUL`, debug APK generated |
| `./gradlew lintDebug` | **PASS** — `BUILD SUCCESSFUL`, **0 errors, 7 warnings** (target/dependency freshness only; no suppression) |
| `./gradlew :app:assembleDebugAndroidTest` | **PASS** — `BUILD SUCCESSFUL`, instrumentation APK generated |
| `./gradlew connectedDebugAndroidTest` | **BLOCKED** — `DeviceException: No connected devices!` |
| `./deploy_to_device.sh` | **BLOCKED at device detection** — toolchain/SDK/adb detection succeeded; script exited before build/install because no authorized device was connected |

Unit test breakdown:

- `ExpressionParserTest`: 11 tests, 0 failures (all original parser tests preserved).
- `CalculatorViewModelTest`: 9 tests, 0 failures. Covers normal evaluation, previously intercepted
  four-digit input, SHIFT/ALPHA transitions, modifier reset, clear/no hidden exit, angle-unit
  transition, function-prefix deletion, history selection/clearing and absence of obsolete
  interception state/classes.

Compose UI tests (compiled, **not executed** without a device):

- equals native click/name/touch target,
- representative key names/targets,
- SHIFT state description,
- normal UI calculation,
- previously intercepted input,
- SHIFT+AC does not exit the activity,
- absence of obsolete interception text/semantics.

Lint warnings (not suppressed): `OldTargetApi` (targetSdk 35 versus a newer available API) and six
`GradleDependency` freshness warnings. No lint dependency resolution failure occurred.

## 9. APK generation and device verification

- APK: `app/build/outputs/apk/debug/app-debug.apk`
- Size: approximately 16 MB
- SHA-256: `8fca6598849e5037652d867eff361f073ce995c9e74d5c3e2db8e29d6797b8a5`
- `aapt dump badging`: package `com.shadownet.calculator`, minSdk 24, targetSdk 35, launcher label
  `Scientific Calculator`, launchable activity `com.shadownet.calculator.app.MainActivity`.
- Exact obsolete demo string/class scan of `classes.dex`: **none found**.
- Device inventory: `adb devices -l` returned no devices. No runnable AVD is configured.
- APK installation, launch and on-device instrumentation are therefore **BLOCKED**, not passed.
- The deployment script was exercised through toolchain and device detection; it reported the
  absence of an authorized device and did not build, install or launch.

## 10. CI configuration and verification status

`.github/workflows/android-ci.yml`:

- triggers on push and pull request;
- `permissions: contents: read`;
- pinned `actions/checkout` v4.2.2 and `actions/setup-java` v4.7.0 full commit SHAs;
- JDK 21 with Gradle cache;
- checks wrapper executable/JAR presence, distribution URL, official checksum and wrapper JAR
  SHA-256;
- runs `./gradlew clean`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`;
- uploads the debug APK with a pinned upload-artifact action;
- requires no Firebase, signing key, cloud credential or backend.

Local wrapper-integrity command was executed successfully. **A GitHub Actions run is NOT VERIFIED**
because WP1 was not committed or pushed.

## 11. Remaining technical debt

1. Miswired/decorative calculator keys and broken shift functions (`SHIFT` + `log`/`ln`); scientific
   mode is still a dead flag. WP2.
2. Fixed-height display/keypad layout and large-font/small-screen responsiveness. WP2.
3. Plaintext calculator history; unsuitable for evidence or emergency records.
4. No saved-state restoration for the expression buffer.
5. No full accessibility audit: complete labels, TalkBack/Switch Access/keyboard traversal,
   contrast matrix and large-font behavior remain WP2.
6. Debug-only exported tooling activities (`PreviewActivity`, test `ComponentActivity`) are present
   in the debug APK; a release build and export review remain before distribution.
7. No release signing, release CI, backend, authentication or protected destination.
8. Initial Git history still contains generated files and `local.properties`; WP1 untracks them but
   does not rewrite history.
9. Package/application ID `com.shadownet.calculator` still identifies the product; rename decision
   remains open.

## 12. Unresolved stakeholder decisions

- Authentication factor(s), credential strength, biometric/device-credential policy and accessibility
  alternatives.
- Whether a duress feature exists, its trigger/observable behavior/decoy/alert semantics, and
  recovery.
- Protected session timeout, screenshot/recents policy, notification policy and process-death
  behavior.
- Evidence encryption/key hierarchy and recovery/escrow model.
- Trusted-responder verification, authorization, revocation and audit.
- Backend provider, region, transport/authentication contract, retention and deletion.
- Application ID/package rename before public release.
- Dependency/target-SDK upgrade timing.
- Whether protected features require a separate Gradle module.

These are design decisions, not WP1 implementation gaps. No backend or cryptographic protocol was
selected.

## 13. WP1 acceptance checklist

| Criterion | Status | Evidence / note |
|---|---|---|
| Gradle wrapper uses a verified compatible version | **PASS** | 8.13 + checksum; `--version`, wrapper integrity script |
| Clean debug build succeeds | **PASS** | Clean followed by `assembleDebug` successful |
| Existing calculator tests pass | **PASS** | 11/11 parser tests |
| New regression tests pass | **PASS** | 9/9 ViewModel tests; 0 failures |
| Debug APK is generated | **PASS** | APK + SHA-256 recorded |
| Deployment script uses the wrapper | **PASS** | Wrapper-only; no global Gradle path |
| Application installs and launches where a device is available | **BLOCKED** | No connected device; `connectedDebugAndroidTest` failed with “No connected devices!” |
| Normal calculator functionality is preserved | **PASS** (logic) | Unit/state evaluation tests pass; device UI interaction **NOT VERIFIED** |
| Hardcoded credential is removed | **PASS** | Source/class/APK scan; no demo classes/strings |
| Interception banner and obsolete states are removed | **PASS** | Source/APK scan + reflection regression; UI assertion not executed |
| No unauthenticated protected route exists | **PASS** | No protected destination; app manifest exports only launcher; debug tooling exports documented |
| Equals key exposes a native accessibility action | **PASS** (implementation) | Native Compose `clickable`/button semantics; semantics assertion **NOT VERIFIED** without device |
| Representative accessible controls pass semantics tests | **NOT VERIFIED** | Tests compile; execution blocked by no device |
| Backup policy is explicitly configured | **PASS** | `allowBackup=false`, full backup false, data-extraction rules verified in APK |
| Repository hygiene is established | **PASS** (going forward) | `.gitignore`, generated files untracked, wrapper preserved; existing history not rewritten |
| CI configuration is present | **PASS** | Workflow present and locally wrapper-checked; GitHub run **NOT VERIFIED** |
| Threat model is documented | **PASS** | `docs/shadownet/security/THREAT_MODEL.md` |
| Security architecture is documented | **PASS** | `docs/shadownet/security/SECURITY_ARCHITECTURE.md` |
| No emergency permissions or live alert functionality introduced | **PASS** | No dangerous permissions/network/location/SMS/emergency code |

No criterion was marked FAIL. Unverified device/CI execution is explicitly BLOCKED or NOT VERIFIED.

## 14. Recommended WP2 scope

1. **Calculator correctness and layout:** fix key-map mismatches, unreachable percent/factorial,
   dead scientific mode, invalid shift+log/ln expressions; responsive layout and large-font support.
2. **Accessibility audit and remediation:** complete labels/focus order, TalkBack and Switch Access
   traversal, keyboard navigation, contrast matrix, 48 dp review across all controls and device
   verification. Execute the WP1 Compose tests on a real device/emulator as part of this.
3. **State/lifecycle hardening:** `SavedStateHandle` for in-progress expressions and lifecycle
   tests; decide ordinary-app screenshot/recents behavior.
4. **Repository/release readiness:** owner review of generated-file removals, package/application ID
   decision, release signing/CI and dependency upgrade plan.
5. **Do not begin protected/emergency implementation** until authentication, duress, recovery,
   screenshot/recents and backend decisions are approved and the security design has independent
   review. Any future activation code belongs in a host-level protection boundary, not in the
   calculator feature.

## Post-report verification note

The final accepted state is the working tree at the time of this report. No commit or push was
performed. The project owner should review the staged generated-file removals, untracked new files,
wrapper JAR and all source changes before committing.

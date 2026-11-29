# 01 — Current Project Condition (verified 2026-11-29)

## Repository

- Actual repo: `/home/zayne/Shadownet/ShadowNet` (nested inside `/home/zayne/Shadownet`).
- Remote: `origin git@github.com:2006-zayne/ShadowNet.git` — configured and reachable in config;
  push not yet attempted at audit time.
- Branches: `main` (tracks `origin/main`), `feat/shadownet-submission-foundation` (new).
- Commits: `b5b991b Initial commit`, `8f1941b Init`, `60ec27a` WP1/WP2 foundation.
- Pre-foundation state: large uncommitted WP1+WP2 changeset (package restructure,
  wrapper fix, accessibility work, new tests, docs, CI). Committed as `60ec27a`.

## Toolchain (verified)

| Item | Value |
|---|---|
| Gradle wrapper | 8.13 (checksum-pinned) |
| AGP | 8.7.2 |
| Kotlin | 2.0.21 (+ compose plugin 2.0.21) |
| Compose BOM | 2024.10.00 |
| compileSdk / targetSdk | 35 / 35 |
| minSdk | 24 |
| Java compatibility | 17 |
| **System Java** | Oracle JDK **27.0.1.1** — **incompatible with Gradle 8.13** |
| Working JDK | `~/.jdks/jbr-21.0.11` (JetBrains Runtime 21) — use `JAVA_HOME` |
| Android SDK | `/home/zayne/Android/Sdk` via untracked `local.properties` |
| ADB | `/usr/bin/adb`; **no devices attached** |

## Application entry points

- `AndroidManifest.xml`: single exported activity `.app.MainActivity` (launcher).
  `ShadowNetApplication` now declared as `android:name` (foundation change).
  `allowBackup=false`, `fullBackupContent=false`, data-extraction rules exclude all.
- `MainActivity` → `CalculatorScreen` + `CalculatorViewModel` (plain ViewModel,
  injected `CalculatorHistoryRepository`).
- No navigation component was present before foundation; `navigation-compose:2.8.5`
  and `lifecycle-process:2.8.6` added by foundation.

## Implemented features (verified in source)

- Scientific calculator: shunting-yard `ExpressionParser`, scientific keypad,
  SHIFT inverses, %/!, DEG/RAD, history overlay (20 items, plaintext prefs),
  theme dialog (system/light/dark), Casio styling, light/dark LCD.
- Accessibility: `AccessibleCalculatorKey` (48dp, Role.Button, names/state),
  `SpokenMath`, live-region result/error, pane titles, history focus request,
  keyboard activation tests (compiled, unexecuted).
- Security posture: demo trigger/credential/banner fully removed; backup disabled;
  no dangerous permissions; only launcher activity exported.
- Tests: 26 JVM unit tests passing; 3 androidTest classes compiled (~391 lines).

## Partially implemented / defective

- `isScientificMode` is a dead flag (always true; MODE key absent — only DEG/RAD).
- ALPHA key is disabled ("not available") — acceptable, disclosed.
- SHIFT+`log`→`10^(` and SHIFT+`ln`→`e^(` produce **invalid expressions**
  (trailing open paren → parse error). Confirmed defect (see report 04).
- `onFunctionClick`/`toggleAlpha` ViewModel paths remain but are unused by the UI.
- Expression buffer not saved across process death.
- Fixed-height keypad mitigated by `verticalScroll`; display `heightIn(210–280dp)`.
- Calculator history plaintext (documented limitation).

## Missing features (all greenfield)

PIN onboarding/confirmation, PIN authentication, session management, protected
navigation, workspace dashboard, trusted contacts, alert workflow + transport,
incident journal, support resources, privacy settings/data deletion, NavHost.

## Build/test status

Baseline run this session (JBR 21): `testDebugUnitTest` PASS (26/0 failures),
`lintDebug` PASS, `assembleDebug` PASS. Full details in report 02.

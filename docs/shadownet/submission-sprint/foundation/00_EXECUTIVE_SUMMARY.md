# 00 — Executive Summary (Foundation / Agent 01)

**Branch:** `feat/shadownet-submission-foundation`
**Baseline commit:** `60ec27a` (WP1/WP2 foundation state committed)
**Date:** 2026-11-29
**Package:** `com.shadownet.calculator` — Kotlin, Jetpack Compose, single `:app` module.

## 1. Current project condition

The repository is a **working scientific calculator** with WP1 (build fix, package
restructure, security-demo removal, backup lockdown, CI) and WP2 (accessibility
foundation) already implemented in the working tree — now committed. There is **no**
PIN, authentication, protected workspace, contacts, alerts, journal, resources or
privacy features yet. All protected features are greenfield.

- Git: `main` tracks `origin/main` (`git@github.com:2006-zayne/ShadowNet.git`).
  Foundation branch created from `main` at `60ec27a`.
- Working tree was dirty with the entire WP1/WP2 changeset; it is now committed.
- ADB: `adb devices -l` → **no devices attached**. No install/device verification possible.

## 2. Build status (verified this session)

| Check | Result |
|---|---|
| `./gradlew testDebugUnitTest` | PASS — 26 tests, 0 failures (run under JBR 21) |
| `./gradlew lintDebug` | PASS — 0 errors, warnings only (freshness/deprecations) |
| `./gradlew assembleDebug` | PASS — APK ~16 MB at `app/build/outputs/apk/debug/app-debug.apk` |
| `./gradlew assembleDebugAndroidTest` | PASS (compiled; not executed — no device) |
| `adb devices -l` | EMPTY |

**Environment caveat:** system `java` is Oracle JDK **27**, which Gradle 8.13 cannot
run on (`FAILURE: 27.0.1.1`). Builds must use `JAVA_HOME=$HOME/.jdks/jbr-21.0.11`
(JBR 21). This is documented in report 02 and must be observed by every agent.

## 3. What this foundation delivers

- Frozen navigation routes (`core/navigation/ShadowNetRoutes.kt`) and a
  `RequireSession` guard contract.
- Frozen PIN policy + implemented, compile-checked primitives:
  `PinPolicy`, `PinKdf`/`PinVerifier` (PBKDF2-HMAC-SHA256, 120k iterations),
  `AndroidKeystoreAesProtector`, `SharedPreferencesPinCredentialStore`,
  `AuthThrottleStore`/`AuthThrottlePolicy`, `SessionManager`, `FileSecureStore`.
- Design tokens: extended semantic color schemes, `ShadowSpacing`, `ShadowShapes`,
  `ShadowNetTheme`, and shared components (`ShadowButton`, `ShadowCard`,
  `ShadowNavRow`, `ShadowTextField`, `ShadowLoadingState`, `ShadowEmptyState`,
  `ShadowErrorState`, `ShadowConfirmDialog`, `ProtectedWindowEffect`).
- Feature contracts: TrustedContact, Alert* models + `AlertTransport` +
  `PendingAlertStore`, IncidentEntry + `IncidentJournalRepository`,
  `SupportResource`, `AppDataController`, and per-screen UI-state models.
- Manual DI: `AppDependencies` + `LocalAppDependencies` +
  `ShadowNetApplication` (process-lifecycle → session lock).
- New dependencies: `navigation-compose:2.8.5`, `lifecycle-process:2.8.6` only.
- 20 contract/plan documents (this directory).

## 4. Remaining functionality (all implementation-required)

PIN setup/confirm/auth screens and ViewModels; NavHost + protected navigation wiring;
workspace dashboard; contacts CRUD UI + repository impl; alert setup/confirm/status +
simulated transport + queue; journal CRUD + encrypted repository; support resources;
privacy settings + data deletion; calculator defect fixes; integration, APK, device
install. See report 19 for the readiness classification.

## 5. Key architecture decisions (frozen)

1. Single activity + Navigation-Compose; calculator is the start destination.
2. `SessionManager` (core/security) is the sole session authority; guards are
   defense-in-depth.
3. PIN = user-created, 6–8 digits, PBKDF2 verifier sealed by Android Keystore;
   persisted exponential-backoff throttling; lock on background + 3-min idle.
4. Private data (contacts, alerts, journal) → `SecureStore` (AES-GCM, Keystore-wrapped
   key); verifier → `PinCredentialStore`; nothing sensitive in plaintext prefs/logs.
5. Alerts go through `AlertTransport`; demo transport is simulation-only and labeled.
6. Manual DI via `AppDependencies`; feature VMs created per-destination with
   `viewModel(factory = …)`; no Hilt.
7. No Firebase, no new permissions, no WorkManager, no release signing required.

## 6. Recommended agent assignments

Unchanged from the brief (adjusted file ownership in report 15):
- **Agent 02** — auth + calculator defects + NavHost wiring.
- **Agent 03** — workspace UI + shared-component polish.
- **Agent 04** — contacts + alerts (repos, transport, queue, screens).
- **Agent 05** — journal + resources + privacy/data deletion.
- **Agent 06** — integration, regression, APK, device install.

## 7. Submission blockers

- **No device attached** — APK builds but cannot be installed/verified by agents.
- **JDK 27 on PATH** — every Gradle invocation needs `JAVA_HOME` set to JBR 21.
- All feature work is unimplemented; the critical path is Agent 02 (auth+nav)
  before Agents 03–05 can be exercised end-to-end.

## 8. Debug APK readiness

`assembleDebug` succeeds on the foundation branch. The APK currently contains only
the calculator + contract code (contracts compile; no feature UI yet). Final APK
readiness depends on agents 02–05 completing their slices.

# Agent 02 — Implementation Report

**Work package:** Authentication, calculator completion & protected navigation
**Branch:** `feat/agent02-auth-calculator`
**Base:** `7891d6ca5f5907101433bbebcdb0f1bba3b9d3c5` (`feat/shadownet-submission-foundation`, Agent 01)
**Worktree:** `/home/zayne/Shadownet/ShadowNet-agent02`
**Date:** 2026-11-29

## Scope delivered

| WP | Status | Summary |
|---|---|---|
| WP1 Calculator CALC-01–07 | Done | All seven defects resolved; parser + ViewModel regression tests added |
| WP2 Private-space entry | Done | Discreet lock affordance in calculator header → `pin_setup` (unenrolled) or `auth` (enrolled) |
| WP3 PIN setup | Done | `PinPad`, `PinSetupScreen`, `PinSetupViewModel` per frozen contracts |
| WP4 Authentication | Done | `PinEntryScreen`, `PinEntryViewModel` with persistent exponential backoff, lockout countdown, fail-closed credential handling |
| WP5 Protected navigation | Done | Single NavHost in `MainActivity`, `RequireSession` + `ProtectedWindowEffect` on every protected route, lifecycle locking wired |
| WP6 Accessibility | Done | 48 dp targets, button roles, masked-dot semantics, live regions, hardware keyboard, pane titles |
| WP7 Verification | Done | `testDebugUnitTest` 48/48 pass, `lintDebug` 0 errors, `assembleDebug` + `assembleDebugAndroidTest` build |

## Files changed / added

**Modified**
- `app/src/main/java/com/shadownet/calculator/app/MainActivity.kt` — full NavHost rewrite (was calculator-only)
- `app/src/main/java/com/shadownet/calculator/app/CalculatorViewModelFactory.kt` — repository injection + `SavedStateHandle` via `CreationExtras`
- `feature/calculator/.../CalculatorScreen.kt`, `CalculatorUiState.kt`, `CalculatorViewModel.kt`
- `feature/calculator/.../components/DisplaySection.kt`, `KeypadSection.kt`
- `feature/calculator/.../data/CalculatorHistoryRepository.kt` (id strategy support)
- `feature/calculator/.../domain/ExpressionParser.kt` (new function tokens)
- `app/src/test/.../CalculatorViewModelTest.kt`, `ExpressionParserTest.kt`
- `app/src/androidTest/.../CalculatorKeyMappingTest.kt`, `CalculatorAccessibilityTest.kt`

**Added**
- `feature/auth/presentation/PinPad.kt`, `PinSetupScreen.kt`, `PinSetupViewModel.kt`, `PinEntryScreen.kt`, `PinEntryViewModel.kt`, `AuthUiStates.kt` (frozen state contracts)
- `app/src/test/.../feature/auth/presentation/PinViewModelTest.kt`

## Contract compliance

- No `core/**` file modified. `ShadowNetRoutes`, `NavArgs`, `RequireSession`, `SessionManager`, `PinPolicy`, `PinKdf`, `PinCredentialStore`, `AuthThrottleStore`, design-system components consumed as frozen.
- No Gradle/manifest/resource edits. No new dependencies.
- No raw PIN in `SavedStateHandle`, logs, navigation arguments, or persisted state — verified by code review and unit tests.
- No universal PIN, demo credential, hidden gesture, or authentication bypass.

## Known limitations / handoff items

- Protected feature screens (workspace, contacts, alerts, journal, resources, privacy) are **temporary guarded placeholders** inside `MainActivity`. Agent 06 replaces `guardedPlaceholder(...)` calls with real screens; see `NAVIGATION_INTEGRATION_CONTRACT.md` and `INTEGRATION_HANDOFF.md`.
- `SpokenMath` (core-owned) speaks new function names literally (`exp`, `sec`, …); flag to Agent 06 if spoken aliases are wanted — core file, not modified.
- Instrumentation tests are **compiled but not executed** (no device/emulator authorized in this environment).

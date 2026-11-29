# Agent 02 — Test Results

Environment: worktree `ShadowNet-agent02`, `JAVA_HOME=$HOME/.jdks/jbr-21.0.11`
(JBR 21; system JDK 27 incompatible), `sdk.dir=/home/zayne/Android/Sdk`.

## Executed

| Task | Result |
|---|---|
| `./gradlew :app:testDebugUnitTest` | **PASS** — 48 tests, 0 failures, 0 errors |
| `./gradlew :app:lintDebug` | **PASS** — 0 errors, 12 warnings (all pre-existing/dependency-version + 1 modifier-order, since fixed) |
| `./gradlew :app:assembleDebug` | **PASS** — `app/build/outputs/apk/debug/app-debug.apk` (~17 MB) |
| `./gradlew :app:assembleDebugAndroidTest` | **PASS** — `app-debug-androidTest.apk` built |

## Unit test inventory (executed on JVM)

- `ExpressionParserTest` — 15 tests incl. CALC-01/04/05 regressions
  (`10^2`, `exp(0)`, `sec/csc/cot/sinh/cosh/tanh`, `2^-1`, `2^−1`, `2^3`).
- `CalculatorViewModelTest` — 15 tests: evaluation, SHIFT lifecycle, dead-state
  absence, angle unit, delete-prefix, history, SavedStateHandle restore ×2,
  unique history ids ×2, div-by-zero, new functions, announcements, obsolete-class absence.
- `PinSetupViewModelTest` — 5 tests: invalid length, mismatch recovery, enrollment,
  length cap, already-enrolled block.
- `PinEntryViewModelTest` — 8 tests: correct/incorrect auth, generic error,
  persistent lockout + countdown + restart persistence + expiry, locked-out rejection,
  corrupt credential, unenrolled, short PIN.
- `SpokenMathTest` — existing core tests, still passing.

## Compiled but NOT executed

Instrumentation tests (`app/src/androidTest`) — **no authorized device/emulator
available**; APKs compile cleanly:

- `CalculatorKeyMappingTest` (7 tests) — updated: SHIFT+log→`10^`, `eˣ`→`exp(`,
  ALPHA-absence assertion.
- `CalculatorAccessibilityTest` (13 tests) — updated: SHIFT-only state test,
  status description without "Scientific mode".
- `CalculatorSecurityRegressionTest` (2 tests) — unchanged (backup flag, permissions).

Manual/device checklist for Agent 06: PIN setup→confirm→auth flow on device,
lockout countdown timing, background/idle lock, process-death restore of
calculator expression and protected back stack, TalkBack pass on pad + keypad,
FLAG_SECURE recent-apps preview.

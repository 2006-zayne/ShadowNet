# Agent 02 — Integration Handoff

**Branch:** `feat/agent02-auth-calculator` @ worktree `ShadowNet-agent02`
**Base:** `7891d6c` (Agent 01 foundation). All gradle gates green (see TEST_RESULTS.md).

## What is ready to merge

- Complete calculator defect set CALC-01–07 (+CALC-08 documented).
- Full PIN onboarding (create/confirm) and authentication with persistent throttling.
- Single NavHost registering every frozen route; `RequireSession` +
  `ProtectedWindowEffect` enforced on all protected destinations.
- Session wiring: background lock (existing `ShadowNetApplication`), 180 s idle lock
  (`MainActivity.onUserInteraction`), explicit lock-to-calculator.
- Private-space lock entry point in calculator header.

## What Agent 06 must do

1. **Replace placeholders.** In `MainActivity.ShadowNetNavHost`, each
   `guardedPlaceholder(...)` call stands in for a real feature destination.
   Substitute Agents 03–05 screens **inside** the same guard wrapper
   (`RequireSession` + `ProtectedWindowEffect`), keeping nav-arg declarations.
   Then delete `guardedPlaceholder`, `TemporaryProtectedPlaceholder`,
   `PROTECTED_ROUTES` is still needed for post-auth resume — keep it.
2. **Preserve navigation helpers.** `returnToCalculator`,
   `lockAndReturnToCalculator`, `PinSetupDestination`, `PinEntryDestination` are
   private to `MainActivity.kt`; feature screens receive callbacks per
   `NAVIGATION_INTEGRATION_CONTRACT.md`.
3. **Verify on device.** Instrumented tests compiled, not run. Execute
   `connectedDebugAndroidTest` on an authorized device; manually verify PIN flow,
   lockout, background/idle lock, process-death restore, TalkBack.
4. **Optional core follow-ups (report only, do not silently change):**
   - `SpokenMath` lacks aliases for `exp/sec/csc/cot/sinh/cosh/tanh` — spoken
     literally today. Decide whether core should map them.
   - `SharedPreferencesPinCredentialStore.isEnrolled` stays true when the sealed
     blob is corrupt (fail-closed `loadVerifier`=null → auth shows blocked state).
     Behavior is correct; confirm UX copy is acceptable.

## Dependencies / integration notes for Agents 03–05

- Consume `LocalAppDependencies.current` inside your destination composable for
  `secureStore`, `sessionManager`, feature repositories.
- Do not add routes or a second NavHost; do not gate content manually —
  `RequireSession` handles it.
- Never pass sensitive payloads through nav arguments.
- Provide a lock affordance wired to the `onLock` contract.

## Known limitations

- Calculator history remains plaintext SharedPreferences (foundation-documented).
- PIN setup ViewModel holds pending PIN in memory only; process death mid-setup
  restarts at CREATE (by design).
- Lockout ticker is UI-side; authoritative state is the persisted throttle store.
- `PIN_CONFIRM` route renders the same setup screen/VM (step machine owns CONFIRM);
  acceptable per frozen route table — deep-linking to `pin_confirm` lands on CREATE.

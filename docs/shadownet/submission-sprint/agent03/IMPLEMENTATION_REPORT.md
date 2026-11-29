# Agent 03 — Implementation Report

- **Baseline:** `feat/shadownet-submission-foundation` @ `7891d6ca5f5907101433bbebcdb0f1bba3b9d3c5`
- **Branch:** `feat/agent03-workspace` (isolated worktree at `../agent03-workspace`)
- **Scope delivered:** WP1–WP6 — workspace dashboard, shared components,
  accessibility, tests, reports.

## Files created

| Path | Purpose |
|---|---|
| `core/designsystem/components/ShadowTopBar.kt` | Shared top app bar: title + paneTitle, optional back, optional lock action, trailing actions slot |
| `core/designsystem/components/ShadowStatusChip.kt` | Shared status chip: mandatory text label + `ShadowStatusTone`, merged "Status: …" semantics |
| `feature/workspace/presentation/WorkspaceViewModel.kt` | Dashboard state: combines the three repository flows into frozen `WorkspaceUiState` |
| `feature/workspace/presentation/WorkspaceViewModelFactory.kt` | `ViewModelProvider.Factory` taking the three repository interfaces |
| `feature/workspace/presentation/WorkspaceScreen.kt` | `WorkspaceScreen` (VM + `ShadowNetTheme` + `ProtectedWindowEffect`) and internal `WorkspaceDashboard`/`WorkspaceContent` + previews |
| `app/src/test/.../feature/workspace/presentation/WorkspaceViewModelTest.kt` | 8 JVM unit tests (fictional fixtures) |
| `app/src/androidTest/.../feature/workspace/presentation/WorkspaceScreenTest.kt` | 5 Compose semantics tests |
| `docs/shadownet/submission-sprint/agent03/*.md` | These reports |

## What was NOT modified

No edits to `MainActivity`, Gradle files, manifest, `res/`, `core/**` existing
files, other feature packages, or `AppDependencies`. The two new shared
components are additive files only, authorized by doc 15 for Agent 03.

## Design decisions

- **Repository injection:** `WorkspaceViewModel` takes the frozen interfaces
  `TrustedContactRepository`, `IncidentJournalRepository`, `PendingAlertStore`
  directly. Concrete implementations are owned by Agents 04/05 and do not exist
  on this branch yet — wiring is documented in `INTEGRATION_HANDOFF.md`.
- **Counts are live, never hardcoded.** Each source flow is wrapped in
  `asResult()` (`Success`/`Failure`); a single failing source sets
  `errorMessage` while the others keep reporting real counts. `refresh()`
  re-subscribes all flows for the error-state retry.
- **Pending alerts** = records in `QUEUED` or `SENDING` (the persisted pending
  queue per `PendingAlertStore` contract). `DRAFT`/`FAILED`/`CANCELLED`/
  `SIMULATED_DELIVERED` are not counted as pending.
- **`lastAlertStateLabel`** is derived from the most recently updated
  `AlertRecord` via `describeAlertState()`, which mirrors the honest labeling
  contract of `AlertStatusUiState.statusLabel` (duplicated locally because
  features may not import each other's *presentation* code).
- **Demonstration labeling:** the primary action card is titled "Demonstration
  alert", its button reads "Start demonstration alert", supporting text states
  no real service is contacted, and a footer disclaimer repeats the prototype
  limitation. The main alert action cannot be mistaken for a live emergency
  feature.
- **Navigation** is callback-based (`onNavigateToContacts`,
  `onNavigateToAlertSetup`, `onNavigateToAlertStatus`, `onNavigateToJournal`,
  `onNavigateToResources`, `onNavigateToPrivacy`, `onLock`) — no route strings
  or other features' presentation code are imported.
- **Theme:** `WorkspaceScreen` reads `ThemePreferenceManager` (same pattern as
  `CalculatorScreen`) and applies `ShadowNetTheme`; `ProtectedWindowEffect()`
  guards the window while composed.
- **ViewModel testability:** an optional `observationScope: CoroutineScope?`
  constructor parameter defaults to `viewModelScope`; unit tests inject
  `Dispatchers.Unconfined` because `kotlinx-coroutines-test` is not a declared
  dependency and Gradle files are foundation-owned.

## Verification status

See `TEST_RESULTS.md`. Summary: `compileDebugKotlin`,
`compileDebugAndroidTestKotlin`, `testDebugUnitTest` (8/8 workspace tests pass),
and `assembleDebug` all green with JBR 21. Instrumented tests are compiled but
unexecuted (no authorized device/emulator).

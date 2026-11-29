# 15 — File Ownership Matrix

Foundation-owned files (agents 02–05 **must not modify**; request changes via
reports; Agent 06 arbitrates merges):

| Path | Owner |
|---|---|
| `app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/**` | Foundation/Agent 06 |
| `app/src/main/AndroidManifest.xml` | Foundation/Agent 06 |
| `app/src/main/res/**` | Foundation/Agent 06 |
| `app/src/main/java/.../app/AppDependencies.kt` | Foundation |
| `app/src/main/java/.../app/ShadowNetApplication.kt` | Foundation |
| `app/src/main/java/.../app/MainActivity.kt` | **Agent 02** (NavHost wiring) |
| `app/src/main/java/.../app/CalculatorViewModelFactory.kt` | Agent 02 (only if needed) |
| `core/**` (security, navigation, designsystem, accessibility) | Foundation |
| `feature/calculator/**` | Agent 02 |
| `feature/auth/**` | Agent 02 |
| `feature/workspace/**` | Agent 03 |
| `feature/contacts/**`, `feature/alerts/**` | Agent 04 |
| `feature/journal/**`, `feature/resources/**`, `feature/privacy/**` | Agent 05 |
| `docs/shadownet/submission-sprint/foundation/**` | Foundation |
| `docs/shadownet/submission-sprint/<agent>/` | respective agent |
| `app/src/test/**`, `app/src/androidTest/**` | per-feature owner; shared helpers → coordinate |

## Per-agent write sets

### Agent 02 — Auth & calculator
**Create:** `feature/auth/presentation/{PinSetupScreen,PinSetupViewModel,
PinEntryScreen,PinEntryViewModel,PinPad}.kt`; tests under `feature/auth/`.
**Modify:** `app/MainActivity.kt` (NavHost + routes + entry affordance in
calculator), `feature/calculator/**` (defects per doc 04),
`feature/calculator/presentation/CalculatorScreen.kt` (entry button only).
**Consume:** all of `core/security`, `core/navigation`, designsystem components.
**Must NOT:** edit core/*, other features, Gradle, manifest, res/.

### Agent 03 — Workspace & visual
**Create:** `feature/workspace/**` (dashboard screen/VM), optionally
`core/designsystem/components/ShadowStatusChip.kt` + `ShadowTopBar.kt`
(coordinate: these are shared → Agent 03 owns them once merged; others consume).
**Modify:** nothing outside `feature/workspace/**` + the two new shared
components. Polish = adopt shared components inside workspace screens only.
**Consume:** `WorkspaceUiState`, repositories via `LocalAppDependencies`.

### Agent 04 — Contacts & alerts
**Create:** `feature/contacts/**` (repo impl `data/SharedPreferences…`→SecureStore
JSON, screens, VMs), `feature/alerts/**` (SimulatedAlertTransport,
SecureStore-backed PendingAlertStore impl, alert workflow VM, 3 screens).
**Modify:** nothing outside those packages + their tests.

### Agent 05 — Journal, resources, privacy
**Create:** `feature/journal/**` (SecureStore JSON repo, screens, VMs),
`feature/resources/**` (static verified/demo repo + screen),
`feature/privacy/**` (AppDataController impl + screen).
**Modify:** nothing outside those packages + tests.

### Agent 06 — Integration
**Modify:** anything needed for merge/reconciliation; owns final builds,
`docs/shadownet/submission-sprint/integration/`.

## Shared-file edit protocol

If an agent believes a foundation-owned file must change: document the exact
diff needed in their report; Agent 06 applies it during integration. No agent
edits `core/**`, Gradle files, manifest or res/ directly.

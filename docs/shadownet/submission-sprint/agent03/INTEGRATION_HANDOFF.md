# Agent 03 — Integration Handoff

For Agents 02 (MainActivity/NavHost), 04 (contacts+alerts repos), 05
(journal repo) and 06 (integration). Baseline `7891d6c`, branch
`feat/agent03-workspace`.

## 1. Shared components — ready for consumption

`ShadowTopBar` and `ShadowStatusChip` are implemented, compiling, and their
signatures are frozen in `UI_COMPONENT_CONTRACTS.md`. Any protected screen can
now use:

```kotlin
Scaffold(topBar = {
    ShadowTopBar(title = "<Screen>", onBack = { nav.popBackStack() },
                 onLock = { deps.sessionManager.lock(); nav.navigate(AUTH) })
}) { ... }
```

`ShadowStatusChip(label, tone)` for alert/journal/resource status badges.
Agents 04/05: please use these instead of custom chips/top bars.

## 2. Workspace wiring — what Agent 02/06 must add to MainActivity

`WorkspaceScreen` is **not yet reachable** — the NavHost does not exist on this
branch (Agent 02 owns `MainActivity`). Required destination:

```kotlin
composable(ShadowNetRoutes.WORKSPACE) {
    RequireSession(sessionState = sessionState,
                   onRequireAuth = { nav.navigate(ShadowNetRoutes.AUTH) }) {
        val deps = LocalAppDependencies.current
        val vm: WorkspaceViewModel = viewModel(factory = WorkspaceViewModelFactory(
            trustedContactRepository = /* Agent 04 impl */,
            incidentJournalRepository  = /* Agent 05 impl */,
            pendingAlertStore          = /* Agent 04 impl */
        ))
        WorkspaceScreen(
            viewModel = vm,
            onLock = {
                deps.sessionManager.lock()
                nav.navigate(ShadowNetRoutes.AUTH) { popUpTo(0) }
                // or popBackStack to calculator per doc 09 contract
            },
            onNavigateToContacts   = { nav.navigate(ShadowNetRoutes.CONTACTS) },
            onNavigateToAlertSetup = { nav.navigate(ShadowNetRoutes.ALERT_SETUP) },
            onNavigateToAlertStatus= { nav.navigate(ShadowNetRoutes.ALERT_STATUS) },
            onNavigateToJournal    = { nav.navigate(ShadowNetRoutes.JOURNAL) },
            onNavigateToResources  = { nav.navigate(ShadowNetRoutes.RESOURCES) },
            onNavigateToPrivacy    = { nav.navigate(ShadowNetRoutes.PRIVACY) }
        )
    }
}
```

`WorkspaceScreen` already applies `ShadowNetTheme` + `ProtectedWindowEffect`,
so the destination does not need to wrap it again (wrapping twice is harmless
but unnecessary).

## 3. Repository instances needed (BLOCKER for live counts until merged)

`WorkspaceViewModel` requires concrete implementations of:

| Interface | Owner | Suggested construction |
|---|---|---|
| `TrustedContactRepository` (`feature.contacts.data`) | Agent 04 | impl backed by `deps.secureStore` (JSON, per repo KDoc) |
| `IncidentJournalRepository` (`feature.journal.data`) | Agent 05 | impl backed by `deps.secureStore` |
| `PendingAlertStore` (`feature.alerts.data`) | Agent 04 | impl backed by `deps.secureStore` |

These implementations **do not exist on this branch** — they arrive with
Agents 04/05. Until wired, the WORKSPACE destination cannot be composed with
real data. Options for Agent 06 at integration:

- **Preferred:** Agents 04/05 expose their repository impls (e.g.
  `SecureStoreTrustedContactRepository(secureStore)`); Agent 06 constructs
  them at the destination or adds them to `AppDependencies` (foundation file —
  coordinate via shared-file protocol).
- The workspace needs **only the interfaces** — it never imports feature
  presentation or data-implementation code, so any conforming impl works.

`WorkspaceViewModelFactory` lives in `feature/workspace/presentation/` and
accepts the three interfaces — no changes needed on this branch.

## 4. Contract notes for other agents

- **Agent 02:** `ShadowTopBar(onLock=…)` gives you the standard lock affordance
  for free on every protected screen; wire it to `sessionManager.lock()` +
  auth navigation per doc 09. `onBack` is optional per destination.
- **Agent 04:** `ShadowStatusChip` + `AlertState`→tone mapping suggestion is in
  `UI_COMPONENT_CONTRACTS.md`. `WorkspaceUiState.lastAlertStateLabel` already
  summarizes the newest record honestly — keep `AlertStatusUiState.statusLabel`
  wording consistent with `WorkspaceViewModel.describeAlertState`.
- **Agent 05:** journal/contact counts on the dashboard are live; deleting all
  data (privacy screen) will correctly drop counts to 0 on next emission — no
  caching on the workspace side.
- **Agent 06:** workspace has no Gradle/manifest/res changes; merge is
  additive. If `AppDependencies` is extended with the three repositories,
  update `IMPLEMENTATION_REPORT.md` consumers accordingly. APK audit: no new
  permissions, no new dependencies were added by Agent 03.

## 5. Known gaps owned elsewhere

- NavHost/`RequireSession` wiring, entry affordance from calculator: Agent 02.
- Repository impls: Agents 04/05.
- Theme persistence wiring for protected screens: `WorkspaceScreen` reads
  `ThemePreferenceManager` directly; if Agent 05's privacy screen changes the
  pref, the workspace picks it up on next composition (same pattern as the
  calculator — acceptable for the demo; a shared theme `StateFlow` would be a
  nice-to-have, not required).

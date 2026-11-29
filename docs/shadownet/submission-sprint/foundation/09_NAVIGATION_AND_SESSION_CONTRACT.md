# 09 — Navigation and Session Contract

## Routes (frozen — `core/navigation/ShadowNetRoutes.kt`)

| Route | Destination | Guard |
|---|---|---|
| `calculator` | CalculatorScreen (existing) | none — public |
| `pin_setup` | PIN create/confirm (step in VM or arg) | reachable without session |
| `auth` | PIN entry / lock screen | none (it IS the gate) |
| `workspace` | dashboard | RequireSession |
| `contacts`, `contacts/edit` | contacts list/editor | RequireSession |
| `alert_setup`, `alert_confirm`, `alert_status` | alert flow | RequireSession |
| `journal`, `journal/detail` | journal list/detail(+editor) | RequireSession |
| `resources` | support resources | RequireSession |
| `privacy` | privacy settings | RequireSession |

Args (`NavArgs`): `contactId`, `entryId`, `alertId` — optional string args.

## Entry flow (authorized demonstration path — no covert mechanism)

The academic prototype uses an **explicit, documented entry**: a discreet
icon-only button in the calculator display header (next to history/theme icons,
neutral icon e.g. `Icons.Default.Lock`, contentDescription "Private space") that
navigates to `AUTH` when a credential exists, else to `PIN_SETUP`.

Rationale: WP1 threat model flags covert activation as a safety/accessibility
risk; a visible-but-neutral affordance is honest for the academic demo and keeps
every protected route behind real PIN verification. A production covert trigger
is explicitly deferred pending safety review.

Decision check for `PIN_SETUP` vs `AUTH` at entry: `PinEntryViewModel`/host checks
`pinCredentialStore.isEnrolled` — false → `PIN_SETUP`, true → `AUTH`.

## Session lifecycle mapping

| Event | Behavior |
|---|---|
| App launch | SessionManager LOCKED; calculator shown |
| Entry tap, unenrolled | → PIN_SETUP |
| Entry tap, enrolled | → AUTH |
| PIN setup complete | verifier saved; → AUTH; verify → unlock → WORKSPACE |
| Successful auth | `sessionManager.unlock()`; popBackStack to caller |
| Failed auth | throttle; stay on AUTH |
| Lock button (workspace) | `sessionManager.lock()`; navigate CALCULATOR (popUpTo start) |
| Return to calculator (auth) | navigate CALCULATOR |
| ON_STOP (background) | auto-lock |
| ON_START | no auto-unlock; idle timer resumes if still unlocked |
| Idle 180 s | auto-lock |
| Process death | LOCKED; back stack restored; guards re-gate |
| Deep link / restored state to protected route while LOCKED | `RequireSession` → AUTH |

## Guard implementation

`RequireSession(sessionState, onRequireAuth) { content }` in
`core/navigation/SessionGuard.kt`. NavHost pattern (Agent 02 implements):

```kotlin
composable(WORKSPACE) {
    val session by dependencies.sessionManager.state.collectAsStateWithLifecycle()
    RequireSession(sessionState = session, onRequireAuth = { nav.navigate(AUTH) }) {
        ProtectedWindowEffect()
        WorkspaceScreen(...)
    }
}
```

Every protected `composable(...)` destination MUST wrap content this way.
Navigation alone is not the security boundary — `SessionManager` is; the guard
prevents composition of protected UI while locked.

## ViewModel creation convention

Inside each destination:

```kotlin
val deps = LocalAppDependencies.current
val vm: XViewModel = viewModel(factory = viewModelFactory {
    initializer { XViewModel(deps.secureStore, deps.sessionManager, ...) }
})
```

Feature factories may also be plain `ViewModelProvider.Factory` classes in the
feature's presentation package. ViewModels must not be singletons; one per
back-stack entry is fine (`viewModel()` scopes to the nav back-stack entry).

## Ownership / conflict rules

- `MainActivity.kt`, `ShadowNetRoutes.kt`, `AppDependencies.kt`,
  `AndroidManifest.xml`, `app/build.gradle.kts`, `Theme.kt`, `Color.kt`:
  **foundation-owned**. Agents 02–05 request changes via their reports;
  Agent 06 coordinates merges.
- Each agent creates only files under their feature package + tests.

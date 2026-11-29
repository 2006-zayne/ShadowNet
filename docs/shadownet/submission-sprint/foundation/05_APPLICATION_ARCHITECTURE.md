# 05 — Application Architecture

## Module/package layout (frozen)

Single `:app` module (ADR-001 retained). Logical packages:

```text
com.shadownet.calculator
├── app
│   ├── MainActivity.kt               # host: NavHost + session wiring (Agent 02)
│   ├── ShadowNetApplication.kt       # process lifecycle → SessionManager (foundation)
│   ├── AppDependencies.kt            # manual DI composition root (foundation)
│   └── CalculatorViewModelFactory.kt # calculator VM factory (existing)
├── core
│   ├── accessibility/                # AccessibleCalculatorKey, SpokenMath (existing)
│   ├── designsystem/
│   │   ├── theme/                    # Color/Theme/Type/Spacing/Shapes/ThemePreferenceManager
│   │   └── components/               # Shadow* shared components + ProtectedWindowEffect
│   ├── navigation/                   # ShadowNetRoutes, NavArgs, RequireSession (foundation)
│   └── security/                     # Pin*, Session*, SecureStore, throttle (foundation impl)
└── feature
    ├── calculator/                   # domain/data/presentation (existing, Agent 02 fixes)
    ├── auth/                         # PIN setup+confirm+entry screens & VMs (Agent 02)
    ├── workspace/                    # dashboard (Agent 03)
    ├── contacts/                     # trusted contacts (Agent 04)
    ├── alerts/                       # alert workflow + transport (Agent 04)
    ├── journal/                      # incident journal (Agent 05)
    ├── resources/                    # support resources (Agent 05)
    └── privacy/                      # settings + data deletion (Agent 05)
```

Dependency direction (enforced by convention; keep it):

```text
app ─► feature/*/presentation ─► feature/*/domain + data(iface) + core/*
core/security, core/designsystem, core/navigation, core/accessibility
        └── no dependencies on feature/*
feature/* ──X──► other feature/* (except via app-provided repositories at composition)
```

Cross-feature data (e.g. workspace counts) is assembled by the workspace ViewModel
reading the other features' **repository interfaces** injected via factories —
features do not import each other's presentation code.

## Navigation architecture

- Single `NavHost` inside `MainActivity.setContent`, start destination
  `ShadowNetRoutes.CALCULATOR`.
- Route IDs are frozen in `core/navigation/ShadowNetRoutes.kt`; args keys in `NavArgs`.
- Protected destinations wrap content in `RequireSession(sessionState) { … }` or the
  NavHost-level equivalent; on LOCKED they navigate to `AUTH`.
- `AUTH` route doubles as the lock screen: successful verify → `sessionManager.unlock()`
  → `navController.popBackStack()` to the interrupted destination (or WORKSPACE).
- Deep links: none. Process death restores the back stack; the session guard re-locks.

## State management

- `StateFlow<UiState>` in ViewModels; `collectAsStateWithLifecycle()` in UI
  (lifecycle-runtime-compose is present via BOM — use it, not `collectAsState`).
- One immutable `*UiState` data class per screen (contracts provided).
- No global singletons for feature state; `AppDependencies` holds only process
  singletons (session, stores).

## Dependency injection

Manual. `AppDependencies` (app package) constructs core singletons.
Each feature exposes a `*ViewModelFactory` or uses `viewModelFactory { initializer { } }`
with deps pulled from `LocalAppDependencies.current` inside the destination composable.
No Hilt/Koin — too heavy for this scope.

## Error handling

- Repositories return `Flow`/suspend results; failures surface as `errorMessage`
  in UiState rendered by `ShadowErrorState`/inline text — never crash, never log
  sensitive content.
- SecureStore/credential decrypt failures fail closed (treated as absent data).
- `AlertTransport.deliver` throws `AlertDeliveryException`; the alert workflow maps
  it to `AlertState.FAILED`.

## Lifecycle

- `ShadowNetApplication` observes `ProcessLifecycleOwner`: ON_STOP →
  `sessionManager.onAppBackgrounded()` (locks), ON_START → `onAppForegrounded()`.
- `SessionManager` idle-locks after 180 s of no `noteUserInteraction()`.
- Protected screens apply `ProtectedWindowEffect` (FLAG_SECURE while composed).
- ViewModels survive config change; session does not (re-auth required after lock).

## Coroutines

- `viewModelScope` for UI work; `AppDependencies.appScope` for session timer.
- Suspend repo/transport functions; `Flow` for observable lists.
- No `GlobalScope`, no fire-and-forget without structured concurrency.

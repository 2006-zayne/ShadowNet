# 03 — Dependency Injection Wiring

Manual composition root only — no DI framework. `AppDependencies` (`app/AppDependencies.kt`) constructs each singleton exactly once; `LocalAppDependencies` exposes it to the composition.

## Application-scoped singletons (verified single instance)

| Dependency | Construction |
|---|---|
| `appScope` | `CoroutineScope(SupervisorJob() + Dispatchers.Default)` |
| `pinBlobProtector` | `AndroidKeystoreAesProtector()` |
| `pinCredentialStore` | `SharedPreferencesPinCredentialStore(context, pinBlobProtector)` |
| `authThrottleStore` | `SharedPreferencesAuthThrottleStore(context)` |
| `sessionManager` | `SessionManager(appScope)` — sole session authority |
| `secureStore` | `FileSecureStore(context, pinBlobProtector)` |
| `calculatorHistoryRepository` | `SharedPreferencesCalculatorHistoryRepository(context)` |
| `trustedContactRepository` | `SecureStoreTrustedContactRepository(secureStore)` |
| `pendingAlertStore` | `SecureStorePendingAlertStore(secureStore)` |
| `simulatedAlertTransport` | `SimulatedAlertTransport()` — demonstration only |
| `alertWorkflow` | `AlertWorkflow(pendingAlertStore, simulatedAlertTransport)` — shared owner |
| `incidentJournalRepository` | `SecureStoreIncidentJournalRepository(secureStore)` |
| `supportResourceRepository` | `BundledSupportResourceRepository()` |
| `themePreferenceStore` | `ThemePreferenceStore(context)` — observable theme authority |
| `themePreferenceGateway` | `SharedPreferencesThemePreferenceGateway(context)` |
| `appDataController` | `SecureStoreAppDataController(...)` with all repos + hooks |

## Cross-feature consistency

- Workspace, contacts, alerts, journal and privacy screens all consume the SAME repository instances through the NavHost factories — `StateFlow`-backed state is synchronized across destinations (e.g. adding a contact updates workspace counts immediately).
- `SecureStoreAppDataController` receives `alertCancellation = { alertWorkflow.cancelAllPending() }` and `cacheInvalidation = { trustedContactRepository.invalidate(); pendingAlertStore.invalidate() }`.
- ViewModels remain destination-scoped, created by `viewModelFactory`/`initializer` or the agents' own `factory()` companions at each `composable` destination.

## Constructor-contract preservation

All agent-documented constructors were preserved. The only signature change is additive: `AlertConfirmViewModel`/`AlertStatusViewModel` accept an optional trailing `workflow: AlertWorkflow?` parameter (existing positional test call sites unaffected — parameter placed after `ioDispatcher`).

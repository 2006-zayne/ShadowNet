# Agent 05 — Integration Handoff

Base: `feat/shadownet-submission-foundation` @ `7891d6c`.
Branch: `feat/agent05-journal-privacy`.

## Exact constructors & factories

### Journal

```kotlin
// data
class SecureStoreIncidentJournalRepository(store: SecureStore) : IncidentJournalRepository

// presentation — all take an optional trailing CoroutineScope for tests
class JournalViewModel(repository: IncidentJournalRepository, workScope: CoroutineScope? = null)
class EntryEditorViewModel(
    entryId: String?,               // null = create
    repository: IncidentJournalRepository,
    nowEpochMs: () -> Long = { System.currentTimeMillis() },
    workScope: CoroutineScope? = null
)
class JournalDetailViewModel(entryId: String, repository: IncidentJournalRepository, workScope: CoroutineScope? = null)

// factories (ViewModelProvider.Factory)
JournalViewModel.factory(repository)
EntryEditorViewModel.factory(entryId, repository)
JournalDetailViewModel.factory(entryId, repository)
```

Screens (all apply `ProtectedWindowEffect` + `paneTitle` themselves):

```kotlin
JournalScreen(
    viewModel: JournalViewModel,
    onOpenEntry: (String) -> Unit,   // → "journal/detail?entryId=$id"
    onNewEntry: () -> Unit,          // → editor create route
    onBack: () -> Unit
)
JournalDetailScreen(
    viewModel: JournalDetailViewModel,
    onEdit: (String) -> Unit,        // → editor edit route with entryId
    onDeleted: () -> Unit,           // → pop back to journal
    onBack: () -> Unit
)
EntryEditorScreen(
    viewModel: EntryEditorViewModel,
    onSaved: () -> Unit,             // → detail or journal
    onCancel: () -> Unit
)
```

Suggested routes (frozen `ShadowNetRoutes`): `JOURNAL`, `JOURNAL_DETAIL`
(`NavArgs.ENTRY_ID`), editor can reuse `JOURNAL_DETAIL` with an `edit=1` arg or a
new route — **Agent 02 owns NavHost; Agent 06 decides**. Recommend a dedicated
editor destination or a query arg; the screen only needs the `entryId`.

### Resources

```kotlin
class BundledSupportResourceRepository : SupportResourceRepository
class ResourcesViewModel(repository: SupportResourceRepository, workScope: CoroutineScope? = null)
ResourcesViewModel.factory(repository)
ResourcesScreen(viewModel: ResourcesViewModel, onBack: () -> Unit)
```

### Privacy

```kotlin
interface ThemePreferenceGateway { fun current(): ThemeMode; fun set(mode: ThemeMode) }
class SharedPreferencesThemePreferenceGateway(context: Context) : ThemePreferenceGateway

class SecureStoreAppDataController(
    secureStore: SecureStore,
    sessionManager: SessionManager,
    pinCredentialStore: PinCredentialStore,
    authThrottleStore: AuthThrottleStore,
    journalRepository: IncidentJournalRepository,
    trustedContactRepository: TrustedContactRepository? = null,
    pendingAlertStore: PendingAlertStore? = null,
    alertCancellation: (suspend () -> Unit)? = null
) : AppDataController

class PrivacyViewModel(
    appDataController: AppDataController,
    themeGateway: ThemePreferenceGateway,
    pinCredentialStore: PinCredentialStore,
    workScope: CoroutineScope? = null
)
PrivacyViewModel.factory(appDataController, themeGateway, pinCredentialStore)
PrivacyScreen(
    viewModel: PrivacyViewModel,
    onDeletedAllPrivateData: () -> Unit,  // navigate to CALCULATOR (session already LOCKED)
    onBack: () -> Unit
)
```

## Wiring needed from AppDependencies / Agent 06

`AppDependencies` already exposes: `secureStore`, `sessionManager`,
`pinCredentialStore`, `authThrottleStore`, `appScope`, `calculatorHistoryRepository`.

Agent 05 needs additionally constructed at destinations (feature-owned, do NOT
add to AppDependencies unless Agent 06 prefers):

- `SecureStoreIncidentJournalRepository(dependencies.secureStore)` — **share
  one instance** between journal screens and `AppDataController` so wipe state
  (`lastWipeEpochMs`) and observable flows stay consistent.
- `BundledSupportResourceRepository()` — stateless, one instance fine.
- `SecureStoreAppDataController(...)` — inject Agent 04's
  `TrustedContactRepository` and `PendingAlertStore` **instances** (same objects
  their screens use) and an `alertCancellation` lambda calling Agent 04's
  alert-workflow cancel/invalidate API.
- `SharedPreferencesThemePreferenceGateway(context)`.

## Coordination notes

- **Agent 02**: wrap `JOURNAL`, `JOURNAL_DETAIL`, `RESOURCES`, `PRIVACY` (and the
  editor route) in `RequireSession`; pass `NavArgs.ENTRY_ID`; "Lock" action
  already handled by session authority.
- **Agent 03**: screens use only foundation components; if `ShadowTopBar`
  lands, screens can adopt it later — not required.
- **Agent 04**: `TrustedContactRepository` has no bulk delete — controller
  removes per-id. Pending alert cancellation is via the `alertCancellation`
  hook; until wired, `pendingAlertStore.clear()` still removes records, but an
  in-flight send coroutine may complete against a cleared store (record update
  becomes a no-op on most impls — Agent 04 should confirm).
- **Agent 06**: verify `secureStore.clear()` removes `filesDir/secure_store/*`
  including `.wrapkey`; post-wipe reads fail closed (new data key → old
  ciphertext undecryptable → treated as absent). Intended.

## Frozen contracts untouched

No edits to `core/**`, `feature/{calculator,auth,contacts,alerts,workspace}/**`,
Gradle files, manifest, or `res/`. All UiState/model contracts consumed as
frozen; the only new public types are `JournalDetailUiState`,
`ResourcesUiState`, `ThemePreferenceGateway`, `SecureStoreAppDataController`,
`PrivateDataDeletionException`.

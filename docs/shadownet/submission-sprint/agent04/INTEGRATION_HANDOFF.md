# Agent 04 — Integration Handoff

Baseline: `7891d6c` on `feat/shadownet-submission-foundation`.
Branch: `feat/agent04-contacts-alerts`. All code is new files inside
`feature/contacts/**`, `feature/alerts/**`, their tests, and this report dir.
**Nothing outside those paths was modified** — no Gradle, manifest, core,
`MainActivity`, or other-feature changes were needed.

## 1. Published constructors (exact signatures)

### Repositories / transport / store (create once per feature graph)

```kotlin
// feature/contacts/data
class SecureStoreTrustedContactRepository(
    secureStore: SecureStore,                       // AppDependencies.secureStore
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedContactRepository
// extra (not on frozen interface):
suspend fun invalidate()                           // call after external secureStore wipe

// feature/alerts/data
class SecureStorePendingAlertStore(
    secureStore: SecureStore,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : PendingAlertStore, AtomicAlertStore(internal)
// extra: suspend fun invalidate()

class SimulatedAlertTransport(
    deliveryDelayMs: Long = 600,
    ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    failureMode: SimulatedAlertTransport.FailureMode = FailureMode.NONE
) : AlertTransport        // transportId="simulated", isSimulation=true
// test hook: @Volatile var failNextCall: Boolean

// feature/alerts/domain
class AlertWorkflow(
    store: PendingAlertStore,
    transport: AlertTransport
)                        // dispatch/retry/cancel/resumeQueued — see ALERT_STATE_MACHINE.md
```

**Singleton guidance:** repositories and the transport are stateless-ish but
hold caches/flows — construct **one instance each** and share across the
contacts and alerts destinations (e.g. lazily inside the destination
composables via `remember`, or expose from a feature-owned holder). Do NOT
create separate repo instances per screen or you will get split StateFlows
(not data loss — all persist to the same SecureStore keys — but duplicated
caches). `AlertWorkflow` is cheap; one per ViewModel is fine, or share one.

### ViewModels

```kotlin
// feature/contacts/presentation
class ContactsViewModel(
    repository: TrustedContactRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel()          // uiState: StateFlow<ContactsUiState>; refresh(); deleteContact(id); consumeError()

class ContactEditorViewModel(
    contactId: String?,                       // null = create
    repository: TrustedContactRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel()          // uiState: StateFlow<ContactEditorUiState>; onNameChange/onPhoneChange/onNoteChange/save()

// feature/alerts/presentation
class AlertSetupViewModel(
    trustedContacts: TrustedContactRepository,
    alertStore: PendingAlertStore,
    draftAlertId: String? = null,             // NavArgs.ALERT_ID for edit-back
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel()          // uiState, isPreparing; toggleContact(id); onMessageChange(t);
                         // reviewAlert(onDraftReady: (alertId: String) -> Unit)

class AlertConfirmViewModel(
    alertId: String,                          // required nav arg
    alertStore: PendingAlertStore,
    transport: AlertTransport = SimulatedAlertTransport(),
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel()          // uiState, recordState, isMissing, actionError; alertId (public val);
                         // sendSimulated(onFinished: () -> Unit); cancelAlert(onCancelled: () -> Unit)

class AlertStatusViewModel(
    alertId: String?,                         // null = show latest record
    alertStore: PendingAlertStore,
    transport: AlertTransport = SimulatedAlertTransport(),
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel()          // uiState, isBusy, actionError, queuedCount;
                         // retry(id); cancel(id); resumeQueued(); consumeActionError()
```

Note: VMs use an injected `CoroutineScope(SupervisorJob() + ioDispatcher)`
cancelled in `onCleared` — they do **not** use `viewModelScope`, so they are
JVM-unit-testable without a Main dispatcher. Pass `Dispatchers.Unconfined`
in tests.

## 2. Screen signatures & navigation wiring

All screens apply `ProtectedWindowEffect()` + `ShadowNetTheme` internally and
must be placed inside `RequireSession`-guarded destinations (Agent 02/06).

```kotlin
@Composable fun ContactsScreen(
    viewModel: ContactsViewModel,
    onAddContact: () -> Unit,
    onEditContact: (contactId: String) -> Unit,
    onBack: () -> Unit
)

@Composable fun ContactEditorScreen(
    viewModel: ContactEditorViewModel,
    onDone: () -> Unit,          // after successful save
    onBack: () -> Unit           // cancel/back
)

@Composable fun AlertSetupScreen(
    viewModel: AlertSetupViewModel,
    onReviewReady: (alertId: String) -> Unit,   // → ALERT_CONFIRM?alertId=…
    onManageContacts: () -> Unit,               // → CONTACTS
    onBack: () -> Unit
)

@Composable fun AlertConfirmScreen(
    viewModel: AlertConfirmViewModel,
    onBack: () -> Unit,                        // → back to ALERT_SETUP (draft kept)
    onDispatched: (alertId: String) -> Unit,   // → ALERT_STATUS?alertId=…
    onCancelled: (alertId: String) -> Unit     // → ALERT_STATUS?alertId=…
)

@Composable fun AlertStatusScreen(
    viewModel: AlertStatusViewModel,
    onBack: () -> Unit
)
```

### Suggested NavHost wiring (Agent 02 owns MainActivity; Agent 06 arbitrates)

```kotlin
composable(ShadowNetRoutes.CONTACTS) {
    RequireSession(sessionState) {
        ContactsScreen(
            viewModel = viewModel { ContactsViewModel(contactsRepo) },
            onAddContact = { nav.navigate(ShadowNetRoutes.CONTACT_EDIT) },
            onEditContact = { id -> nav.navigate("${ShadowNetRoutes.CONTACT_EDIT}?${NavArgs.CONTACT_ID}=$id") },
            onBack = { nav.popBackStack() }
        )
    }
}
composable(
    route = "${ShadowNetRoutes.CONTACT_EDIT}?${NavArgs.CONTACT_ID}={${NavArgs.CONTACT_ID}}",
    arguments = listOf(navArgument(NavArgs.CONTACT_ID) { nullable = true; defaultValue = null })
) { entry ->
    ContactEditorScreen(
        viewModel = viewModel { ContactEditorViewModel(entry.arguments?.getString(NavArgs.CONTACT_ID), contactsRepo) },
        onDone = { nav.popBackStack() },
        onBack = { nav.popBackStack() }
    )
}
composable(ShadowNetRoutes.ALERT_SETUP) { /* draftAlertId = entry arg, optional */
    AlertSetupScreen(
        viewModel = viewModel { AlertSetupViewModel(contactsRepo, alertStore, draftId) },
        onReviewReady = { id -> nav.navigate("${ShadowNetRoutes.ALERT_CONFIRM}?${NavArgs.ALERT_ID}=$id") },
        onManageContacts = { nav.navigate(ShadowNetRoutes.CONTACTS) },
        onBack = { nav.popBackStack() }
    )
}
composable("${ShadowNetRoutes.ALERT_CONFIRM}?${NavArgs.ALERT_ID}={${NavArgs.ALERT_ID}}", …) { entry ->
    AlertConfirmScreen(
        viewModel = viewModel { AlertConfirmViewModel(entry…getString(NavArgs.ALERT_ID)!!, alertStore) },
        onBack = { nav.popBackStack() },
        onDispatched = { id -> nav.navigate("${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}=$id") { popUpTo(ALERT_SETUP) } },
        onCancelled = { id -> nav.navigate("${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}=$id") }
    )
}
composable("${ShadowNetRoutes.ALERT_STATUS}?${NavArgs.ALERT_ID}={${NavArgs.ALERT_ID}}", …) { entry ->
    AlertStatusScreen(
        viewModel = viewModel { AlertStatusViewModel(entry…getString(NavArgs.ALERT_ID), alertStore) },
        onBack = { nav.popBackStack() }
    )
}
```

**Route-arg note:** the frozen `ShadowNetRoutes` strings have no query
patterns. Screens need `CONTACT_EDIT`, `ALERT_CONFIRM`, `ALERT_STATUS` (and
optionally `ALERT_SETUP` for draft edit-back) to accept the optional
`NavArgs.CONTACT_ID`/`ALERT_ID` arguments listed above. If Agent 02/06 prefers
route-pattern constants, the nav-argument *keys* are already frozen in
`NavArgs`; only the `composable(route=…)` patterns need the `?arg={arg}`
suffix. `ALERT_CONFIRM` **requires** `alertId`; `ALERT_STATUS` works without
it (shows latest record).

## 3. Coordination notes

- **Agent 02 (routes/auth):** screens are plain composables; wrap in
  `RequireSession` like other protected routes. `CONTACT_EDIT`, `ALERT_*`
  routes need the optional-arg patterns above.
- **Agent 03 (shared UI):** I used only foundation components
  (`ShadowButton/Card/TextField/EmptyState/ErrorState/LoadingState/
  ConfirmDialog/SectionHeader`, `ProtectedWindowEffect`, `ShadowNetTheme`).
  Two feature-local helpers exist because Agent 03's `ShadowStatusChip`/
  `ShadowTopBar` were not on the foundation branch:
  - `AlertStateChip` + `AlertScreenHeader` in
    `feature/alerts/presentation/AlertComponents.kt` (internal).
  - A private `ContactsHeader` inside `ContactsScreen.kt`.
  If Agent 03's shared components land, these can be swapped — they are
  isolated to two files.
- **Agent 05 (privacy deletion):** `AppDataController.deleteAllPrivateData()`
  must (a) `secureStore.clear()` and (b) either recreate repos or call
  `invalidate()` on `SecureStoreTrustedContactRepository` /
  `SecureStorePendingAlertStore` if instances are still alive. In-flight
  dispatches cannot resurrect records (CAS transitions no-op on missing
  records). `deletionSummary().alertCount`/`contactCount` can read
  `observeRecords().first()` / `observeContacts().first()` sizes or
  `pendingRecords()`.
- **Agent 06 (composition root):** `AppDependencies` already exposes
  `secureStore`; construct `SecureStoreTrustedContactRepository`,
  `SecureStorePendingAlertStore`, `SimulatedAlertTransport` once (feature
  graph, not necessarily in `AppDependencies` — a `remember`/lazy holder in
  the NavHost destinations is acceptable). `AppDataController` (Agent 05)
  needs the same repo instances or must call `secureStore.clear()` +
  document invalidate semantics per §3 above.

## 4. Deliberate non-goals / boundaries kept

- No INTERNET/SMS permissions, no Firebase, no credentials, no provider SDKs.
- No WorkManager / background dispatch; QUEUED resumes only via explicit UI.
- No location, device sensors, or sensitive-data attachment.
- Contacts are user-entered fictional data; no contacts-provider permission.
- `DRAFT` records persist the full message in `messagePreview` (the field is
  the record's only text slot; ≤500 chars by contract) — required for
  faithful retry and confirm-screen review.

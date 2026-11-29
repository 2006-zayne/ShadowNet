# Agent 05 — Implementation Report

## Baseline

- Branch: `feat/agent05-journal-privacy`
- Base commit: `7891d6ca5f5907101433bbebcdb0f1bba3b9d3c5`
  (`feat/shadownet-submission-foundation`, Agent 01 foundation)
- Worktree: isolated (`ShadowNet-agent05`); no shared files modified.

## Scope delivered

| WP | Deliverable | Status |
|---|---|---|
| WP1 | `SecureStoreIncidentJournalRepository` + `JournalJsonCodec` | Done |
| WP2 | `JournalScreen`, `JournalDetailScreen`, `EntryEditorScreen`, 3 ViewModels | Done |
| WP3 | `BundledSupportResourceRepository`, `ResourcesScreen`, `ResourcesViewModel` | Done |
| WP4 | `PrivacyScreen`, `PrivacyViewModel`, `ThemePreferenceGateway` | Done |
| WP5 | `SecureStoreAppDataController` (implements frozen `AppDataController`) | Done |
| WP6 | SecureStore-only persistence, no logging/analytics/clipboard/permissions | Done |
| WP7 | Semantics, pane titles, 48dp targets, live regions, radio-group theme selector | Done (source-level; device testing pending) |
| WP8 | Explicit constructors/factories documented in `INTEGRATION_HANDOFF.md` | Done |
| WP9 | 24 new unit tests; `testDebugUnitTest` + `assembleDebug` green on JBR 21 | Done |

## Files created

Main:

- `feature/journal/data/SecureStoreIncidentJournalRepository.kt`
- `feature/journal/presentation/JournalViewModels.kt` (`JournalViewModel`,
  `EntryEditorViewModel`, `JournalDetailViewModel`, `JournalDetailUiState`)
- `feature/journal/presentation/JournalScreen.kt`
- `feature/journal/presentation/JournalDetailScreen.kt`
- `feature/journal/presentation/EntryEditorScreen.kt`
- `feature/resources/data/BundledSupportResourceRepository.kt`
- `feature/resources/presentation/ResourcesViewModel.kt`
- `feature/resources/presentation/ResourcesScreen.kt`
- `feature/privacy/data/ThemePreferenceGateway.kt`
- `feature/privacy/data/SecureStoreAppDataController.kt`
- `feature/privacy/presentation/PrivacyViewModel.kt`
- `feature/privacy/presentation/PrivacyScreen.kt`

Tests (`app/src/test/...`):

- `feature/journal/data/SecureStoreIncidentJournalRepositoryTest.kt` (13 tests)
- `feature/journal/presentation/JournalViewModelTest.kt` (6 tests)
- `feature/resources/SupportResourcesTest.kt` (4 tests)
- `feature/privacy/data/SecureStoreAppDataControllerTest.kt` (5 tests)
- `feature/privacy/presentation/PrivacyViewModelTest.kt` (5 tests)

## Key decisions

1. **JSON codec is hand-rolled** (`JournalJsonCodec`, internal). `org.json` throws
   "not mocked" in local unit tests and no serialization dependency exists in
   Gradle (which Agent 05 may not modify). The codec emits/accepts standard JSON
   and is JVM-tested for quotes, escapes, unicode and malformed input.
2. **Repository keeps an in-memory `StateFlow`** seeded lazily from `SecureStore`
   under a `Mutex`; `observeEntries()` triggers the load on first collection so a
   fresh instance after process death sees persisted data.
3. **Stale-write guard**: `deleteAll()` records `lastWipeEpochMs`; `upsert` drops
   entries whose `updatedAtEpochMs` predates the wipe, so an in-flight save cannot
   resurrect deleted private data.
4. **ViewModels accept an optional `CoroutineScope`** (`workScope`, default
   `viewModelScope`) purely for JVM testability; production behavior unchanged.
5. **`AppDataController` takes Agent 04's repository interfaces**
   (`TrustedContactRepository`, `PendingAlertStore`) plus an `alertCancellation`
   suspend hook. Contacts have no bulk-delete in the frozen contract, so they are
   removed per-id from `observeContacts().first()`.
6. **Deletion order**: session lock first → alert cancellation hook → journal →
   contacts → alert store → PIN credential → throttle → `secureStore.clear()` →
   verification re-reads → throw `PrivateDataDeletionException` if anything
   failed. Success is never reported on partial failure.
7. **Theme** persists via `ThemePreferenceGateway` → existing
   `ThemePreferenceManager`; no competing theme system.

## Honest limitations

- Journal entries are private notes, **not** tamper-evident or legally verified
  evidence — stated on the editor, detail screen and privacy screen.
- `SecureStore.clear()` also destroys the wrapped data key; pre-wipe ciphertext
  becomes permanently undecryptable (fail-closed → treated as absent). This is
  intended for a full wipe.
- Contact/alert deletion depends on Agent 04's implementations being wired by
  Agent 06; the `secureStore.clear()` catch-all removes their ciphertext keys
  regardless, but their in-memory `Flow` state is only cleared if the repository
  instances are the same ones injected here.
- `alertCancellation` is a hook; Agent 04 must supply the real cancellation.
- TalkBack/Switch Access verification is source-level only — no device available.
- `deletionSummary()` counts degrade to 0 for a repository that fails to load;
  the confirmation dialog shows "…" while loading and the counts are best-effort.

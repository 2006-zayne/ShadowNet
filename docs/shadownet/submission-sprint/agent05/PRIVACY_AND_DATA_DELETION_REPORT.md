# Agent 05 — Privacy Settings & Data Deletion Report

## PrivacyScreen / PrivacyViewModel

Route `privacy`. Frozen `PrivacySettingsUiState` consumed unmodified.

Sections:

1. **Appearance** — System/Light/Dark selector. Radio-group semantics
   (`selectableGroup` + `Role.RadioButton`), ≥48dp rows. Persists through
   `ThemePreferenceGateway` → existing `ThemePreferenceManager`
   (SharedPreferences `calculator_theme_prefs`). No competing theme system.
2. **Privacy & data** — explanations: encrypted-at-rest private stores,
   no backups/transfer, session locking, forgotten-PIN limitation
   ("no recovery — deleting all private data resets the app").
3. **Delete journal entries only** — `ShadowConfirmDialog(destructive)` →
   `AppDataController.deleteAllJournalEntries()`; success/failure surfaced via
   `deleteError` and a confirmation text. Does not touch contacts/alerts/PIN.
4. **Delete all private data** — `ShadowConfirmDialog(destructive)` listing live
   counts from `deletionSummary()` (contacts/alerts/journal + PIN + throttle +
   note that calculator history and theme are unaffected) →
   `deleteAllPrivateData()` → on success `deletionConfirmed` triggers navigation
   back to the calculator via `onDeletedAllPrivateData`.
5. **Session** — PIN protection, lock-on-background, ~3-minute idle lock,
   no bypass/demo credential.
6. **About** — "Shadow Net — academic prototype" + not-security-certified /
   not-survivor-ready disclaimer; simulated alerts deliver nothing; journal
   entries are not verified evidence.

## AppDataController — `SecureStoreAppDataController`

Constructor (all injectable; Agent 06 wires):

```kotlin
SecureStoreAppDataController(
    secureStore: SecureStore,
    sessionManager: SessionManager,
    pinCredentialStore: PinCredentialStore,
    authThrottleStore: AuthThrottleStore,
    journalRepository: IncidentJournalRepository,
    trustedContactRepository: TrustedContactRepository? = null,
    pendingAlertStore: PendingAlertStore? = null,
    alertCancellation: (suspend () -> Unit)? = null
)
```

### deleteAllPrivateData() sequence

1. `sessionManager.lock()` — protected session invalidated immediately.
2. `alertCancellation?.invoke()` — Agent 04 hook to cancel/invalidate pending
   alert operations before records are cleared.
3. `journalRepository.deleteAll()` — removes ciphertext AND arms the repo's
   stale-write guard (`lastWipeEpochMs`).
4. Contacts removed per-id via `observeContacts().first()` + `remove(id)`
   (frozen contract has no bulk delete).
5. `pendingAlertStore.clear()`.
6. `pinCredentialStore.clear()` — forces re-enrollment.
7. Throttle reset (`consecutiveFailures = 0`, `lockoutUntilElapsedMs = 0`).
8. `secureStore.clear()` — catch-all removing every remaining encrypted record
   (including any feature keys not covered above).
9. **Verification**: re-reads journal flow, contacts flow, `pendingRecords()`,
   and `pinCredentialStore.isEnrolled`; any residue or step failure →
   `PrivateDataDeletionException`. The UI shows an error and never claims success
   on partial deletion.

### deleteAllJournalEntries()

Delegates to `journalRepository.deleteAll()` only — contacts, alerts, PIN,
throttle and calculator history untouched.

### deletionSummary()

Live counts via each repository's `Flow.first()`; unreadable sources count as 0
(best-effort for the confirmation dialog).

## Stale-write / race handling

- Journal repo mutex serializes mutations; `deleteAll` arms `lastWipeEpochMs`
  so pre-wipe `upsert`s are dropped (tested at repo and controller level).
- Session locks before deletion starts, so protected ViewModels/screens are
  torn down; any surviving save coroutine is cancelled with the NavBackStackEntry.
- Deletion is best-effort across steps but **all-or-nothing reporting**: any
  failure throws and the UI reports incomplete deletion honestly.

## Not deleted (by design)

- Calculator history (`SharedPreferencesCalculatorHistoryRepository`) — public
  surface; cleared only from calculator UI on explicit request.
- Theme preference — non-sensitive.

## Dependencies for Agent 06

- Provide the **same** `TrustedContactRepository` and `PendingAlertStore`
  instances used by Agent 04's screens so observable state clears everywhere.
- Provide `alertCancellation` wired to Agent 04's alert workflow cancellation.
- `AppDependencies` currently exposes `secureStore`, `sessionManager`,
  `pinCredentialStore`, `authThrottleStore` — Agent 05's controller consumes
  exactly those plus feature repos.

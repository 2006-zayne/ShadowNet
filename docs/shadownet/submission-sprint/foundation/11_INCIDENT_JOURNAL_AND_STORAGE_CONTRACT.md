# 11 — Incident Journal and Storage Contract

## Models (frozen)

- `IncidentEntry(id, title, notes, occurredAtEpochMs, createdAtEpochMs,
  updatedAtEpochMs)`; `IncidentEntry.validate()` → `EntryValidation`.
- `IncidentJournalRepository` (interface): `observeEntries(): Flow`,
  `get/upsert/delete/deleteAll` (suspend). Impl → JSON in `SecureStore` key
  `incident_journal` (AES-GCM at rest, Keystore-wrapped data key).
- UI states: `JournalUiState`, `EntryEditorUiState` (provided; `entryId==null` ⇒
  create; `occurredAtEpochMs` from date/time picker).

## Journal capabilities (Agent 05)

Create / edit / view detail / delete / empty state — per doc 07 screens 10–11.
Chronological list newest-first. Date+time recorded via platform pickers
(accessible). No automatic capture, no attachments, no location.

## Storage ownership map

| Data | Store | Protection |
|---|---|---|
| Calculator history | `SharedPreferencesCalculatorHistoryRepository` | plaintext, app-private, backup-excluded (documented limitation) |
| Theme mode | `ThemePreferenceManager` (SharedPreferences) | plaintext, non-sensitive |
| PIN verifier | `PinCredentialStore` (sealed SharedPreferences) | PBKDF2 + Keystore AES-GCM |
| Auth throttle | `SharedPreferencesAuthThrottleStore` | plaintext counters (non-secret) |
| Trusted contacts | `TrustedContactRepository` → `SecureStore` | AES-GCM at rest |
| Alert records/queue | `PendingAlertStore` → `SecureStore` | AES-GCM at rest |
| Journal entries | `IncidentJournalRepository` → `SecureStore` | AES-GCM at rest |
| Privacy/app data | `AppDataController` orchestrates deletion | — |

`SecureStore` = `FileSecureStore` (`core/security/SecureStore.kt`): per-key files
in `filesDir/secure_store/`, AES-256-GCM, 256-bit data key wrapped by Keystore
protector. Fail-closed on decrypt errors.

## Data deletion

- `AppDataController.deleteAllPrivateData()`: contacts + alert records + journal +
  PIN credential + throttle + `secureStore.clear()`; then `sessionManager.lock()`.
- Journal-only delete via repository `deleteAll()`.
- Calculator history clear remains in calculator history UI (public surface).
- Confirmation dialogs must state exactly what is deleted (counts via
  `deletionSummary()`).

## Security requirements for journal

- No plaintext notes anywhere: not prefs, logs, files, clipboard defaults,
  notifications, or accessibility announcements beyond the focused screen.
- `SecureStore` excluded from backup automatically (filesDir + manifest rules).
- No legal/evidence-integrity claims; entries are private notes, not verified
  evidence. Document this in the journal screen footer.
- Fictional data only in demos/tests.

## Migration

No existing journal data — fresh install. `SecureStore` format is v1; future
changes require versioned keys, not in-place mutation.

## Files (Agent 05 owns)

`feature/journal/**`, `feature/resources/**`, `feature/privacy/**`, their tests.
May NOT modify core/*, other features, Gradle, manifest. May request a new
`SecureStore` key constant via report if needed (keys are feature-owned strings).

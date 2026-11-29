# Agent 05 — Journal Storage Report

## Contract consumed

- `IncidentEntry(id, title, notes, occurredAtEpochMs, createdAtEpochMs,
  updatedAtEpochMs)` + `IncidentEntry.validate()` → `EntryValidation` (frozen).
- `IncidentJournalRepository` interface (frozen): `observeEntries`, `get`,
  `upsert`, `delete`, `deleteAll`.
- `JournalUiState`, `EntryEditorUiState` (frozen, unmodified).

## Implementation

`SecureStoreIncidentJournalRepository(store: SecureStore)` in
`feature/journal/data/`.

- **Key**: `incident_journal` (agreed key, feature-owned string).
- **Format**: JSON array of entry objects via internal `JournalJsonCodec`
  (hand-rolled; see IMPLEMENTATION_REPORT decision 1). Fields: `id`, `title`,
  `notes`, `occurredAtEpochMs`, `createdAtEpochMs`, `updatedAtEpochMs`.
- **Encryption**: values pass through `SecureStore` → AES-256-GCM per-value,
  256-bit data key wrapped by Keystore `AndroidKeystoreAesProtector`
  (`…_store` alias). Files under `filesDir/secure_store/`; excluded from
  backup/extraction by manifest rules. Journal text is never written to
  SharedPreferences, logs, navigation args or saved-state bundles.
- **Ordering**: `observeEntries()` emits newest-first by `occurredAtEpochMs`.
- **IDs**: blank id → new `UUID.randomUUID()`; existing id preserved on update.
- **Timestamps**: `createdAtEpochMs` preserved across edits; `updatedAtEpochMs`
  set to `System.currentTimeMillis()` on every upsert.
- **Normalization**: title/notes trimmed on write (matches `validate()`).
- **Concurrency**: all mutations and loads serialized through a `Mutex`;
  in-memory `MutableStateFlow` is the observable state.
- **Fail-closed**: decrypt failure (`SecureStore.read` → null) or JSON parse
  failure → empty journal; never plaintext fallback.
- **Deletion**: `delete`/`deleteAll` remove the ciphertext key — no tombstones.

## Stale-write protection

`deleteAll()` stamps `lastWipeEpochMs`. `upsert` silently drops entries whose
`updatedAtEpochMs` predates that stamp, preventing an in-flight editor save from
recreating wiped data. Verified by `staleUpsertAfterDeleteAllIsDropped` and
`staleJournalWriteAfterWipeIsRejected` (controller level).

## Persistence across restarts

`observeEntries()` lazily loads from the store on first collection, so a new
repository instance after process death sees persisted entries
(`persistsAcrossRepositoryInstances` test simulates this with a shared store).

## Error handling

- `SecureStore.write` failure propagates to the caller; `EntryEditorViewModel`
  maps it to `saveError` — no crash, no sensitive logging.
- Corrupt payload → empty list (tested).

## What is NOT stored

No plaintext notes anywhere: no prefs, logs, files outside `secure_store`,
clipboard, notifications, or accessibility live-region announcements of entry
contents (detail screen announces on focus only).

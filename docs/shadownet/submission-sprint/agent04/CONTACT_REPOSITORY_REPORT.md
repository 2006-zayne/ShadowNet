# Agent 04 — Trusted Contact Repository Report

## Implementation

`SecureStoreTrustedContactRepository`
(`feature/contacts/data/SecureStoreTrustedContactRepository.kt`)

```kotlin
class SecureStoreTrustedContactRepository(
    private val secureStore: SecureStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TrustedContactRepository
```

### Contract coverage (WP1)

| Requirement | Implementation |
|---|---|
| Observe contacts | `observeContacts(): Flow<List<TrustedContact>>` — cold flow that loads once (mutex-guarded) then emits the shared `MutableStateFlow` snapshot on every mutation |
| Add / update / remove / get | All `suspend`; read-modify-write inside a single `Mutex` so concurrent mutations cannot lose updates |
| Stable unique IDs | `TrustedContact.id` (UUID default) preserved verbatim; `add` rejects duplicate IDs, `update` rejects unknown IDs — no silent ID regeneration |
| `TrustedContact.validate()` | Enforced on every write via `validateForStorage`: name/phone rules from the frozen companion plus `relationshipNote.length <= MAX_NOTE_LENGTH` (120) and non-blank id. Violations throw `IllegalArgumentException` — nothing invalid reaches storage |
| SecureStore key | `trusted_contacts` (`STORE_KEY` const) — JSON array of `{id,name,phone,relationshipNote,createdAtEpochMs}` |
| Serialized mutations | All persistence I/O inside `mutex.withLock`; disk writes on `ioDispatcher` |
| Observable changes | `_contacts` StateFlow emitted after every successful persist |
| Corrupt/inaccessible storage | `secureStore.read` exceptions → treated as absent; JSON parse failures → empty list. **No plaintext fallback anywhere** — the only write path is `secureStore.write` (AES-256-GCM sealed) |
| No real contact data | Tests and code contain only fictional entries ("Amina", "Baraka") |

### Failure semantics

- `add`/`update`/`remove` propagate `IllegalArgumentException` (validation,
  duplicate/missing id) or storage exceptions to the caller; ViewModels map
  them to inline `saveError`/`errorMessage` — never crash, never log content.
- `get`/`observeContacts` fail closed to empty on any storage/decode failure.
- `invalidate()` (Agent-04 addition, not on the frozen interface) drops the
  in-memory snapshot so an external wipe is not masked by cache — required for
  privacy deletion correctness; see INTEGRATION_HANDOFF.md.

### Test evidence

`SecureStoreTrustedContactRepositoryTest` (10 tests): CRUD round-trip,
update/remove, recreation over same store (process-restart persistence),
JSON payload shape, corrupt-payload fail-closed, write-time validation
(name/phone/note/id), duplicate-id and missing-update rejection, 10-way
concurrent adds without lost updates, flow emission on mutation,
`invalidate()` after `secureStore.clear()`.

`TrustedContactValidationTest` (3 tests): boundary coverage of the frozen
`TrustedContact.validate` (name 80, phone ≥3 digits ≤32).

`ContactsViewModelTest` (3) + `ContactEditorViewModelTest` (5): load/empty/
error states, delete, create+edit save, validation blocking, missing-contact
error, double-save guard.

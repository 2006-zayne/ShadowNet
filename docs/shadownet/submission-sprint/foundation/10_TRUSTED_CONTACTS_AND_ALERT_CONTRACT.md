# 10 — Trusted Contacts and Alert Contract

## Trusted contacts (Agent 04)

- Model: `feature/contacts/domain/TrustedContact.kt` (frozen): `id, name, phone,
  relationshipNote, createdAtEpochMs`; `TrustedContact.validate()` enforces
  non-blank name (≤80), phone with ≥3 digits (≤32), note ≤120.
- Repo: `TrustedContactRepository` (interface, frozen) — `observeContacts(): Flow`,
  `add/update/remove/get`. Impl: JSON serialize into `SecureStore` key
  `trusted_contacts` (encrypted at rest). Emit updates on every mutation.
- UI states: `ContactsUiState`, `ContactEditorUiState` (provided).
- Screens: CONTACTS list + CONTACT_EDIT (`contactId` arg ⇒ edit). Delete →
  `ShadowConfirmDialog(destructive=true)`. Fictional contacts only.

## Alert workflow (Agent 04)

States (frozen enum `AlertState`): `DRAFT → PREPARING → QUEUED → SENDING →
SIMULATED_DELIVERED | FAILED | CANCELLED`.

Flow:
1. `ALERT_SETUP`: pick recipients (multi-select) + edit `AlertMessage` (≤500 chars,
   default demo text prefilled). Validation: ≥1 recipient, non-blank message.
2. `ALERT_CONFIRM`: read-only recipient+message review, visible simulated-delivery
   notice. "Send (simulated)" → create `AlertRequest` (recipient snapshots) →
   record `AlertRecord(PREPARING)` → persist via `PendingAlertStore` →
   `AlertTransport.deliver(request)`.
3. `ALERT_STATUS`: shows `AlertStatusUiState` (provided, incl. honest
   `statusLabel`). Success → `SIMULATED_DELIVERED`; exception → `FAILED` +
   `lastError`; user cancel pre-dispatch → `CANCELLED`; offline/no transport →
   `QUEUED` (persisted, drained only on explicit retry/foreground action — never
   silently as a "real" alert).

## AlertTransport (frozen — `feature/alerts/data/AlertTransport.kt`)

```kotlin
interface AlertTransport {
    val transportId: String
    val isSimulation: Boolean
    suspend fun deliver(request: AlertRequest): AlertReceipt
}
```

- Agent 04 implements `SimulatedAlertTransport` (`transportId="simulated"`,
  `isSimulation=true`): short delay, returns `AlertReceipt(simulated=true)`,
  performs **zero** network/SMS I/O.
- `AlertDeliveryException` for failures.
- Future live transport: separate owner-approved work; same interface; must set
  `isSimulation=false` and produce real receipts only after verified delivery.
  Integration points documented in doc 13/17.

## PendingAlertStore (frozen interface)

`observeRecords`, `save`, `updateState`, `pendingRecords`, `clear`. Impl: JSON in
`SecureStore` key `alert_records`. QUEUED/SENDING records = pending queue.
Cancellation: `updateState(alertId, CANCELLED)` before transport completes.

## Honesty requirements

- UI must always label simulation (visible text + contentDescription).
- Never claim help is coming, a responder was notified, or delivery occurred.
- `SIMULATED_DELIVERED` label: "Simulated delivery completed — no real alert was
  sent" (already in `AlertStatusUiState.statusLabel`; reuse it).
- No `INTERNET`/SMS permission; no hidden outbound requests.

## Files (Agent 04 owns)

`feature/contacts/**`, `feature/alerts/**`, tests under `app/src/test/...` and
`app/src/androidTest/...` for those packages. May NOT modify core/*, other
features, Gradle, manifest.

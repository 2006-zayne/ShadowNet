# Agent 04 — Alert State Machine

Frozen enum `AlertState` (contract, `feature/alerts/domain/AlertModels.kt`):

```text
DRAFT → PREPARING → QUEUED → SENDING → SIMULATED_DELIVERED | FAILED | CANCELLED
```

## Who drives it

`AlertWorkflow` (`feature/alerts/domain/AlertWorkflow.kt`) is the **only**
component that transitions alert records. ViewModels and screens never write
states directly; they call `dispatch`, `retry`, `cancel`, `resumeQueued`.

## Transition table (enforced)

| From | To | Trigger |
|---|---|---|
| DRAFT | PREPARING | `dispatch()` — user tapped "Send (simulated)" |
| QUEUED | PREPARING | `dispatch()`/`retry()`/`resumeQueued()` — explicit only |
| FAILED | PREPARING | `retry()`/`dispatch()` — explicit only |
| PREPARING | QUEUED | automatic next step (crash-safe persist point) |
| QUEUED | SENDING | automatic next step (hand-off to transport) |
| SENDING | SIMULATED_DELIVERED | transport returned `receipt.simulated == true` |
| SENDING | FAILED | `AlertDeliveryException`, unexpected error, or `simulated == false` receipt |
| SENDING | QUEUED | caller coroutine cancelled mid-dispatch (scope death) — "Dispatch interrupted — explicit retry required" |
| DRAFT/PREPARING/QUEUED/SENDING | CANCELLED | `cancel()` — CAS; late transport completion cannot overwrite |
| SIMULATED_DELIVERED/FAILED/CANCELLED | — | terminal; `dispatch()` returns record unchanged |

Any other transition is rejected by the compare-and-set guard.

## Persistence & crash safety

- `SecureStorePendingAlertStore` (`alert_records` key, SecureStore JSON).
- Every transition is persisted **before** the next step runs.
- **Process death reconciliation** (on store load, once per process):
  records found in `PREPARING` or `SENDING` are impossible in a live process
  at load time → rewritten to `FAILED` with
  `"Interrupted before completion — explicit retry required"`.
  `QUEUED` records are left queued.
- Rationale: an interrupted *simulated* dispatch must never be reported as
  delivered, and a queued record must never silently become a send later.

## Race & duplicate protection

1. `AlertWorkflow.inFlight` set — second `dispatch(alertId)` in the same
   process returns the current record without touching the transport.
2. `AtomicAlertStore.transitionState` — every transition is a CAS under the
   store mutex: it applies only if the record's current state is in the
   expected set. Cancel-during-SENDING therefore beats a late receipt.
3. `dispatchMutex` serializes the whole pipeline per workflow instance.
4. `AlertConfirmViewModel` additionally guards the button via
   `recordState`/`isSending` and `dispatchJob.isActive`.

## Queue semantics

- `pendingRecords()` = records in `QUEUED` or `SENDING` (post-reconciliation
  SENDING cannot persist, so effectively QUEUED).
- `resumeQueued()` is invoked **only** by the explicit "Retry queued alerts
  (simulated)" button on `ALERT_STATUS`. No WorkManager, no boot receiver,
  no silent background dispatch — per contract a demo queued job must never
  turn into a real alert.
- A queued record is always dispatched through whatever `AlertTransport` the
  workflow was constructed with; in this build that is always the simulated
  transport.

## Honesty invariants

- `SIMULATED_DELIVERED` is produced **only** when
  `receipt.simulated == true`. A non-simulated receipt maps to FAILED
  ("Transport returned a non-simulated receipt") — there is no real-delivered
  state in this build.
- `FAILED` always carries `lastError`; `QUEUED`/`SENDING` interrupted states
  carry explanatory `lastError` text.
- UI label for success is the frozen `AlertStatusUiState.statusLabel`:
  "Simulated delivery completed — no real alert was sent".

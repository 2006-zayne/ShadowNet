# 07 — Contacts and Alert Acceptance

## Trusted contacts (Agent 04)

- `SecureStoreTrustedContactRepository` over the shared encrypted `SecureStore`; create/edit/delete via `ContactsScreen` + `ContactEditorScreen`; validation in `TrustedContactValidationTest` (3 tests) + repository tests (10).
- Encrypted persistence, repository cache invalidation on wipe (`invalidate()` + generation guard).

## Alert workflow (Agent 04)

- `AlertWorkflow` state machine preserved: DRAFT → PREPARING → QUEUED/SENDING → SIMULATED_DELIVERED / FAILED / CANCELLED. Atomic compare-and-set via `SecureStorePendingAlertStore.transitionState` (`AtomicAlertStore`).
- `SimulatedAlertTransport` is the ONLY transport in the composition root — no network, no SMS, no Firebase. Every simulated success surfaces "Simulated delivery completed — no real alert was sent."; no claims of real responder notification.
- Setup → review (`alert_confirm?alertId=`) → simulated send → status/history; retry of FAILED/QUEUED is explicit (`resumeQueued` never automatic — `queuedRecordsNeverAutoResume` test); cancellation wins over late completion (`cancelDuringSendingWinsOverLateCompletion`); duplicate submission suppressed (`duplicateDispatchIsSuppressed`).
- Drafts persist in `SecureStorePendingAlertStore` and survive navigation/process death.
- Shared workflow: confirm/status VMs receive the app-scoped `AlertWorkflow` so `isDispatching` tracking is coordinated; VM fallback creates a local instance only in tests.

## Integration additions

- `AlertWorkflow.cancelAllPending()` cancels every cancellable record for the privacy wipe (tests: `cancelAllPendingCancelsCancellableLeavesTerminal`, `cancelAllPendingOnEmptyStoreIsNoOp`).
- 41 alert unit tests pass (store 8, transport 5, workflow 11, VMs 17 across three files).

## Honest labeling

No real delivery is claimed anywhere; simulation notices are visible in UI and reports.

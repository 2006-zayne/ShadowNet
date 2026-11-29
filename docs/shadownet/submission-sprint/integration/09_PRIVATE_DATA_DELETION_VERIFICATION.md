# 09 — Private Data Deletion Verification

## The hazard and the fix

Agent 05's `SecureStoreAppDataController.deleteAllPrivateData()` locks the session FIRST. The lock navigates away from `privacy`, clearing `PrivacyViewModel` and cancelling `viewModelScope` — which would have killed the deletion coroutine mid-wipe.

**Fix:** `PrivacyViewModel.deleteAllPrivateData` runs the wipe on `deletionScope` = `AppDependencies.appScope` (application-scoped, survives ViewModel clearing). On success it invokes `onPrivateDataWiped` → `navigateToCalculatorOnMain` (main-thread hop) and sets `deletionConfirmed` for the still-composed case. Failure sets `deleteError` — success is never claimed on partial failure (`PrivateDataDeletionException`).

## Deletion sequence (verified in `SecureStoreAppDataController`)

1. `sessionManager.lock()` — private content inaccessible immediately.
2. `alertCancellation` → `alertWorkflow.cancelAllPending()` — pending/cancellable alert records cancelled before clearing.
3. `journalRepository.deleteAll()` — arms stale-write guard.
4. All trusted contacts removed; `pendingAlertStore.clear()`.
5. `pinCredentialStore.clear()`; `authThrottleStore` counters reset.
6. `secureStore.clear()` — catch-all for every remaining encrypted record.
7. `cacheInvalidation` → repository `invalidate()` drops in-memory snapshots.
8. `verifyCleared` re-reads observable state; any residue → exception, honest error UI.

Calculator history and theme preference are intentionally preserved (public-surface data, own controls).

## Stale-write hardening (WP12 requirement)

- `SecureStore.wipeGeneration()` added; `FileSecureStore` increments on `clear()`.
- `SecureStoreTrustedContactRepository`, `SecureStorePendingAlertStore`, `SecureStoreIncidentJournalRepository` snapshot the generation before writes and abort if a wipe landed mid-operation — stale async saves cannot recreate deleted records.
- Journal retains its timestamp-based guard as a second layer.

## Regression tests (all passing)

- `deleteAllPrivateDataWipesEverythingAndLocks` — session LOCKED, all stores empty, PIN unenrolled, throttle reset, secure store empty.
- `failedStepIsReportedNotHidden` — `failClear` → `PrivateDataDeletionException`, no false success.
- `staleJournalWriteAfterWipeIsRejected` / `staleUpsertAfterDeleteAllIsDropped` — no resurrection.
- `freshWritesWorkAfterCompletedWipe` (new) — post-wipe journal writes succeed (fresh enrollment path safe).
- `cacheInvalidationHookRunsAfterWipe` (new) — hook invoked.
- `cancelAllPendingCancelsCancellableLeavesTerminal`, `cancelAllPendingOnEmptyStoreIsNoOp` (new).
- `PrivacyViewModelTest`: `fullDeleteSetsConfirmedFlag`, `failedDeleteReportsErrorAndNoFalseSuccess`, `journalOnlyDeleteReportsSuccess`, `themeSelectionPersistsThroughGateway`.

## Residual note

A wipe interrupted by process death could leave partial state; on next launch the session is already locked and the user can re-run deletion from privacy settings after re-enrolling is impossible (PIN cleared → fresh setup). Keystore-backed `FileSecureStore` failure modes are device-dependent and unverified on hardware.

# SNET-07.1 — Report 05: Security Regression Report

## Invariants preserved (verified by inspection + tests)

| Guarantee | Status |
|---|---|
| PIN auth / session authority | Unchanged. All rebuilt screens remain inside `GuardedDestination`; `SessionManager` untouched. |
| Route guards | No route removed or unguarded; `EVIDENCE` gained only an optional `autoImport` query arg, still guarded. |
| Screenshot protection | `ProtectedWindowEffect` (FLAG_SECURE refcount) still composed on every private screen; `PlaybackScaffold` unchanged in that respect. |
| Encryption / vault | `EvidenceRepository`, codec, key manager untouched — presentation-only changes. |
| Session invalidation / lock | Workspace-root back now routes through `onLock` (stricter than before: previously back could leave an unlocked session on the calculator). Capture back handlers never bypass the session. |
| Private-data deletion | `PrivacyScreen` wipe flows unchanged; lock hidden during deletion (was disabled — equivalent). |
| Temp-file cleanup | Capture ViewModels/`cancel` paths unchanged; discard dialogs call the same `cancel(onSaved)`. |
| Calculator | Zero changes to calculator code or behavior. |
| Permissions manifest | Unchanged (CAMERA, RECORD_AUDIO only; no READ_MEDIA_*). |
| Network/cloud | No new dependencies, no network calls, no providers. |
| Data compatibility | No schema/store changes; `SecureStore` payloads untouched. |

## Changes with security relevance

1. **Workspace root back → lock**: closes a gap where system back at the
   workspace root could return to the calculator with the session still
   unlocked. Now identical to the lock action.
2. **Unsaved-media back guards**: prevent accidental loss of captures;
   discarding still flows through the existing `cancel` cleanup.
3. **`autoImport` route arg**: a string flag only; it can at most open the
   file picker once — it cannot import without user selection, and the
   vault/import pipeline is unchanged.

## Regression evidence

- `CalculatorSecurityRegressionTest` — PASS on device (permissions,
  backup-disabled assertions).
- `testDebugUnitTest` — all unit tests pass (see report 06).
- `lintDebug` — 0 errors.
- No secrets, keys or credentials added; manifest diff is empty.

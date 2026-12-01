# SNET-07 — 01: Evidence Vault Architecture

Baseline: `main` @ `0cab458` (all prior agent branches merged; canonical repo
`/home/zayne/Shadownet/ShadowNet`, package `com.shadownet.calculator`).

## Package layout

```
feature/evidence/
  domain/EvidenceModels.kt            EvidenceItem, EvidenceType, EvidenceSource,
                                      IntegrityState, EvidenceUsage, limits
  data/EvidenceContainerCodec.kt      chunked AES-256-GCM container (pure JVM)
  data/EvidenceKeyManager.kt          Keystore-wrapped vault key provider
  data/EvidenceJsonCodec.kt           encrypted-metadata codec (SecureStore value)
  data/EvidenceRepository.kt          repository contract + EvidenceStoreRequest
  data/FileEvidenceRepository.kt      file-backed implementation
  data/MediaProbe.kt                  MIME/dimension/duration probing for imports
  presentation/                       Vault, detail, capture, playback composables
```

## Integration points (existing architecture preserved)

- **DI**: `AppDependencies` constructs `AndroidEvidenceKeyManager` +
  `FileEvidenceRepository` (root `filesDir/evidence`), wires the repository into
  `SecureStoreAppDataController` and `evidenceRepository.invalidateCache()` into
  the cache-invalidation hook.
- **Navigation**: five routes added to `ShadowNetRoutes`
  (`EVIDENCE`, `EVIDENCE_DETAIL`, `EVIDENCE_CAPTURE_PHOTO`,
  `EVIDENCE_CAPTURE_VIDEO`, `EVIDENCE_RECORD_AUDIO`), all registered in the
  single NavHost inside `GuardedDestination` (`RequireSession` +
  `ProtectedWindowEffect`) and listed in `PROTECTED_ROUTES`.
- **Session**: one `SessionManager` remains the sole authority. The repository
  observes `SessionState`; every UNLOCKED→LOCKED transition bumps an operation
  generation, cancels in-flight jobs, deletes materialized playback plaintext
  and clears the inventory snapshot. All repository operations call
  `requireSession()` and fail closed.
- **SecureStore**: evidence metadata (titles, descriptions, filenames, journal
  IDs, digests) is stored as one JSON document inside the existing
  AES-256-GCM `SecureStore`, so it inherits Keystore wrapping and is removed by
  `secureStore.clear()`.
- **Privacy wipe**: `SecureStoreAppDataController.deleteAllPrivateData()` calls
  `evidenceRepository.deleteAll()` before `secureStore.clear()`; the deletion
  summary reports `evidenceCount`.
- **Journal**: `EntryEditorViewModel` / `JournalDetailViewModel` accept an
  optional `EvidenceRepository`; associations live on the evidence record
  (`journalEntryIds`), never as embedded media in journal entries.
- **Workspace**: `WorkspaceUiState` gained `evidenceCount`/`evidenceBytes`;
  `WorkspaceViewModel` combines the vault inventory flow; `WorkspaceScreen`
  shows an "Evidence vault" `ShadowNavRow` with the item count.

## Data flow

Capture/import → `EvidenceStoreRequest` (exactly one of `inputStream` /
`plaintextFile`) → `FileEvidenceRepository.storeEvidence` → stream-seal into
`filesDir/evidence/.staging/<id>.part` → fsync → atomic rename to
`blobs/<id>.ev` → commit encrypted index → delete plaintext temp (success
path only; failure preserves the temp for retry).

Playback/preview → `materialize(id)` decrypts to
`filesDir/evidence/.playback/<id>-<uuid>.bin`, tracked in
`materializedFiles`, released via `releaseMaterialized` or session-lock
cleanup. `export(id, out)` streams plaintext only on explicit user action.

## New dependencies

- CameraX `1.4.1` (core, camera2, lifecycle, view, video) — stable, matches
  compileSdk 35 / minSdk 24.
- Media3 `1.5.1` (exoplayer, ui) — stable; used for protected video/audio
  playback over materialized temp files.
- `material-icons-extended` was already present.

No third-party crypto, no network additions, no new permissions beyond
CAMERA + RECORD_AUDIO (both `uses-feature required=false`).

# SNET-07 — 04: Journal Integration, Deletion Semantics and Accessibility

## Journal attachments (WP20)

- Associations are stored on the evidence record (`journalEntryIds`), keyed
  by stable evidence IDs — no media bytes are embedded in journal entries
  and one item can attach to multiple entries.
- `EntryEditorScreen` (existing entries only — a new entry needs its stable
  ID first) shows an "Evidence" card: attached items with Remove, "Attach
  existing…" dialog (checkbox list of vault items), "Import file…" SAF
  picker, and Photo/Video/Audio buttons that navigate to capture routes
  carrying `entryId`; capture ViewModels pass it into
  `journalEntryIds` on commit.
- `EntryEditorViewModel.toggleEvidenceAttachment` applies diffs on save via
  `attachToJournal`/`detachFromJournal`; `JournalDetailScreen` lists
  attachments with Open (→ evidence detail) and Detach.
- `JournalDetailViewModel` observes the vault inventory and filters by
  `entryId in journalEntryIds`; `detachEvidence` removes only the
  association.

## Deletion semantics (WP21/WP24)

- Detach ≠ delete: removing an association leaves the vault item intact;
  journal content is preserved.
- `EvidenceDetailScreen` delete requires `ShadowConfirmDialog` confirmation,
  stops playback (composable disposal + repository plaintext cleanup),
  removes ciphertext + metadata + journal associations, deletes tracked
  materialized temps, and reports failure honestly. Deleting an item that
  is attached shows the association impact in the confirmation text.
- Honest wording: logical deletion is reported; no forensic-erasure claim
  is made (flash storage cannot guarantee it).

## Complete private-data deletion (WP25)

`SecureStoreAppDataController.deleteAllPrivateData()` now calls
`evidenceRepository.deleteAll()` before `secureStore.clear()`. `deleteAll`
cancels in-flight ops (`activeJobs`), bumps the generation, clears the
index, deletes `blobs/`, `.staging/`, `.playback/` recursively, and destroys
the Keystore key wrap. `DeletionSummary.evidenceCount` reports the wiped
count; failure propagates rather than reporting false success. The existing
`alertCancellation`/`cacheInvalidation` hooks include
`evidenceRepository.invalidateCache()`.

## Storage management (WP26)

Vault screen shows item count, encrypted + plaintext totals, per-type
breakdown (`EvidenceUsage.byType`), and free space (`usableSpace`).
`MAX_IMPORT_BYTES` (2 GiB) and streaming seal failures surface as errors;
no automatic deletion of evidence to reclaim space.

## Export (WP23)

`EvidenceDetailScreen` → "Export (removes encryption)" → explicit warning
dialog stating the file will be decrypted and no longer protected →
`CreateDocument` SAF picker → `viewModel.exportTo()` streams plaintext.
Never automatic; session required; original bytes preserved (no
re-encode). Documents without a safe in-app preview route users to export
with the same warning rather than opening external apps silently.

## Accessibility (WP27/WP28)

- All controls are labelled `ShadowButton`/`IconButton`/`OutlinedButton`
  with `semantics.contentDescription` where icon-only (camera switch,
  record/stop, shutter).
- Recording states announced via contentDescription ("Recording in
  progress, M:SS elapsed", "Stop recording", "Start recording").
- Permission screens explain why access is needed in plain text before the
  system prompt.
- 48dp+ touch targets via `ShadowMinTouchTarget`/`size(72.dp)` shutter;
  no color-only state (REC text + icon + semantics); no gesture-only or
  voice-dependent interactions; PIN remains the only auth factor —
  biometric is not required anywhere.
- Vault list supports search + type filter + sort toggle, all reachable by
  keyboard/D-pad navigation order; detail metadata is plain text rows.
- Font scaling: screens use scrollable Columns and `weight` layouts;
  landscape handled by the same single-pane layouts (camera preview uses
  `PreviewView.ScaleType.FILL_CENTER`).

## Protected playback (WP17–19)

- Images: `EvidencePlayback` protected viewer — decode materialized temp,
  zoom/pan gestures with a labelled "reset zoom" fallback button,
  `contentDescription` on the image; bitmap released on dispose.
- Video/audio: Media3 `Player`/`PlayerView` (or styled surface) over the
  materialized temp file with play/pause/seek and position readout; player
  released in `DisposableEffect.onDispose`; session lock disposes the
  screen AND the repository deletes playback temps.
- Documents: PDF preview where renderable in-app; otherwise explicit
  export-with-warning path.

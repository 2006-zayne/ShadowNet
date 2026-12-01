# SNET-07.1 — Report 02: Page-by-Page Rebuild Report

Every protected page now uses `ProtectedScreen` (consistent back + lock +
pane title + inset-safe scaffold). Behavior contracts (ViewModels,
repositories, routes, permission flows, crypto) are unchanged.

## Workspace home (`workspace`)

- Title "Private space"; **no back button** (root destination) — system back
  is routed through `onLock` via `BackHandler` inside `WorkspaceDashboard`,
  so back exits the protected session safely (same path as the lock action).
- "Capture evidence" section: four `ShadowActionCard`s — **Take photo**,
  **Record video**, **Record audio**, **Import files** — wired directly to
  the existing routes:
  - photo → `evidence/capture/photo`, video → `evidence/capture/video`,
    audio → `evidence/record/audio`
  - import → `evidence?autoImport=true` → vault opens its SAF picker once
    (`rememberSaveable`-guarded `LaunchedEffect`, new optional
    `NavArgs.AUTO_IMPORT` route arg).
- Adaptive layout: `BoxWithConstraints` → 2 columns at ≥480 dp, single
  column below (verified on TECNO BD4j, 360 dp → single column).
  *(Device test caught and fixed a real bug: cards were emitted as `Box`
  siblings and overlapped; now wrapped in `Column`.)*
- "Manage" section (`ShadowNavRow`s in one `ShadowCard`): Evidence vault
  (count), Incident journal (count), Trusted contacts (count),
  Safety and alerts (pending count / last state), Support resources,
  Privacy and settings.
- Prototype disclaimer retained at the bottom.

## Evidence vault (`evidence`)

- `ProtectedScreen`; scrollable column with `.imePadding()`.
- New optional `autoImportFiles` param launches the existing
  `OpenDocument` picker once per entry (workspace "Import files" path).
- Search/filter/sort, storage usage, capture/import buttons unchanged.

## Evidence detail (`evidence/detail`)

- `ProtectedScreen`; scrollable detail + actions unchanged; `.imePadding()`.

## Photo capture (`evidence/capture/photo`)

- `ProtectedScreen`; camera preview, shutter, flash, camera switch unchanged.
- `BackHandler`: with an unsaved capture (`CAPTURED` phase) shows
  `ShadowConfirmDialog` "Discard photo?" → `viewModel.cancel(onSaved)`.
- Preview/retake/save pane gains `.imePadding()` for the title field.

## Video capture (`evidence/capture/video`)

- `ProtectedScreen`; preview, REC indicator + elapsed timer, camera switch,
  explicit start/stop controls unchanged.
- `BackHandler` inside the preview pane: back **while recording** stops and
  finalizes the clip (finalize event → `RECORDED` review) instead of
  abandoning it; back with an unsaved recording shows "Discard recording?".
- Review pane gains `.imePadding()`.

## Audio recorder (`evidence/record/audio`)

- `ProtectedScreen`; start/pause/resume/stop, elapsed timer, playback preview
  unchanged.
- `BackHandler`: while `RECORDING`/`PAUSED` stops + finalizes to review;
  with unsaved audio shows "Discard recording?".
- Review pane gains `.imePadding()`.

## Media playback (`EvidencePlayback`)

- Kept dedicated full-screen scaffold for viewers; added
  `safeDrawingPadding` so the close control and page indicators clear the
  status bar and gesture/nav bars.

## Journal (`journal`, `journal/detail`, `journal/editor`)

- List: `ProtectedScreen` + FAB "New entry" (moved into scaffold
  `floatingActionButton` slot).
- Detail: `ProtectedScreen` with edit/delete moved into the top-bar
  `actions` slot; attachments section unchanged.
- Editor: `ProtectedScreen` (title "New entry"/"Edit entry"), kept existing
  `.imePadding()` + scroll; **new** unsaved-changes guard — system back with
  non-blank title/notes/date shows "Discard changes?" before `onCancel`.

## Trusted contacts (`contacts`, `contacts/edit`)

- List: `ProtectedScreen`, "Add contact" moved to inset-safe `bottomBar`.
- Editor: `ProtectedScreen` with Save/Cancel in `bottomBar`; scroll column
  gained `.imePadding()`.

## Alerts (`alert_setup`, `alert_confirm`, `alert_status`)

- All three on `ProtectedScreen`; setup keeps Review/Manage buttons in
  `bottomBar`; confirm keeps Send (simulated)/Back/Cancel in scroll content;
  status keeps retry/resume-queue actions in the list. Shared
  `AlertScreenHeader` deleted. Simulation notice and honest state labels
  unchanged.

## Support resources (`resources`)

- `ProtectedScreen`; grouped list + demo-content badges + disclaimer
  unchanged.

## Privacy & settings (`privacy`)

- `ProtectedScreen`; theme radio group, privacy explanations, delete
  confirmations unchanged. Lock action is hidden while a deletion is
  in-flight (previously it was rendered disabled — same safety outcome).

## Navigation wiring (`MainActivity`, `ShadowNetRoutes`)

- Workspace destination passes all new callbacks; EVIDENCE route accepts
  optional `autoImport` arg. No routes removed; all evidence/journal/contact/
  alert routes remain behind `GuardedDestination`.

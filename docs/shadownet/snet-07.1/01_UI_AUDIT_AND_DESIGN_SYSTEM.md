# SNET-07.1 — Report 01: UI Audit and Design System

Baseline: `main` at `41823c9` (post-SNET-07). Scope: every screen behind the
PIN/session guard (`GuardedDestination` routes in `MainActivity`).

## Audit findings (pre-rebuild)

| Area | Finding |
|---|---|
| Workspace home | Evidence capture buried inside the vault; no primary capture actions; dashboard used a bespoke header/stat layout inconsistent with other screens. |
| Screen scaffolds | Three different patterns in use: `Scaffold`+`CenterAlignedTopAppBar` (journal, resources, privacy, editor), `Scaffold`+hand-rolled `Row` header (contacts, contact editor), `Scaffold`+shared `AlertScreenHeader` (alerts), raw `Scaffold` (capture screens). Back/lock buttons, titles and dividers differed per screen. |
| Safe areas | `Scaffold` top bars consumed the status bar, but bottom bars and scrollable content had no consistent IME/navigation-bar inset handling; `EntryEditorScreen` had `.imePadding()` while sibling forms did not. Playback scaffold had no inset handling at all (close button could sit under the status bar). |
| Back behavior | No unified contract: workspace root back popped to an unlocked calculator; capture screens had no unsaved-media confirmation; journal editor had no dirty-check. |
| Touch targets | Material3 `IconButton` measured 40 dp on device (below the 48 dp requirement) in `ShadowTopBar`. |
| Semantics | Inconsistent `paneTitle` coverage; alert/contact headers set it manually per screen. |

## Design system delivered

Existing tokens were extended, not replaced (`core/designsystem/`):

- **`ProtectedScreen`** (new, `components/ProtectedScreen.kt`) — the single
  scaffold for every protected page. Wraps `Scaffold` + `ShadowTopBar`
  (accessible back, lock action, optional `actions` slot), sets `paneTitle`,
  pads `bottomBar` by `ime ∪ navigationBars`, and hands `PaddingValues` to
  content. `ShadowTopBar` back/lock `IconButton`s are now explicitly
  `Modifier.size(48.dp)` (`ShadowMinTouchTarget`) — verified 48 dp on device.
- **`ShadowActionCard`** (new, `ShadowSurfaces.kt`) — primary action card with
  merged semantics (`contentDescription` = title + supporting text, `Role.Button`),
  96 dp min height, used for the four workspace capture actions.
- **`ShadowNavRow`** (existing) — reused for all workspace management rows with
  leading icons, supporting text and trailing counts.
- Reused unchanged: `ShadowCard`, `ShadowSectionHeader`, `ShadowButton`
  (PRIMARY/SECONDARY/DANGER/TEXT), `ShadowConfirmDialog`, `ShadowTextField`,
  `ShadowLoadingState`/`ShadowEmptyState`/`ShadowErrorState`,
  `ShadowStatusChip`, `ProtectedWindowEffect` (FLAG_SECURE refcount).
- Palette remains the existing charcoal `Light*`/`Dark*` semantic tokens;
  no gradients, ornament or new animations introduced.

## Migration map

All private screens now compose `ProtectedScreen`:

- `WorkspaceScreen` (rewritten), `EvidenceVaultScreen`, `EvidenceDetailScreen`,
  `CapturePhotoScreen`, `CaptureVideoScreen`, `AudioRecordScreen`,
  `JournalScreen`, `JournalDetailScreen`, `EntryEditorScreen`,
  `ContactsScreen`, `ContactEditorScreen`, `AlertSetupScreen`,
  `AlertConfirmScreen`, `AlertStatusScreen`, `ResourcesScreen`,
  `PrivacyScreen`.
- `EvidencePlayback` keeps its own full-screen scaffold (media viewers need
  edge-to-edge content) but gained `safeDrawingPadding`.
- Dead per-screen headers removed: `ContactsHeader`, `AlertScreenHeader`.

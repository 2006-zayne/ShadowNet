# SNET-07.1 — Report 03: Navigation and Safe-Area Verification

## Edge-to-edge / WindowInsets strategy

| Surface | Handling |
|---|---|
| Status bar / cutout | `TopAppBar` inside `ProtectedScreen` consumes it via `TopAppBarDefaults.windowInsets`; playback scaffold uses `safeDrawingPadding`. |
| Navigation bar (gesture + 3-button) | `ProtectedScreen.bottomBar` wraps content in `windowInsetsPadding(ime ∪ navigationBars)`; scrollable pages rely on Scaffold content padding + `.imePadding()` on form/scroll columns. |
| IME / keyboard | `imePadding()` added to every scrollable form/review column (journal detail/editor, contact editor, alert setup/confirm, capture review panes, evidence vault/detail, privacy). Bottom bars are lifted by the `ime ∪ navigationBars` union, so Save/Review/Cancel buttons stay above the keyboard. |
| Landscape | No orientation locks added; layouts are width-adaptive (`BoxWithConstraints` ≥480 dp → 2-col capture grid) and scroll vertically; top bar and bottom bars remain inset-safe in landscape. |
| Scrollable content | All long pages scroll (`verticalScroll`/`LazyColumn`) with bottom spacer; nothing interactive is pinned under system bars. |
| Duplicate padding | Migrated screens apply `Modifier.padding(innerPadding)` exactly once from `ProtectedScreen`; per-screen `.imePadding()` added only inside scroll containers. |

## Back navigation contract

- **Workspace root**: `BackHandler` → `onLock` (session lock + return to
  calculator). Verified on device (`workspaceRootBackPressLocksSession`).
- **Sub-pages**: top-bar back → `popBackStack` (existing behavior preserved).
- **Unsaved data**: photo/video/audio capture with un-saved media and the
  journal editor with dirty fields show `ShadowConfirmDialog` before
  discarding; back *during* active recording stops + finalizes to the review
  step rather than abandoning the take.
- All protected routes remain inside `GuardedDestination`/`SessionGuard`;
  no deep links or exported components added.

## Device verification (TECNO BD4j, Android 11)

- `ProtectedScreenTest.workspaceRootBackPressLocksSession` — PASS (back
  dispatch invokes lock exactly once).
- `ProtectedScreenTest.protectedScreenShowsTitleBackAndLock` — PASS
  (back + lock rendered, ≥48 dp, callbacks fire).
- `ProtectedScreenTest.protectedScreenSetsPaneTitleForScreenReaders` — PASS.
- `WorkspaceScreenTest` — 5/5 PASS (capture cards, manage rows, callbacks,
  loading, error-retry).
- Full suite: 34/37 PASS; the 3 failures are the pre-existing
  `CalculatorAccessibilityTest` focus/key cases documented in SNET-07
  report 05 (untouched calculator code, TECNO-specific).

## Not device-verified (honest)

- TalkBack/Switch Access traversal order on the new layout (semantics are
  asserted in tests; live screen-reader pass pending owner check).
- IME-open behavior on the physical keyboard (logic verified by insets code
  + unit-level layout; needs manual confirmation).
- Landscape capture framing (CameraX `FILL_CENTER` preview adapts; visual
  check pending).

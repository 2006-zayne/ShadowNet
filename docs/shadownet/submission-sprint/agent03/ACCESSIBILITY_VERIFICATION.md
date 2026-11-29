# Agent 03 — Accessibility Verification

Scope: workspace dashboard + the two new shared components. Per foundation doc
12, source-level compliance is implemented and verified by semantics tests;
**actual TalkBack/Switch Access behavior is UNVERIFIED — no authorized device
is available.** Nothing below claims certification.

## Implemented measures

| Requirement | Implementation |
|---|---|
| Pane title | `ShadowTopBar` sets `paneTitle` on its title `Text`; `WorkspaceDashboard` additionally sets `paneTitle = "Private space"` on the `Scaffold` root. |
| Traversal order | Visual order = semantics order: top bar (back?/title/lock) → demo card → summary → nav rows → disclaimer. Lock is always the last top-bar control (actions slot precedes it). |
| Icon labels | Back: `"Back"`; Lock: `"Lock private space"`; decorative icons (`Science`, `Lock` in disclaimer): `contentDescription = null`. |
| Touch targets | `IconButton`/`ShadowButton`/`ShadowNavRow` all ≥48 dp (`ShadowMinTouchTarget` enforced inside foundation components). |
| Non-color-only status | `ShadowStatusChip` always renders a text label and announces `"Status: <label>"`; pending alerts also have "N waiting" text and a nav-row trailing "N pending". Alert labels are full sentences, not color-coded dots. |
| Live regions | Loading = `Polite` (foundation `ShadowLoadingState`); error = `Assertive` (foundation `ShadowErrorState`). Counts are plain text — not announced spontaneously. |
| Large fonts | All text in `sp` via theme typography; layout is a single `verticalScroll` column with `weight(1f)` rows — no fixed heights; verified structurally, not on-device. |
| Focus | No overlays/dialogs on this screen; `ShadowNavRow`/`ShadowButton` use native `clickable`/`Role.Button` so Switch Access and keyboard traversal work without custom focus code. |
| Sensitive announcements | Dashboard announces only counts and labels — no contact names, phone numbers, journal titles or message bodies are rendered or announced here. `lastAlertStateLabel` is a state phrase only. |
| Gestures/speech/timing | None required. Lock is a single tap; all navigation is tap-based. |
| Screen protection | `ProtectedWindowEffect()` (FLAG_SECURE) applied at `WorkspaceScreen` root while composed; removed on dispose. Not disabled for evidence collection. |

## Component-level notes

- `ShadowTopBar`: `titleLarge` + `FontWeight.SemiBold`, single-line ellipsized
  title; `paneTitle` semantics; both `IconButton`s expose content descriptions
  and ≥48 dp targets. `actions` slot is placed before the lock action so lock
  remains last in traversal order.
- `ShadowStatusChip`: `mergeDescendants` + explicit `contentDescription =
  "Status: <label>"`; inner `Text` semantics cleared to avoid double
  announcement. Non-interactive by design — no role, no click action.

## Test coverage (see TEST_RESULTS.md)

- JVM: 8 `WorkspaceViewModelTest` cases (counts, updates, empty, pending
  filter, partial failure, refresh, honest labels).
- Instrumented (compiled, not executed — no device): 5 `WorkspaceScreenTest`
  cases asserting displayed texts, click actions on lock/nav/demo button,
  text+chip pending status, loading text, and error retry.

## Known limitations / residual risks

- TalkBack traversal order and Switch Access scanning are asserted only via
  semantics properties in instrumentation tests that have **not been run**.
  Device verification is an Agent 06 task (`DEVICE_TEST_CHECKLIST` approach).
- `FLAG_SECURE` does not stop a camera photographing the physical screen or
  all accessibility services from reading semantics (documented in
  `ProtectedWindow.kt`); residual risk T-14 stands.
- Very large font scales (≥2×) are structurally supported (scroll + weighted
  rows) but not visually verified on a device.

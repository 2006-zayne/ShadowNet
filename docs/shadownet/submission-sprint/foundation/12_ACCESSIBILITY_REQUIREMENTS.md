# 12 — Accessibility Requirements

Accessibility is a core Shadow Net requirement. Source-level compliance is required;
actual TalkBack/Switch Access testing is **BLOCKED** (no device) and must be reported
as unverified, never claimed.

## Requirements (all screens)

- **TalkBack**: every interactive element has a meaningful `contentDescription`
  or merged-semantics label; decorative elements use `clearAndSetSemantics`;
  pane titles on each screen; status conveyed by text/stateDescription, not color.
- **Switch Access / keyboard**: all actions via native `clickable`/`Role.Button`
  (or selectable/radio roles); ≥48 dp targets (`ShadowMinTouchTarget`);
  no gesture-only or timed interactions.
- **Focus**: logical traversal order matching visual order; dialogs/overlays move
  focus appropriately (pattern: `FocusRequester` on open, like HistoryOverlay);
  focus returns on dismiss.
- **Announcements**: results/errors/status via `LiveRegionMode.Polite`
  (Assertive only for errors); lockout countdown announced politely; PIN length
  via `stateDescription`.
- **Large font**: all text in `sp`; layouts must reflow at 1.3×–2.0× font scale —
  use `verticalScroll`/`LazyColumn`, `heightIn` not fixed `height` for content
  that must grow; verify on device later.
- **Contrast**: theme semantic colors; calculator retains WP1-corrected tokens.
- **Non-verbal**: no workflow requires speech, hearing, or vision; PIN pad fully
  operable by touch/keyboard/switch.
- **Sensitive announcements**: protected screens announce only the focused
  control's label; avoid announcing full message/contact lists automatically;
  journal details announce on focus, not as live regions. Document the residual
  risk that a nearby listener can hear TalkBack (threat model T-14).

## Per-surface notes

- **Calculator**: existing WP2 semantics preserved; new entry button needs
  neutral-but-clear label ("Private space" — honesty over stealth for the demo).
- **PIN screens**: digits as buttons "1"–"9"/"0", "Delete"; dot indicators expose
  `stateDescription` "n of max digits"; no announcement of PIN digits beyond the
  tapped key label.
- **Alert confirm**: simulated-delivery notice must be readable by screen reader
  (plain text node, not just color/icon).
- **Dialogs**: `paneTitle` set (foundation components do this); confirm/cancel
  labeled; destructive styled but still announced by text.
- **Lists**: rows merge descendants; each row announces title + key detail
  (e.g. "Amina, phone …, button").

## Test conventions

- JVM: pure logic (validation, throttle, parser) under `app/src/test`.
- Instrumentation: semantics assertions under `app/src/androidTest` following
  `CalculatorAccessibilityTest` patterns (compiled now, executed when a device
  exists). Each agent adds tests for their screens' key semantics.
- Manual checklist: reuse `docs/shadownet/wp2/DEVICE_TEST_CHECKLIST.md` approach
  for protected screens once a device is available (Agent 06).

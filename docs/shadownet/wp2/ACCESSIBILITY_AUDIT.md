# WP2 Accessibility Audit and Gap Analysis

Status: **WP2 implementation audit**. This document records the accessibility baseline found after
WP1, the changes made in WP2 and the defects/verifications that remain open.

The calculator remains a public calculator prototype. No protected mode, emergency workflow,
authentication or backend exists. WP2 does not declare WCAG, TalkBack, Switch Access or survivor
readiness.

## 1. Audit method and evidence

Inspected:

- `app/build.gradle.kts`, WP1 architecture and security documentation.
- `AccessibleCalculatorKey`, `CalculatorUiState`, `CalculatorViewModel`.
- Display, keypad, history overlay and appearance-settings components.
- Compose instrumentation and unit tests.
- Android manifest and built APK permissions/backup flags (WP2 rechecked after changes).
- WP1 implementation report and architecture decisions.

Evidence limitations:

- No authorized Android device or runnable AVD is available.
- Compose UI/instrumentation tests compile but have not executed.
- TalkBack, Switch Access, keyboard behavior and font scaling were not exercised on a physical
  device or emulator.
- Source inspection and semantics tests are not a substitute for assistive-technology testing.

## 2. Baseline findings after WP1

### Strengths retained from WP1

- `AccessibleCalculatorKey` provides native Compose clickable semantics, button role, content
  descriptions, optional state descriptions and a 48 dp minimum target.
- Equals exposes a native click action and accessible name.
- SHIFT/ALPHA expose on/off state descriptions.
- No gesture-only actions are required.
- Backup is disabled; only auto-generated AndroidX dynamic-receiver permission exists.
- Demonstration interception UI is absent.
- Calculator logic and parser remained unchanged.

### Demonstrated gaps targeted in WP2

| ID | Finding | Risk | WP2 treatment |
|---|---|---|---|
| A-01 | Secondary faceplate labels (`CONST`, `EXE`, `÷√`, `S⇕D`) and status bullets entered the accessibility tree | Verbose/confusing TalkBack output | Removed from semantics with `clearAndSetSemantics` |
| A-02 | Status indicators were exposed as separate tiny fragments | Non-logical traversal and unclear status | Combined into one `"calculator_status"` description; child texts hidden |
| A-03 | Expression used raw symbols such as `×`, `÷`, `−`, `√(` | Ambiguous/unintelligible speech | Pure `spokenExpression()`; unit-tested |
| A-04 | Result preview/error did not expose live-region/result semantics | Blind users would miss result/error state | Result/error nodes expose content description and polite live region |
| A-05 | Header buttons and history items used inconsistent roles/labels | Switch/keyboard/TalkBack inconsistency | History entries are button-role controls with explicit descriptions; close focus request |
| A-06 | History overlay did not identify itself as a pane or request focus | Focus could remain on background calculator | `paneTitle`, tagged pane, initial focus request to Close |
| A-07 | Several accessible names described the printed glyph rather than the action | Misleading nonvisual operation | Action-accurate names for known miswired keys; visible glyph unchanged |
| A-08 | ALPHA toggled an in-memory flag with no assigned functions and no explanation | Silent no-op | State description now explicitly says `Off/On, no functions assigned` |
| A-09 | Root and dialogs did not declare pane titles | Entering a region was not identified | Added `Scientific calculator`, history and appearance pane titles |
| A-10 | Decorative `EXE`/secondary labels could be announced redundantly | Duplicate announcements | Hidden from semantics |
| A-11 | Accessibility regression tests did not cover announcements/live regions/keyboard | Regressions could reappear | Added semantics, keyboard, live-region, error and history overlay tests |
| A-12 | No explicit no-network/backup WP2 regression test | Privacy drift possible | Added contextual permission/backup instrumentation checks |

## 3. Changes implemented

### Reusable accessibility support

- `SpokenMath.kt` (pure Kotlin): converts expressions to non-ambiguous spoken text, for example
  `sin(90)` → `sine of 90 close parenthesis`, `10÷0` → `10 divided by 0`.
- No custom accessibility service, overlay or gesture system was introduced.
- No speech recognition, microphone permission or voice dependency was added.

### Display

- Status merged into one accessible description: shift/alpha state, math input, angle unit and
  scientific/standard mode.
- Expression node exposes `Expression: …` with the spoken form.
- Result preview/error is one accessible node with a polite live region:
  `Result: …` or `Error: …`.
- Visible glyphs remain for sighted users; screen-reader output uses descriptions.
- Focus remains on the changed control; equals remains the evaluation action.

### Keypad

- Accessible names now describe the action users actually receive for demonstrably miswired keys,
  e.g. `x²` is announced as `Power`, `RCL` as `Euler's number`, and `CALC`/`d/dx`/`hyp` as
  `Absolute value`.
- ALPHA is announced as `Alpha` with `… no functions assigned` state text.
- Keycap text and secondary printed labels are semantics-hidden; the clickable button carries the
  accessible name.
- All controls remain native buttons with 48 dp targets and no gesture-only behavior.

### History and appearance

- History overlay declares `Calculation history` pane title, a test tag, and requests focus on
  its Close button when opened.
- History rows are explicit button-role controls with descriptions such as
  `Calculation two plus two, result four` through the spoken expression converter.
- Close/Clear History buttons retain explicit names; deprecated `Divider` was replaced.
- Appearance dialog declares `Appearance / Theme` pane title; radio-button rows retain selectable
  semantics and textual labels.

### Tests added

- `SpokenMathTest`: 4 JVM tests.
- `CalculatorViewModelTest`: added division-by-zero accessible error-state regression (now 10 JVM
  tests in the class).
- `CalculatorAccessibilityTest`: rewritten/extended to cover equals semantics, role, keyboard key
  activation, focus, SHIFT/ALPHA/MODE states, spoken expression, result live region, accessible
  divide-by-zero error, decorative-label hiding, pane/focus for history overlay, normal evaluation,
  previously intercepted input and hidden protected-state text.
- `CalculatorSecurityRegressionTest`: backup flag and absence of emergency/network/location/media/
  contacts permissions.
- Android instrumentation tests compile but were **not executed** because no device is connected.

## 4. Screen-reader behavior: expected interaction

A TalkBack user is expected to:

1. Hear the root pane as `Scientific calculator`.
2. Encounter the compact display status as one description.
3. Read the expression and receive result/error announcements through the polite live region.
4. Traverse controls in visual order with one announcement per control.
5. Hear `Shift, Off/On, button` and `Alpha, Off/On, no functions assigned, button`.
6. Activate controls with native accessibility click actions (or physical keyboard where the device
   exposes it in Compose).

This sequence has been implemented but not exercised with TalkBack.

## 5. Speech-independent interaction

All calculator operations remain touch/click actions. No voice input is required. Physical keyboard
activation is implemented through native Compose clickable focus/Enter behavior and is covered by a
compiled keyboard test; it is **not device-verified**. Switch Access compatibility relies on the
same native button semantics and is **not device-verified**. There is no microphone permission and
no speech dependency.

## 6. Motor accessibility

- 48 dp minimum interactive component size remains enforced by `AccessibleCalculatorKey`.
- Adjacent-control spacing remains 6 dp; visual keycap layout was not redesigned.
- No timed interactions or gesture-only actions exist.
- ALPHA is admitted as non-functional rather than being hidden or silently presented as a working
  key.
- Focus indicators come from Compose/Material defaults; device rendering is unverified.

Accidental activation cannot be eliminated by Compose semantics. Touch-exploration behavior and
Switch Access activation must be checked manually on a device; see the device checklist.

## 7. Visual accessibility

- Text uses `sp`; calculator theme uses existing design-system tokens.
- WP1 contrast corrections for ALPHA, DEL, AC and error text are retained.
- Error state is not color-only: it has an `Error:` prefix and accessible description.
- Status changes also have semantics, not only color.
- Font scaling and enlarged text remain **NOT TESTED**: the fixed 210 dp display and compact
  keypad have not been validated at 1.3×/2.0× font scale on a device.
- No full contrast audit or display-scaling review was performed in WP2.

## 8. Errors and offline behavior

- Division by zero produces visible and accessible `Error: Cannot divide by zero`; unit and UI
  tests cover the state (UI test compiled, not executed).
- Calculation errors do not open a modal dialog and do not require network access.
- The app declares no network permission; calculator evaluation is local. A compiled instrumentation
  regression checks permissions, but device execution is blocked.

## 9. Privacy and survivor safety

- No PIN, secret sequence, hidden destination, emergency workflow, location, microphone, evidence,
  SMS, backend or analytics was added.
- WP1 security protections were rechecked: no backup, no emergency/network permissions, no obsolete
  demo strings in the APK, no `TriggerEvaluator` classes.
- Accessibility announcements may reveal expression/result text to a nearby listener. Headphones
  reduce casual listening risk but do **not** guarantee privacy in a shared household, on an
  abuser-controlled device, or when untrusted accessibility services are installed. ShadowNet does
  not disable accessibility services to implement privacy. Users should avoid entering sensitive
  information into the prototype, clear history, and use the most private listening condition
  available to them.
- Android accessibility services can read the UI. ShadowNet does not attempt to disable them;
  malicious services cannot be neutralized by the app.
- The app should never be used with real survivor data while WP2 remains a prototype.

## 10. Remaining defects / not verified

- **WP2-DEF-001:** Calculator key map still contains miswired/decorative labels. Accessible names
  describe actual behavior; visible glyphs were intentionally not redesigned.
- **WP2-DEF-002:** ALPHA has no calculator functions; state now discloses this but the key remains
  visually suggestive.
- **WP2-DEF-003:** Shift+`log`/`ln` still produce invalid expressions; scientific mode remains a
  dead status indicator.
- **WP2-DEF-004:** Fixed display/keypad layout may clip or overflow at large font scales.
- **WP2-DEF-005:** TalkBack, Switch Access, keyboard navigation, focus order and font scaling are
  not device-verified.
- **WP2-DEF-006:** Instrumentation tests pass only as compile-time build output; runtime PASS is
  BLOCKED.
- **WP2-DEF-007:** Result/error live-region announcements may be verbose during expression editing
  and were not heard on a device.
- **WP2-DEF-008:** Focus move to history Close is implemented but unverified on a device.
- **WP2-DEF-009:** No independent WCAG review, no survivor-safety review and no assistive-technology
  usability study has been performed.
- **WP2-DEF-010:** GitHub CI has not run because WP2 changes are uncommitted/unpushed.

## 11. WP3 recommendations

Do not begin protected/emergency work until stakeholders decide the authentication, duress,
recovery, screenshot/recents and backend questions in the WP1 security architecture. Independent of
that path:

- Complete a device accessibility matrix (§ device checklist) before any pilot.
- Fix the calculator key map or remove dead keys before relying on nonvisual calculator output.
- Implement a responsive large-font layout and repeat contrast testing.
- Add SavedStateHandle restoration and lifecycle tests.
- Rename the application ID/package before public distribution.
- Consider a `core/testing` helper only if shared test utilities grow; no such abstraction was
  added in WP2.

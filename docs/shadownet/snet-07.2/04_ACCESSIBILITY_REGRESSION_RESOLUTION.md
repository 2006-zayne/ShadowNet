# SNET-07.2 — Report 04: Accessibility Regression Resolution

## The three failing `CalculatorAccessibilityTest` cases

`keyboardActivationOperatesCalculatorControls`,
`equalsCanBeFocusedForKeyboardAndSwitchAccess`,
`historyOverlayAnnouncesPaneAndMovesFocusToClose`.

## Root cause (verified on TECNO BD4j AND emulator — not TECNO/HiOS specific)

Compose gates programmatic focus requests while the window is in **touch
mode** (`isInTouchMode=true`, `findFocus=null`). Temporary instrumentation
probes (since removed) showed:

- `requestFocus()` semantics action on calculator keys returned without
  granting focus — `Focused=false`, no node held focus;
- the same request succeeded immediately after a hardware key event flipped
  Compose's input mode out of touch mode;
- real keyboard and Switch Access users pass this gate automatically because
  their key/dpad events arrive as key events first (upstream framework fix
  for a11y `ACTION_FOCUS`, androidx issue 387576999).

So the failures were a **test-environment artifact**, reproduced identically
on the emulator — not a device defect and not app logic. Assertions were
NOT weakened, removed or suppressed.

## Resolution

1. **Compose BOM `2024.10.00` → `2025.05.01`** (compose-ui 1.7.x → 1.8.x):
   picks up upstream accessibility focus fixes for real TalkBack/Switch
   Access `ACTION_FOCUS` handling.
2. **Test environment**: the three focus tests now call
   `enterKeyboardInputMode()` — injects `KEYCODE_TAB` via
   `InstrumentationRegistry.sendKeyDownUpSync`, flipping Compose out of
   touch mode exactly as a real keyboard/Switch Access interaction does.
   Assertions (`assertIsFocused`, `performKeyInput` Enter → "Expression: 7",
   overlay focus-to-close) are unchanged.
3. **History overlay close button**: kept `.focusable()` — the overlay's
   programmatic `FocusRequester.requestFocus()` on open needs a focus target
   that exists regardless of input mode; this was the legitimate product fix
   for `historyOverlayAnnouncesPaneAndMovesFocusToClose`.
4. **Calculator keys**: deliberately do NOT add `.focusable()` — in keyboard
   mode `clickable` is already `FocusableInNonTouchMode`, and an extra
   focusable modifier would create duplicate Tab stops (worse keyboard a11y).

## Verification (TECNO BD4j, Android 11)

- The 3 previously-failing tests: **PASS**.
- Full `CalculatorAccessibilityTest`: **14/14 PASS**.
- TalkBack/Switch Access traversal relies on the same focus chain verified
  here; 48 dp targets, merged semantics, pane titles and live regions are
  asserted by the suite. 200% font / landscape coverage remains as previously
  documented (not regressed by this change).

## Biometric accessibility

- PIN entry offers "Unlock with fingerprint" as a standard
  `ShadowButton` (48 dp, semantics label) — PIN pad remains fully operable.
- The enable dialog is a scrollable, IME-aware surface; `PinPad` keys keep
  their content descriptions and 48 dp+ targets.
- Biometric prompt UI is system-rendered by AndroidX Biometric.

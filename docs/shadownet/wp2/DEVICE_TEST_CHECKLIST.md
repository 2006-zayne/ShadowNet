# WP2 Device Test Checklist

Status: **NOT EXECUTED**. No authorized device or runnable AVD was available during WP2.
`adb devices -l` returned an empty list and `./gradlew connectedDebugAndroidTest` failed with
`DeviceException: No connected devices!`.

Use this checklist on a physical device or emulator before declaring accessibility acceptance.
Each item is PASS/FAIL/BLOCKED until executed.

## 0. Preconditions

- [ ] Debug APK installed from `app/build/outputs/apk/debug/app-debug.apk`.
- [ ] TalkBack enabled.
- [ ] Switch Access enabled (separate pass).
- [ ] Physical keyboard or on-screen keyboard available.
- [ ] Font scale/display size increased to 1.3× and 2.0× (separate passes).
- [ ] No real survivor information is entered.
- [ ] A private listening condition is available; record that headphones reduce but do not guarantee privacy.

## 1. TalkBack traversal

- [ ] Entering the app announces the scientific calculator pane.
- [ ] Status is one description, not fragmented letters and bullets.
- [ ] Settings and History buttons announce `Appearance settings` / `Calculation history`.
- [ ] Expression announces spoken symbols, e.g. `2 plus 3`, not `2+3` as cryptic glyphs.
- [ ] Each key announces its action, not only its glyph (`Multiplication`/`Times` behavior
      consistently; `x²` is announced as the actual action).
- [ ] SHIFT announces off/on state.
- [ ] ALPHA announces off/on state and that no functions are assigned.
- [ ] MODE and DEG/RAD announce degrees/radians state consistently.
- [ ] Secondary faceplate labels are not announced.
- [ ] One announcement per control; no repeated glyph/name duplication.

## 2. Nonvisual operation

- [ ] Enter `2 + 3`, activate Equals; expression announces result `5`.
- [ ] Enter `10 ÷ 0`, activate Equals; accessible error `Cannot divide by zero` is announced.
- [ ] Clear (`AC`) resets the calculator and announces the cleared state appropriately.
- [ ] Delete (`DEL`) removes one character or a whole function prefix.
- [ ] SHIFT then `sin` inserts inverse sine; SHIFT state changes are announced.
- [ ] History overlay opens, focus reaches Close History, item selection restores expression, and
      Clear History works.
- [ ] Appearance dialog opens, options are selectable, Apply/Cancel operate by TalkBack actions.
- [ ] Focus remains in a predictable location after evaluation.

## 3. Switch Access

- [ ] Switch can reach every calculator control.
- [ ] Scan order follows visual order.
- [ ] No control requires a gesture-only activation.
- [ ] Equals, AC and DEL are reachable and operable.
- [ ] Focus does not become trapped inside history or appearance overlays.

## 4. Physical keyboard

- [ ] Tab/arrow traversal reaches calculator controls in logical order.
- [ ] Enter/Space activates the focused key.
- [ ] Focus indicator is visible in light and dark themes.
- [ ] Focus can enter and leave the history overlay and appearance dialog.

## 5. Font scale and visual scaling

- [ ] At 1.3× font scale, all keys remain operable and labels are legible.
- [ ] At 2.0× font scale, layout either remains usable or provides a documented fallback; clipping
      is recorded.
- [ ] Expression and result remain readable at enlarged text.
- [ ] Error text and result text are distinguishable without relying on color alone.
- [ ] Light and dark themes retain contrast for number, operator, DEL/AC and error text.
- [ ] Layout remains recognizable; no WP2 redesign altered the keypad model unexpectedly.

## 6. Error and offline behavior

- [ ] `10 ÷ 0` is announced as a meaningful error, not silence.
- [ ] Error does not open a mandatory modal dialog.
- [ ] Airplane mode / no network: calculator works normally.
- [ ] No notification is emitted for calculation errors.

## 7. Privacy and safety

- [ ] Screen-reader announcements do not reveal a hidden protected mode (none exists).
- [ ] History contains only what the user explicitly enters/saves.
- [ ] Backup remains disabled; app data is excluded from device transfer.
- [ ] No microphone, camera, location, SMS or network permission is requested at runtime.
- [ ] Clear History removes calculator history.
- [ ] A nearby listener cannot use the app; document that headphones reduce risk but do not guarantee privacy.
- [ ] Assistive services cannot be assumed trustworthy; user guidance is documented.

## 8. Security regression

- [ ] No interception/security-hook message is visible or announced.
- [ ] SHIFT + AC clears the calculator and does not close it.
- [ ] Previously intercepted four-digit input evaluates as an ordinary number.
- [ ] No unauthenticated protected destination exists.

## 9. Record results

For each section record device, Android version, TalkBack version/formatting, font scale, theme and
PASS/FAIL/BLOCKED. Any FAIL must be filed as a defect before accessibility acceptance.

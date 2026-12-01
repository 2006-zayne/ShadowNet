# SNET-07.2 — Report 03: UI and Navigation Corrections

## Workspace root back button

`WorkspaceScreen` root `ProtectedScreen` now receives `onBack = onLock`: a
visible toolbar back button locks the session and returns to the calculator,
identical to the system-back path (`BackHandler` → `onLock`). Previously the
root had no visible back affordance.

## Unified discard guards

`CapturePhotoScreen`, `CaptureVideoScreen`, `AudioRecordScreen` and
`EntryEditorScreen` previously let the toolbar back bypass the `BackHandler`
unsaved-data guards. Each now shares one `guardedBack` lambda used by BOTH
the toolbar `onBack` and `BackHandler`:

- active recording → stop + finalize, then leave;
- unsaved photo/video/audio/journal → `ShadowConfirmDialog` discard
  confirmation;
- otherwise → leave.

`CaptureVideoScreen` publishes its stop action via
`DisposableEffect`/`onStopActionChanged` so the guard can finalize recording
before navigating.

## Capture layout / insets

- Workspace capture grid threshold lowered 480 dp → 340 dp so the four
  capture actions stay prominent in a two-column layout on compact screens.
- Verified no duplicate inset padding: `ProtectedScreen`/`Scaffold` content
  insets exclude IME; `.imePadding()` is applied only to scrollable content.
  Status bar, navigation bar and display cutout handled by edge-to-edge +
  `ProtectedWindowEffect`.

## Lock screen (PIN entry) UX

- Content vertically centered (removed bottom-weight spacer).
- Optional "Unlock with fingerprint" button on the PIN entry window itself
  (shown only when enabled + `BIOMETRIC_STRONG` available + session locked).
- Auto-submit with green (success → workspace opens) / red (failure →
  "Incorrect PIN", clears for retry) dot feedback; 700 ms pause for 6–7
  digit PINs, immediate at 8 digits.

## Biometric enable dialog fix

`BiometricPinConfirmDialog` was unusable: `PinPad` inside an `AlertDialog`
text slot was clipped. Replaced with a dedicated `Dialog` + `Surface`
(full width, scrollable, `imePadding`, `navigationBarsPadding`,
`statusBarsPadding`), 8-digit auto-submit plus Verify/Cancel for 6–7 digits.

## Cold-start navigation fix

Process death could restore a protected-route back stack; with a locked
session the guard surfaced the lock screen on relaunch. `MainActivity`
computes `coldProcessStart` (`savedInstanceState != null` &&
`!ShadowNetApplication.activityHasRun`); `ShadowNetNavHost` then navigates to
`CALCULATOR` with `popUpTo(0) inclusive`. Config changes (rotation) keep
normal state restoration because the process-scoped flag survives them.
Reopening the app now always lands on the calculator.

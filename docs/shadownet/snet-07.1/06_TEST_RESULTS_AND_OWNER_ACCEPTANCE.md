# SNET-07.1 — Report 06: Test Results and APK Owner Acceptance

## Automated verification (actual results)

| Check | Result |
|---|---|
| `./gradlew testDebugUnitTest` | PASS — all unit tests (incl. 29 evidence tests) |
| `./gradlew lintDebug` | PASS — 0 errors |
| `./gradlew assembleDebug` | PASS |
| `./gradlew assembleDebugAndroidTest` | PASS |
| `./gradlew connectedDebugAndroidTest` (TECNO BD4j, Android 11) | 37 tests: **34 PASS, 3 FAIL** — all 3 are the pre-existing `CalculatorAccessibilityTest` focus/key cases documented in SNET-07 report 05 (untouched calculator code; TECNO/HiOS-specific). Every SNET-07.1 suite passes. |

### New/updated instrumented tests

- `WorkspaceScreenTest` (rewritten, 5 tests): capture actions + manage rows
  presence/descriptions, direct-navigation callbacks for all four capture
  actions, lock + row callbacks, loading, error-retry.
- `ProtectedScreenTest` (new, 3 tests): title/back/lock rendering,
  ≥48 dp targets, pane title, workspace-root back → lock.
- `ContactsScreenTest`: delete-confirmation test made deterministic
  (`waitUntil` for the ViewModel coroutine).

### Bugs caught by the new tests during development

1. Capture action cards overlapped (emitted as `BoxWithConstraints`
   siblings) — fixed by wrapping in `Column`; verified by semantics bounds.
2. `ShadowTopBar` back/lock measured 40 dp — fixed to explicit 48 dp.

## APK

- Path: `app/build/outputs/apk/debug/app-debug.apk`
- Size: 23,784,522 bytes (~22.7 MiB)
- SHA-256: `5e45f3cce5924f5556922228acf12ddf12a32325953d32e78b8ea7f4e3b2b7c0`
- Commit: see git log on `main` (built from committed source).
- Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
  (update install preserves existing vault/journal/contacts data).

## Owner acceptance checklist (manual, on device)

1. Launch → calculator → enter PIN → workspace shows "Private space" with
   four large capture cards above the Manage list.
2. Tap **Take photo** → camera opens directly (permission prompt first
   time); capture → preview → retake/save; verify item appears in vault.
3. **Record video** → REC indicator + timer visible; stop → review → save.
4. **Record audio** → start/pause/resume/stop; playback preview; save.
5. **Import files** → SAF picker opens immediately; pick a file → vault.
6. **Evidence vault** row → vault with count matching home.
7. Back button on every sub-page returns; back on workspace returns to
   calculator **locked** (re-auth required).
8. Journal: new entry → type → back → "Discard changes?" appears.
9. Contacts/alerts/resources/privacy pages: consistent header, back works,
   bottom buttons reachable above keyboard (open a text field).
10. Rotate to landscape on workspace + an editor; nothing clipped.
11. Enable TalkBack: traverse workspace; cards/rows read as single
    buttons with full descriptions.
12. Large font (Settings → Display → Font size largest): pages reflow,
    nothing clipped, buttons still reachable.
13. Gesture vs 3-button navigation: bottom actions clear the nav bar.
14. Uninstall/reinstall is NOT required; do not clear app data (would wipe
    the vault).

## Known limitations

- 3 pre-existing calculator accessibility test failures on TECNO BD4j
  (focus assertions; unchanged code, documented since SNET-07).
- TalkBack/Switch Access live traversal, physical IME-open check and
  landscape capture framing await owner verification (items 10–13).
- No owner acceptance is claimed by this report.

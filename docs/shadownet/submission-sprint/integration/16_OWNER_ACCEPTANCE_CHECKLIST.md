# 16 — Owner Acceptance Checklist

Device-testing checklist for the owner. Items marked ✅ are verified by automated tests/source review; items marked ⬜ require the physical device.

## Functional

1. ⬜ Scientific calculator operation (all keys, history, scientific functions).
2. ⬜ Private-space entry from calculator ("Private space" action).
3. ⬜ PIN creation (6–8 digits) and confirmation; mismatch recovery.
4. ⬜ Authentication with correct PIN.
5. ⬜ Incorrect PIN → generic error; repeated failures → lockout countdown.
6. ⬜ Modern workspace appearance (dashboard, cards, status chips).
7. ⬜ Trusted-contact management (add/edit/delete, fictional contacts only).
8. ⬜ Alert setup: recipient selection, editable message, review screen.
9. ⬜ Simulated sending — confirm the "Simulated delivery completed — no real alert was sent." label appears.
10. ⬜ Alert status/history, retry of failed/queued, cancellation.
11. ⬜ Incident journal create/edit/detail/delete (fictional entries).
12. ⬜ Support resources show "Demo content" badges + disclaimer.
13. ⬜ Theme switching (System/Light/Dark) propagates to all screens immediately.
14. ⬜ Background locking: home button → return requires PIN; recents preview shows no private content (FLAG_SECURE).
15. ⬜ Explicit lock action on every protected screen returns to calculator.
16. ⬜ Encrypted-data persistence: force-stop + relaunch, data survives; private data absent from backups.
17. ⬜ Private-data deletion with fictional data → returns to calculator, PIN cleared, fresh setup works.
18. ⬜ Accessibility: TalkBack traversal, Switch Access, large fonts, PIN pad labels.
19. ⬜ Offline operation: airplane mode, full demo flow works.

## Verified without device (automated)

- ✅ 153 unit tests, 0 failures (auth, session, throttling, alert state machine, cancellation, queue lifecycle, journal CRUD + stale-write guards, deletion wipe + verification, theme persistence, calculator engine, workspace aggregation, resources content).
- ✅ lintDebug clean; assembleDebug + assembleDebugAndroidTest compile.
- ✅ APK manifest/permissions/dependency inspection (report 12).

## Known gaps for acceptance

- No device run yet: Keystore behavior, FLAG_SECURE recents, idle/background timers, TalkBack, font scaling, transitions — all pending item 14–19 above.
- `connectedDebugAndroidTest` unexecuted.

## SNET-07.2 additions (pending owner verification)

- ⬜ Optional fingerprint unlock: enable via Privacy → "Fingerprint unlock"
  (requires PIN + biometric prompt); verify unlock button on PIN entry,
  PIN fallback, and revocation after PIN change / fingerprint re-enrollment /
  private-data wipe.
- ⬜ PIN entry auto-submit: correct PIN → green dots → workspace opens;
  wrong PIN → red dots + "Incorrect PIN".
- ⬜ Reopen after accidental close always lands on the calculator, never the
  lock screen.
- ⬜ Workspace root back button locks session → calculator; toolbar and
  system back show identical discard confirmations (photo/video/audio/
  journal).

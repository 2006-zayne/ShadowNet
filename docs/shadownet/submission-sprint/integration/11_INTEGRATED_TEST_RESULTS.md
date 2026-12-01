# 11 — Integrated Test Results

Command (JBR 21, `JAVA_HOME=$HOME/.jdks/jbr-21.0.11`):

```
./gradlew clean testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

**Result: BUILD SUCCESSFUL** (77 tasks executed).

## Actual counts from result XML (not summed from agent reports)

- Unit tests: **153 tests — 0 failures, 0 errors, 0 skipped** across 21 test classes.
- `lintDebug`: passed.
- `assembleDebug`: produced `app-debug.apk`.
- `assembleDebugAndroidTest`: compiled instrumentation APK; **not executed — no device/emulator attached** (`adb devices -l` empty).

### Per-class breakdown

| Tests | Class |
|---|---|
| 4 | SpokenMathTest |
| 8 | SecureStorePendingAlertStoreTest |
| 5 | SimulatedAlertTransportTest |
| 11 | AlertWorkflowTest (+2 integration: cancelAllPending) |
| 5 | AlertConfirmViewModelTest |
| 5 | AlertSetupViewModelTest |
| 7 | AlertStatusViewModelTest |
| 7 | PinEntryViewModelTest |
| 5 | PinSetupViewModelTest |
| 15 | ExpressionParserTest |
| 17 | CalculatorViewModelTest |
| 10 | SecureStoreTrustedContactRepositoryTest |
| 3 | TrustedContactValidationTest |
| 5 | ContactEditorViewModelTest |
| 3 | ContactsViewModelTest |
| 13 | SecureStoreIncidentJournalRepositoryTest |
| 6 | JournalViewModelTest |
| 7 | SecureStoreAppDataControllerTest (+2 integration) |
| 5 | PrivacyViewModelTest |
| 4 | SupportResourcesTest |
| 8 | WorkspaceViewModelTest |

## Agent 05 count reconciliation

Agent 05 documentation claimed "24 new tests" while its inventory enumerated 33. Actual merged journal+privacy+resources unit tests: 13 + 6 + 7 + 5 + 4 = **35** (includes integration additions). The discrepancy came from inconsistent self-reporting; the XML-derived total above is authoritative.

## Integration regressions added by Agent 06

- `AlertWorkflowTest.cancelAllPendingCancelsCancellableLeavesTerminal`
- `AlertWorkflowTest.cancelAllPendingOnEmptyStoreIsNoOp`
- `SecureStoreAppDataControllerTest.freshWritesWorkAfterCompletedWipe`
- `SecureStoreAppDataControllerTest.cacheInvalidationHookRunsAfterWipe`

## Coverage vs. requested regression list

Covered by existing+new unit tests: protected-route logic (route constants/guard reviewed; nav itself needs device), alert cancellation vs late completion, duplicate dispatch, queue lifecycle, privacy deletion lifecycle, post-deletion writes, stale-write guards, theme persistence, PIN/auth flows, workspace live data.

Not executable without a device (documented, not suppressed): real FLAG_SECURE recents behavior, idle/background locking on lifecycle, Keystore hardware behavior, TalkBack traversal, navigation transition verification, `connectedDebugAndroidTest`.

## SNET-07.2 update (current)

Supersedes the counts above for the current tree. See
`docs/shadownet/snet-07.2/` for the full report set.

- `testDebugUnitTest`: PASS (adds `BiometricFeatureTest` revocation/stale-
  callback/key-invalidation coverage; `PinViewModelTest` extended for PIN
  auto-verify + green/red feedback).
- `lintDebug`: PASS.
- `assembleDebug` / `assembleDebugAndroidTest`: PASS.
- `connectedDebugAndroidTest` on TECNO BD4j (Android 11): the three
  previously-failing `CalculatorAccessibilityTest` focus cases now PASS
  (touch-mode focus gate resolved — see snet-07.2 report 04); full-suite
  result recorded in report 05/06.

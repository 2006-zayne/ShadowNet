# 17 — Per-Agent Acceptance Criteria

## Agent 02 — Authentication & calculator

Deliverables: calculator defect fixes (doc 04), `PinPad`, `PinSetupScreen/VM`,
`PinEntryScreen/VM`, `MainActivity` NavHost with `RequireSession` on all protected
routes, calculator→auth entry affordance, unit tests.

Acceptance:
- [ ] `./gradlew testDebugUnitTest` green incl. new auth/throttle/parser tests.
- [ ] `./gradlew assembleDebug` + `assembleDebugAndroidTest` green.
- [ ] PIN setup requires 6–8 digits, confirm must match; verifier persisted only
      via `PinCredentialStore` (no raw PIN anywhere).
- [ ] Wrong PIN → generic error + persisted exponential backoff (≥3 fails).
- [ ] Lock on background + 180 s idle; process death ⇒ LOCKED.
- [ ] Every protected route wrapped in `RequireSession`; deep/restored nav to a
      protected route while LOCKED redirects to AUTH.
- [ ] "Return to calculator" works from AUTH; "Lock" works from protected screens.
- [ ] No universal credential/bypass/demo trigger anywhere (grep + APK scan).
- [ ] Calculator defects CALC-01..07 resolved or explicitly deferred w/ reason.
- [ ] Report at `docs/shadownet/submission-sprint/agent02/`.

## Agent 03 — Workspace & visual

Deliverables: `WorkspaceScreen`/`WorkspaceViewModel` dashboard per doc 07.5,
`ShadowStatusChip` + `ShadowTopBar` shared components, workspace semantics tests.

Acceptance:
- [ ] Dashboard renders counts/rows from real repositories (via injected VMs or
      shared state providers agreed with Agent 06 — document choice).
- [ ] All rows navigate to the frozen routes; loading/empty/error states present.
- [ ] New shared components in `core/designsystem/components/` follow doc 06
      conventions (48 dp, semantics, theme colors).
- [ ] `ShadowNetTheme` + `ProtectedWindowEffect` applied at screen root.
- [ ] paneTitle + content descriptions; TalkBack traversal logical.
- [ ] Unit/UI-state tests; report at `docs/shadownet/submission-sprint/agent03/`.

## Agent 04 — Trusted contacts & alerts

Deliverables: `TrustedContactRepository` impl (SecureStore JSON), contacts
screens/VMs, `SimulatedAlertTransport`, `PendingAlertStore` impl, alert workflow
VM + 3 screens, tests.

Acceptance:
- [ ] Contact CRUD works; validation per `TrustedContact.validate`; delete confirms.
- [ ] Contacts persisted encrypted (SecureStore); survive process death.
- [ ] Alert flow: setup→confirm→status with honest simulated labeling at every
      step; cancel before dispatch works; failure path shows FAILED + retry.
- [ ] `AlertTransport.isSimulation == true`; zero network/SMS I/O (verify no
      INTERNET permission added; code review).
- [ ] State machine matches frozen `AlertState`; QUEUED records never auto-send.
- [ ] Tests for validation, state transitions, store round-trip; report dir
      `agent04/`.

## Agent 05 — Journal, resources, privacy

Deliverables: `IncidentJournalRepository` impl (SecureStore), journal screens/VMs
(list/detail/editor), `SupportResourceRepository` impl (demo-labeled content) +
screen, `AppDataController` impl + privacy screen, tests.

Acceptance:
- [ ] Journal CRUD + date/time + validation; encrypted persistence; delete works.
- [ ] Resources screen shows only verified-or-demo-labeled entries + disclaimer.
- [ ] Privacy screen: theme selector works; "Delete all private data" really
      deletes (contacts, alerts, journal, PIN, throttle, secureStore) and locks.
- [ ] No plaintext sensitive data anywhere (grep prefs/logs).
- [ ] Tests for repo round-trip, validation, deletion; report dir `agent05/`.

## Agent 06 — Integration

- [ ] Semantic merge of all branches; resolve shared-file requests.
- [ ] `./gradlew clean testDebugUnitTest lintDebug assembleDebug
      assembleDebugAndroidTest` all green on merged main-candidate.
- [ ] APK audit: permissions (no new dangerous), no secrets/credentials/demo
      strings, `allowBackup=false` intact, package unchanged.
- [ ] Install on owner's device via `deploy_to_device.sh`/`adb install` **only
      when a device is authorized**; otherwise document BLOCKED.
- [ ] Submission docs: architecture overview, feature checklist, test results,
      known limitations, privacy/safety statement, demo script (fictional data),
      exact commit SHA + APK SHA-256. Report dir `agent06/` or `integration/`.

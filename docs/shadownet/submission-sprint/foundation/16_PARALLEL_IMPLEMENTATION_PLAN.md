# 16 — Parallel Implementation Plan

Branch strategy: all agents branch from foundation commit `60ec27a`+
foundation-contract commit (see git log — the commit adding `core/security`,
`core/navigation`, designsystem components and feature contracts). Suggested
branches: `feat/agent02-auth-calculator`, `feat/agent03-workspace`,
`feat/agent04-contacts-alerts`, `feat/agent05-journal-privacy`.

## Dependency graph

```
Foundation (done)
   └── Agent 02 (auth + nav + calculator)   ← HARD PREREQUISITE for end-to-end demo
         ├── Agent 03 (workspace UI)        ← needs routes; can build screens in parallel w/ stub nav args
         ├── Agent 04 (contacts + alerts)   ← independent; repos are self-contained
         └── Agent 05 (journal + privacy)   ← independent; repos are self-contained
                     └── Agent 06 (integration) ← after 02–05 merge-ready
```

Agents 03/04/05 can implement screens+repos against the frozen contracts without
Agent 02's NavHost (they can't navigate until integration, but all UI/state/logic
is testable via unit tests + compile). Agent 02 is on the critical path.

## Serialization rules

- Gradle: one build at a time across the machine (`JAVA_HOME=jbr-21`).
- Git: agents commit to their own branches; no pushes to `main`; no force-push.
- Shared files: per doc 15 — foundation-owned files change only via Agent 06.

## Suggested order

1. **Agent 02** (longest pole): calculator fixes → PinPad/setup/auth VMs+screens →
   NavHost + RequireSession wiring + calculator entry affordance → unit tests.
2. **Agents 03/04/05 in parallel** (after 02's contracts are stable — they already
   are): screens, repos, VMs, tests.
3. **Agent 06**: merge branches semantically, resolve shared-file requests,
   `./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`,
   APK verify (permissions, no secrets, no demo strings), device install if
   available, submission docs.

## Per-agent summaries (details in doc 17)

- **02**: calculator defects (doc 04) + PIN onboarding/auth/session + NavHost.
- **03**: workspace dashboard + `ShadowStatusChip`/`ShadowTopBar` shared
  components + workspace accessibility.
- **04**: TrustedContactRepository impl, alert models workflow, SimulatedAlertTransport,
  PendingAlertStore impl, 5 screens.
- **05**: IncidentJournalRepository impl, SupportResourceRepository impl,
  AppDataController impl, 4 screens.
- **06**: integration + APK + install + submission package.

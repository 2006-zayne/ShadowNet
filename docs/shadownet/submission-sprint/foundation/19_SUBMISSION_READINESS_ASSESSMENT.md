# 19 — Submission Readiness Assessment

Deadline: 2026-11-30. Assessment as of foundation completion.

## Feature classification

| Feature | Status |
|---|---|
| Scientific calculator (working) | **Already implemented** (defects CALC-01..07 → Agent 02) |
| Calculator accessibility foundation | Implemented; device verification **Blocked** |
| Build/CI/backup lockdown | Implemented |
| PIN policy + crypto + session primitives | Implemented (foundation contracts) |
| PIN setup/confirm/auth UI + NavHost | **Implementation required** (Agent 02) |
| Protected navigation + session gating | Implementation required (Agent 02) |
| Workspace dashboard | Implementation required (Agent 03) |
| Trusted contacts CRUD | Implementation required (Agent 04) |
| Alert workflow + simulated transport + queue | Implementation required (Agent 04) |
| Incident journal + encrypted storage | Implementation required (Agent 05) |
| Support resources (demo-labeled) | Implementation required (Agent 05) |
| Privacy settings + data deletion | Implementation required (Agent 05) |
| Device install + on-device verification | **Blocked** (no device attached) |
| Live alert delivery / Firebase | **Deferred** (out of scope, owner-gated) |
| Duress/decoy, biometric, location, evidence | **Deferred** |
| Release signing / Play Store | **Not required** for debug submission |

## Minimum coherent demo workflow

Calculator → (private-space affordance) → PIN setup (first run) → PIN entry →
workspace → trusted contacts → alert setup → confirm (simulated) → delivery
status ("Simulated delivery completed — no real alert was sent") → incident
journal → lock → return to calculator.

Every step is now fully specified; no architectural ambiguity remains.

## Critical path & risks

1. **Agent 02 is the critical path** — auth + NavHost gate everything else
   end-to-end. Agents 03–05 can proceed in parallel on contracts.
2. **No device** — APK will build but cannot be installed/verified; submission
   must note this or owner connects a device before Agent 06.
3. **JDK 27 vs Gradle** — mitigated by documented `JAVA_HOME`; risk = an agent
   forgetting it. Mitigation: every command in docs includes it.
4. **Scope vs deadline** — the slice above is achievable if agents stay within
   contracts; feature creep (WorkManager, live transport, biometrics) is the
   main schedule risk and is explicitly deferred.

## Missing tools/dependencies that could block the APK

- None known: all needed deps (`navigation-compose`, `lifecycle-process`) are
  added and resolve. If network-restricted, Gradle cache already has them after
  the foundation build.
- `local.properties`/`ANDROID_HOME` needed on any new machine — document in
  handoff.

## Bottom line

**Submission-ready contingent on Agents 02–05 completing their contracted
slices and Agent 06 integrating.** The foundation removes all architectural
unknowns; remaining work is implementation, not investigation. The single hard
external blocker is device availability for install/verification.

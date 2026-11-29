# 03 — Implemented and Missing Features

## Implemented (verified)

| Feature | Status | Evidence |
|---|---|---|
| Scientific calculator engine | Implemented | `feature/calculator/domain/ExpressionParser.kt`; 11 unit tests |
| Calculator UI (Casio-style) | Implemented | `CalculatorScreen` + 4 components; light/dark |
| Calculation history (20 items) | Implemented, plaintext | `CalculatorHistoryRepository` (SharedPreferences JSON) |
| Theme preference (system/light/dark) | Implemented | `ThemePreferenceManager`, `AppearanceSettingsDialog` |
| Accessibility foundation | Implemented, unverified on device | `AccessibleCalculatorKey`, `SpokenMath`, semantics tests |
| Build reproducibility | Implemented | wrapper 8.13 + checksum; CI workflow |
| Backup/data-extraction lockdown | Implemented | manifest + `data_extraction_rules.xml` |
| Demo-trigger removal | Implemented | WP1 report; APK string scan |
| PIN policy + crypto primitives | **Foundation contracts only** | `core/security/*` compile; no UI |
| Navigation routes + session guard | **Foundation contracts only** | `core/navigation/*` compile; no NavHost yet |
| Design system tokens/components | **Foundation contracts only** | `core/designsystem/*` compile; unused by features yet |
| Feature models/repos/interfaces | **Contracts only** | `feature/{auth,contacts,alerts,journal,resources,privacy,workspace}` |

## Missing (implementation required)

| Feature | Owner | Contract refs |
|---|---|---|
| PIN setup + confirm screens/ViewModels | Agent 02 | doc 08 |
| PIN entry/auth screen + throttling UX | Agent 02 | doc 08 |
| NavHost, route wiring, session-gated navigation | Agent 02 | doc 09 |
| Calculator entry point to auth flow | Agent 02 | doc 09 |
| Workspace dashboard | Agent 03 | doc 07 |
| Shared-component adoption/polish | Agent 03 | doc 06 |
| Trusted contacts CRUD (repo impl + UI) | Agent 04 | doc 10 |
| Alert setup/confirm/status + simulated transport + queue | Agent 04 | doc 10 |
| Incident journal CRUD + encrypted repo | Agent 05 | doc 11 |
| Support resources screen | Agent 05 | doc 07/11 |
| Privacy settings + data deletion | Agent 05 | doc 11/13 |
| Calculator defect fixes | Agent 02 | doc 04 |
| Integration, regression, APK, install | Agent 06 | doc 16/17/18 |

## Blocked

- On-device verification of everything (no device attached).
- GitHub CI run for new branches (requires push; CI runs on push/PR).

## Optional / deferred

- WorkManager-backed queue draining (deferred; see doc 10).
- Live alert transport (Firebase/SMS) — future, owner-approved only.
- Location, evidence capture, duress/decoy, biometric unlock — out of scope.
- Application-ID/package rename — owner decision, deferred.
- Release signing — not required for debug submission.

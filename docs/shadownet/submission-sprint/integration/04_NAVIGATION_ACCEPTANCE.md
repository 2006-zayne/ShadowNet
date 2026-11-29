# 04 — Navigation Acceptance

Single `NavHost` in `MainActivity` (`ShadowNetNavHost`). Start destination: `calculator`.

## Route table (frozen contract + one documented extension)

| Route | Guarded | Destination |
|---|---|---|
| `calculator` | no | `CalculatorScreen` |
| `pin_setup` | no | `PinSetupScreen` (create→confirm step machine) |
| `pin_confirm` | no | resolves to `PinSetupScreen` (step handled internally) |
| `auth` | no | `PinEntryScreen` |
| `workspace` | yes | `WorkspaceScreen` |
| `contacts` | yes | `ContactsScreen` |
| `contacts/edit?contactId=` | yes | `ContactEditorScreen` |
| `alert_setup` | yes | `AlertSetupScreen` |
| `alert_confirm?alertId=` | yes | `AlertConfirmScreen` |
| `alert_status?alertId=` | yes | `AlertStatusScreen` |
| `journal` | yes | `JournalScreen` |
| `journal/detail?entryId=` | yes | `JournalDetailScreen` |
| `journal/editor?entryId=` | yes | `EntryEditorScreen` — **extension**: Agent 05 supplied no dedicated editor route; added as minimal contract extension (`ShadowNetRoutes.JOURNAL_EDITOR`, optional `entryId` arg, `null` = create) |
| `resources` | yes | `ResourcesScreen` |
| `privacy` | yes | `PrivacyScreen` |

Nav args carry only opaque IDs (`contactId`, `alertId`, `entryId`) — no sensitive content.

## Guard behavior

- `GuardedDestination` wraps every protected route in `RequireSession`; while LOCKED it navigates to `auth` with `launchSingleTop`, and the guard skips redirect when calculator/auth/pin routes are on top (no loops).
- Post-auth resume compares `previousBackStackEntry.destination.route.substringBefore('?')` against `PROTECTED_ROUTES`, so query-pattern routes (`contacts/edit?contactId={contactId}`) resume correctly; fresh entries land on `workspace`.
- `TemporaryProtectedPlaceholder`/`guardedPlaceholder` fully removed — no placeholders, inert buttons or unreachable screens remain.

## Verified flows (source + unit tests)

- Back: `popBackStack()` on all secondary screens; contact editor returns to contacts; journal detail delete pops to journal; editor save/cancel pops back preserving list state.
- Lock: every protected screen exposes a lock affordance → `lockAndReturnToCalculator` (navigate to calculator popping all, then `sessionManager.lock()`).
- Alert drafts: `AlertSetupViewModel` persists draft via `PendingAlertStore`; confirm receives `alertId`; dispatch navigates to status with `popUpTo(ALERT_SETUP)`.
- Deletion: `onPrivateDataWiped`/`onDeletedAllPrivateData` → `navigateToCalculatorOnMain` (main-thread hop from app scope).

## Not device-verified

Physical back-stack and transition behavior on device is untested (no device attached); logic reviewed and compiled.

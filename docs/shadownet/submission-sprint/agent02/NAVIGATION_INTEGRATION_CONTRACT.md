# Agent 02 — Navigation Integration Contract

Single NavHost in `app/MainActivity.kt`. All routes from frozen `ShadowNetRoutes`.
Publish early; Agent 06 performs final registration.

## Route table

| Route constant | Value | Guard | Current content |
|---|---|---|---|
| `CALCULATOR` | `calculator` | none (start destination) | `CalculatorScreen` |
| `PIN_SETUP` | `pin_setup` | none | `PinSetupScreen` (CREATE step) |
| `PIN_CONFIRM` | `pin_confirm` | none | `PinSetupScreen` (same VM; step machine owns CONFIRM) |
| `AUTH` | `auth` | none | `PinEntryScreen` |
| `WORKSPACE` | `workspace` | `RequireSession` + `ProtectedWindowEffect` | **placeholder** |
| `CONTACTS` | `contacts` | guarded | **placeholder** |
| `CONTACT_EDIT` | `contacts/edit` | guarded, arg `contactId: String?` | **placeholder** |
| `ALERT_SETUP` | `alert_setup` | guarded | **placeholder** |
| `ALERT_CONFIRM` | `alert_confirm` | guarded | **placeholder** |
| `ALERT_STATUS` | `alert_status` | guarded, arg `alertId: String?` | **placeholder** |
| `JOURNAL` | `journal` | guarded | **placeholder** |
| `JOURNAL_DETAIL` | `journal/detail` | guarded, arg `entryId: String?` | **placeholder** |
| `RESOURCES` | `resources` | guarded | **placeholder** |
| `PRIVACY` | `privacy` | guarded | **placeholder** |

Optional nav args are declared `nullable = true, defaultValue = null` using `NavArgs` keys
(`contactId`, `entryId`, `alertId`).

## Destination callback signatures (for Agent 03–05 screens)

Every protected screen receives a **lock callback** and navigation callbacks.
Recommended signature pattern (match when integrating):

```kotlin
// Lock: leave protected area and lock the session (always available in-app).
val onLock: () -> Unit = { lockAndReturnToCalculator(navController, dependencies) }

// Return to calculator without locking (e.g. back affordance to public surface):
val onReturnToCalculator: () -> Unit = { returnToCalculator(navController) }
```

Screens that navigate deeper must use `navController.navigate(ShadowNetRoutes.X)`;
edit/detail routes take their `NavArgs` key as a String nav argument.

## Guard semantics (already enforced)

- `RequireSession(sessionState, onRequireAuth)` wraps every protected destination.
  LOCKED → `onRequireAuth` navigates to `AUTH` (singleTop); nothing sensitive composes.
- `ProtectedWindowEffect()` (FLAG_SECURE) applied inside the guard for every protected route.
- After successful auth: if the interrupted destination is still on the back stack
  (`previousBackStackEntry` ∈ protected routes) the guard pops back to it; otherwise
  navigation lands on `WORKSPACE` with `popUpTo(CALCULATOR)`.
- Public calculator lock-icon routing: `pinCredentialStore.isEnrolled` → `AUTH`,
  else `PIN_SETUP`.

## What Agent 06 must do

1. Replace each `guardedPlaceholder(...)` block in `ShadowNetNavHost` with the real
   feature `composable(...)` destination from Agents 03–05, keeping
   `RequireSession` + `ProtectedWindowEffect` + the same nav-arg declarations.
2. Delete `TemporaryProtectedPlaceholder` and the `guardedPlaceholder` helper once
   all routes are real.
3. Wire each screen's lock affordance to `lockAndReturnToCalculator` semantics
   (navigate to `CALCULATOR` with `popUpTo(CALCULATOR) { inclusive = true }`, then
   `dependencies.sessionManager.lock()`).
4. Keep `MainActivity.onUserInteraction()` — it is the idle-lock heartbeat.

## Rules for feature agents

- Do **not** add routes, modify `ShadowNetRoutes`, or create a second NavHost.
- Do **not** read session state to gate content yourself; rely on `RequireSession`.
- Do **not** pass PINs, verifiers or protected payloads through nav arguments.
- ViewModels for protected features should source `LocalAppDependencies.current`
  (e.g. `secureStore`) inside their destination composable.

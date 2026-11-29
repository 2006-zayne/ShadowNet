# ShadowNet Architecture (WP1)

Status: **implemented foundation for review**. This document describes the repository as it
exists after WP1, plus explicitly marked future boundaries. It does not describe emergency
features as available.

## 1. Current architecture

The application is a single Gradle module (`:app`) with logical package boundaries. Keeping one
module avoids speculative module plumbing while still preventing the calculator from depending on
future protected features.

```text
com.shadownet.calculator
├── app
│   ├── MainActivity.kt                 # Android host; edge-to-edge Compose entry point
│   └── CalculatorViewModelFactory.kt   # host-level dependency construction
├── core
│   ├── accessibility
│   │   └── AccessibleCalculatorKey.kt  # reusable native Compose key semantics
│   └── designsystem
│       └── theme                       # Casio palette, typography, ThemeMode preference
└── feature
    └── calculator
        ├── domain
        │   ├── ExpressionParser.kt     # pure Kotlin math engine + AngleUnit/EvaluationResult
        │   └── CalculationHistoryItem.kt
        ├── data
        │   └── CalculatorHistoryRepository.kt
        └── presentation
            ├── CalculatorUiState.kt
            ├── CalculatorViewModel.kt
            ├── CalculatorScreen.kt
            └── components            # display, keypad, history overlay, appearance dialog
```

Resource and test layout:

- `app/src/main/res/` contains launcher assets, theme resources and the backup exclusion rules.
- `app/src/test/` contains JVM tests (expression engine and ViewModel regressions).
- `app/src/androidTest/` contains Compose instrumentation tests (semantics and calculator flow).
- `docs/shadownet/` contains the audit, architecture, security and implementation records.

### Deviations from the proposed package direction

The WP1 prompt suggested `core/security` and `core/testing`. They are intentionally **not
created** yet:

- Empty placeholder packages were prohibited, and no production security control exists in WP1.
- Test tags and semantics assertions currently live with the code/tests that use them; a dedicated
  `core/testing` package would be speculative until shared test utilities are needed.

Future protected work should add `core/security` and a `feature/protection` boundary rather than
placing security state inside the calculator feature. This is a documented deviation, not an
implemented protected destination.

## 2. Feature boundaries and dependency direction

Allowed direction:

```text
app  ───────────────►  feature/calculator/presentation
 │                              │
 │                              ├──► feature/calculator/domain
 │                              ├──► feature/calculator/data ──► domain
 │                              ├──► core/accessibility
 │                              └──► core/designsystem
 └────────────────────────────────────────────────────────────────► Android framework
```

Rules currently enforced by package structure and imports:

1. `feature/calculator/domain` has no Android UI or storage dependency. `ExpressionParser` remains
   a pure Kotlin object and is independently unit-tested.
2. `feature/calculator/data` depends on `domain` models and Android `SharedPreferences` only.
3. `feature/calculator/presentation` depends on `domain`, the repository interface and shared
   design/accessibility packages. It does not construct Android storage itself.
4. `app` constructs the repository and ViewModel factory. This keeps Android lifecycle wiring out
   of the ViewModel and makes the ViewModel testable on the JVM.
5. `core/accessibility` and `core/designsystem` do not depend on calculator-specific state.
6. There is no dependency from calculator code to a future protection or alerting feature, so no
   protected route can be opened from the calculator in WP1.

## 3. Calculator state flow

```text
Keypad / display control
        │  callback (digit, operator, function, equals, ...)
        ▼
CalculatorViewModel
        │  _uiState.update { ... }          (StateFlow)
        ├── updatePreview() -> ExpressionParser.evaluate(...)
        ├── onEqualsClick() -> ExpressionParser.evaluate(...)
        │       └── CalculatorHistoryRepository.saveHistory(...)
        ▼
StateFlow<CalculatorUiState>
        │  collectAsState()
        ▼
CalculatorScreen -> DisplaySection / KeypadSection / HistoryOverlay
```

`CalculatorUiState` contains only calculator presentation state: expression, preview, angle unit,
error, history, scientific-mode flag and SHIFT/ALPHA modifiers. It deliberately contains no
authentication, interception, protected-session or emergency state.

History is capped at 20 items in the ViewModel. The repository is an interface with a
`SharedPreferences` implementation for this prototype. The calculator history is **plaintext**.

## 4. Application lifecycle

1. Android launches `app.MainActivity` (the only exported component).
2. `MainActivity` enables edge-to-edge rendering and creates `CalculatorViewModel` via
   `CalculatorViewModelFactory`.
3. The factory constructs `SharedPreferencesCalculatorHistoryRepository` with the application
   context.
4. The ViewModel loads history synchronously, exposes `StateFlow<CalculatorUiState>`, and is
   retained across configuration changes.
5. `CalculatorScreen` collects state and renders the calculator. Theme mode is persisted by
   `ThemePreferenceManager`; theme selection is applied through `CalculatorTheme`.
6. Pressing Home/back follows normal Android background/destruction behavior. No protected-session
   lifecycle exists in WP1; there is no sensitive screen to clear and no `FLAG_SECURE` policy yet.

Known lifecycle gap: the expression buffer is not saved with `SavedStateHandle`, so process death
can discard an in-progress calculation. This is acceptable for WP1 and noted as technical debt.

## 5. Accessibility architecture

`core/accessibility/AccessibleCalculatorKey` is the shared foundation:

- native Compose `clickable` with `Role.Button`, not a custom accessibility service or overlay;
- explicit accessible name and optional state description;
- one focusable clickable node with a native accessibility click action;
- `minimumInteractiveComponentSize()` for a 48 dp target;
- text uses `sp`, so system font scaling applies;
- no required voice input, multi-finger gesture or long press.

Representative controls use the component: equals, digits, operators, AC, DEL and the SHIFT/ALPHA
modifiers. SHIFT and ALPHA expose `"On"`/`"Off"` state descriptions. The angle control exposes
`"Degrees"`/`"Radians"`. Test tags support Compose semantics tests without changing the accessible
labels.

WP1 is **not** a full accessibility audit. The full keypad labels, responsive layout, large-font
behavior, contrast review, screen-reader flow and device verification belong to WP2. See the
implementation report for current results.

## 6. Future protected-feature integration (design only)

When a protection work package is approved, the following boundaries are proposed:

- `core/security`: credential verification contracts, Keystore-backed key handling, attempt
  policy and protected-session primitives.
- `feature/protection`: onboarding, silent activation result handling, protected destination and
  safe lifecycle policy.
- The host (`app`) owns the session/activation coordinator. The calculator remains a calculator and
  must not render authentication, interception or duress state.
- Activation must be asynchronous and result-bearing (success, cancelled, rate-limited, error,
  duress), not a boolean hidden in calculator state.
- No protected screen may be navigated to before a successful, explicit session gate. This is not
  implemented in WP1.

## 7. Backend integration boundaries (not implemented)

No backend provider has been selected or approved. No network permission, client, endpoint,
Firebase configuration, SMS integration or alert queue exists in this build.

A future design should define provider-agnostic interfaces before selecting infrastructure, for
example:

- `AlertGateway` for submission and cancellation;
- `ResponderDirectory` for trusted-responder metadata;
- `DeliveryStatusSource` for delivery/acknowledgement status.

Those names are boundary proposals, not production APIs. Security requirements for authentication,
transport, idempotency, replay protection, data minimization and retention are recorded in
`docs/shadownet/security/SECURITY_ARCHITECTURE.md`. Selecting a backend requires explicit owner
approval and a separate threat-model review.

## 8. Known technical debt

1. The calculator key map still contains miswired/decorative keys and some shift functions produce
   invalid expressions (`SHIFT` + `log`/`ln`). These are WP2 items and were intentionally not
   rewritten in WP1.
2. The display and keypad use a fixed-height layout; large font scaling and small screens need
   responsive remediation in WP2.
3. Scientific mode is still a dead flag; MODE and DEG/RAD both currently toggle the angle unit.
4. Calculator history is plaintext. It must never hold survivor evidence or emergency records.
5. No screenshot/recents policy exists for a protected session, because no protected session
   exists. Ordinary calculator screenshots remain enabled.
6. No saved-state restoration for the expression buffer.
7. Full TalkBack/Switch Access/keyboard verification and WCAG contrast audit are incomplete.
8. No release signing, release CI, backend, authentication or emergency capability is present.

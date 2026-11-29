# Agent 02 — Calculator Regression Report (CALC-01 … CALC-08)

Baseline defects from `foundation/04_CALCULATOR_READINESS.md`. All resolved in
`feature/calculator/**` without changing the Casio visual design.

| ID | Disposition | Implementation |
|---|---|---|
| CALC-01 | Fixed | SHIFT+`log` now inserts bare `10^` (power operator, no parens) → `10^2 = 100`. SHIFT+`ln` removed (ln is not an inverse pair); new `eˣ` key inserts parser function `exp(` → `exp(0) = 1`. No SHIFT logarithmic key can produce unbalanced parentheses. |
| CALC-02 | Fixed | Dead `isScientificMode` state and misleading "NORM-11"/"Scientific mode" status removed from `CalculatorUiState`/`DisplaySection`. Status row now reports only real state: SHIFT indicator, `MATH`, `DEG`/`RAD`. |
| CALC-03 | Fixed | `onFunctionClick`, `toggleAlpha`, `isAlphaActive` and the disabled ALPHA key deleted from ViewModel, UiState and keypad. No dead modifier paths remain. |
| CALC-04 | Fixed | Duplicate keys eliminated without disturbing geometry: the duplicated inverse row (`sin⁻¹ cos⁻¹ tan⁻¹ x³ 10ˣ`) was replaced by unique `sec csc cot sinh cosh tanh` keys; duplicate `∛`/`π`/`e` occurrences removed — each function/constant appears exactly once. Parser gained `exp sec csc cot sinh cosh tanh`. |
| CALC-05 | Verified + tested | `x⁻¹` inserts `^-1`; tokenizer treats `-` after `^` as unary minus → `2^-1 = 0.5`, `2^−1` (Unicode minus, sanitized) = `0.5`, `2^3 = 8`. Regression tests added. |
| CALC-06 | Fixed | `CalculatorViewModel` takes `SavedStateHandle` (supplied by `CalculatorViewModelFactory` via `CreationExtras`); expression, SHIFT and angle unit persist across process death. Verified by unit test using a shared handle across two VM instances. |
| CALC-07 | Fixed | History ids are `max(existing)+1` seeded by wall clock on first entry — monotonic, collision-free for rapid successive evaluations and across ViewModel recreation. Unit tests cover both. |
| CALC-08 | Documented | Postfix `%`/`!` ordering and `(-3)!` domain errors are parser-defined behavior; covered by existing parser tests. |

## Preserved

- Casio appearance, LCD styling, keypad geometry (rows keep 48–56 dp heights; sci rows scroll vertically on small screens).
- Calculation history (cap 20, plaintext SharedPreferences — documented out-of-scope), theme dialog, spoken expressions, live-region announcements.
- No PIN/auth logic inside calculator code; private-space entry is a navigation callback owned by `MainActivity`.

## Test evidence

- `ExpressionParserTest`: +4 regression tests (`10^2`, `exp(0)`, reciprocal-trig/hyperbolic set, `^-1`/`^−1`/`^3`).
- `CalculatorViewModelTest`: rewritten for removed APIs; +5 tests (SavedStateHandle restore ×2, unique history ids ×2, new functions, dead-state absence).
- `CalculatorKeyMappingTest` / `CalculatorAccessibilityTest` (androidTest): updated for SHIFT+log, `eˣ`, ALPHA removal, status string. **Compiled, not executed** (no device).

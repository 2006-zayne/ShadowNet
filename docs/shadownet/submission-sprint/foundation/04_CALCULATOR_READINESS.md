# 04 — Calculator Readiness

Audit of `feature/calculator/**` against the current source (post-WP2, post-refactor).

## Verified working

- Expression engine: shunting-yard, `+ - * / ^`, unary minus, `%`, `!`, functions
  `sin cos tan asin acos atan log ln sqrt cbrt abs`, constants `π`/`e`, implicit
  multiplication, DEG/RAD, domain/divide-by-zero errors. 11 unit tests pass.
- Keypad: every visible key is wired or explicitly disabled; equals uses native
  clickable; SHIFT produces working inverses for sin/cos/tan/√/x²/x⁻¹/log/ln;
  `%`/`!`/DEG-RAD functional; `verticalScroll` prevents clipping on small screens.
- Accessibility: names/state descriptions on all keys; live-region result/error;
  spoken expressions; pane titles; history overlay focus.
- History: capped at 20, plaintext SharedPreferences (documented limitation).
- Theme: system/light/dark dialog; Casio palette preserved.

## Defects requiring correction (Agent 02)

| ID | Severity | Defect | Location / evidence |
|---|---|---|---|
| CALC-01 | MEDIUM | SHIFT+`log` inserts `10^(` and SHIFT+`ln` inserts `e^(` — both yield unbalanced-paren parse errors. `10^`/`e^` are not valid function tokens either. | `KeypadSection.kt` rows "Logarithms…"; `ExpressionParser` has no `10^`/`e^` function |
| CALC-02 | LOW | `isScientificMode` is dead state: always true, nothing toggles it, status text shows "NORM-11"/"STD" misleadingly. Either implement MODE toggle or remove the flag/status. | `CalculatorUiState.isScientificMode`, `DisplaySection` status |
| CALC-03 | LOW | `onFunctionClick`, `toggleAlpha`, ALPHA state remain in ViewModel/UI state but are unused by the keypad (dead code paths; ALPHA key disabled). Remove or wire deliberately. | `CalculatorViewModel`, `KeypadSection` ALPHA key |
| CALC-04 | LOW | Duplicate function keys: `sin⁻¹ cos⁻¹ tan⁻¹ x³ 10ˣ` appear twice (rows 3 and 5) and `∛` appears twice (rows 2,4) plus `cbrt` via SHIFT+√. Harmless but redundant; tidy while preserving layout. | `KeypadSection.kt` |
| CALC-05 | LOW | `x⁻¹` inserts `^-1` — relies on parser unary handling of `^-1`; verify `2^-1` and `2^−1` evaluate; edge cases like `^-1` alone. | `ExpressionParser` / manual check |
| CALC-06 | MEDIUM | Expression buffer lost on process death; no `SavedStateHandle`. | `CalculatorViewModel` |
| CALC-07 | LOW | History `id = System.currentTimeMillis()` can collide for rapid entries; `onHistoryItemSelect` uses `items(key={it.id})`. | `CalculationHistoryItem`, `CalculatorViewModel` |
| CALC-08 | INFO | `%` and `!` are postfix; `5!%` ordering and `(-3)!` produce domain errors — acceptable, but document expected behavior in tests. | `ExpressionParser` |

## Preserved intentionally

- Casio visual design, color tokens, key shapes, LCD styling.
- Plaintext calculator history (explicitly out of protected-store scope).
- No reintroduction of PIN/demo auth inside calculator code — activation/auth
  lives in the host layer (see docs 08/09).

## Specification for Agent 02 (calculator slice)

1. Fix CALC-01: choose one — (a) remove SHIFT variants for log/ln and show `log`/`ln`
   only, or (b) implement real `10^x`/`e^x` as parser functions `pow10`/`exp`. Prefer
   (a) for minimal risk; if (b), add parser functions + unit tests.
2. Resolve CALC-02: implement a MODE toggle or delete `isScientificMode` and its
   status text. Do not leave a dead flag.
3. Remove or justify dead ALPHA/onFunctionClick paths (CALC-03).
4. Optionally dedupe keys (CALC-04) without changing row geometry.
5. Add `SavedStateHandle` for `expression`/modifiers (CALC-06) — small, contained.
6. Ensure `testDebugUnitTest` + `assembleDebugAndroidTest` stay green; add unit tests
   for any parser change.
7. Do NOT redesign appearance; do NOT touch theme tokens owned by foundation.

# Agent 03 — UI Component Contracts

Baseline: `feat/shadownet-submission-foundation` @ `7891d6c`.
Branch: `feat/agent03-workspace` (isolated worktree).

These two components are **published for Agents 02, 04 and 05**. They live in
`core/designsystem/components/` per the ownership matrix (Agent 03 owns them once
merged). Signatures are frozen unless a documented integration request is filed.

## `ShadowTopBar`

File: `app/src/main/java/com/shadownet/calculator/core/designsystem/components/ShadowTopBar.kt`

```kotlin
@Composable
fun ShadowTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onLock: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
)
```

| Parameter | Contract |
|---|---|
| `title` | Rendered `titleLarge`/semi-bold, max 1 line, ellipsized. Also set as `paneTitle` semantics — every screen using this bar gets its pane title automatically. |
| `onBack` | When non-null, renders a leading `IconButton` (48 dp) with `Icons.AutoMirrored.Filled.ArrowBack`, contentDescription `"Back"`. Pass `null` on hub/root destinations (e.g. WORKSPACE) that have no back destination. |
| `onLock` | When non-null, renders a trailing `IconButton` (48 dp) with `Icons.Filled.Lock`, contentDescription `"Lock private space"`. Host wires this to `SessionManager.lock()` plus whatever navigation the auth contract requires. Pass `null` on the auth/PIN screens themselves. |
| `actions` | Optional trailing `RowScope` slot placed **before** the lock action, so lock is always the last control in traversal order. |

- Built on `TopAppBar` (Material3); consumes `TopAppBarDefaults.windowInsets`
  (status bar). Intended for `Scaffold(topBar = { ... })`.
- Colors come only from `MaterialTheme.colorScheme` — works in both
  `CalculatorTheme` and `ShadowNetTheme`, light and dark.
- Accessibility: title is the pane title; both icon buttons have content
  descriptions and native `IconButton` click semantics (Role.Button,
  ≥48 dp targets).

## `ShadowStatusChip`

File: `app/src/main/java/com/shadownet/calculator/core/designsystem/components/ShadowStatusChip.kt`

```kotlin
@Composable
fun ShadowStatusChip(
    label: String,
    tone: ShadowStatusTone,
    modifier: Modifier = Modifier
)
```

| Parameter | Contract |
|---|---|
| `label` | **Mandatory readable text.** Color is never the only signal — the label is the status. |
| `tone` | `ShadowStatusTone` (`NEUTRAL`, `INFO`, `SUCCESS`, `WARNING`, `DANGER`) from `core/designsystem/theme/Color.kt`. Colors resolved via frozen `shadowStatusColors(tone, isDark)`. |
| `modifier` | Standard modifier pass-through. |

- Non-interactive status display. It is **not** a button: interactive status
  controls must be separate buttons/rows with their own ≥48 dp targets.
- TalkBack announces `"Status: <label>"` via merged semantics; the inner `Text`
  semantics are cleared so the announcement is not duplicated.
- `isDark` is derived from `MaterialTheme.colorScheme.onSurface` luminance, so
  forced LIGHT/DARK theme modes (privacy settings) are respected — not just the
  system night flag.
- Shape: `MaterialTheme.shapes.small` (8 dp). Padding uses `ShadowSpacing`
  tokens. No elevation, no border — flat surface per design rules.

## Usage notes for consumers

- Alert status screen (Agent 04): map `AlertState` → `ShadowStatusTone` +
  honest label (e.g. `SIMULATED_DELIVERED` → `SUCCESS` +
  `"Simulated delivery completed — no real alert was sent"`; `FAILED` →
  `DANGER`; `QUEUED`/`SENDING` → `INFO`/`WARNING`). Suggested mapping is in
  `docs/shadownet/submission-sprint/agent03/UI_COMPONENT_CONTRACTS.md` above
  and Agent 04's `AlertStatusUiState.statusLabel` already produces honest text.
- Journal/resources/privacy screens (Agent 05): use `ShadowStatusChip` for any
  verification/demo badges (e.g. `WARNING`/`NEUTRAL` + `"Demo content"`).
- All protected screens: `ShadowTopBar(title = <screen name>, onBack = …,
  onLock = { deps.sessionManager.lock(); nav… })` inside `Scaffold`, wrapped in
  `ShadowNetTheme` + `ProtectedWindowEffect` per foundation doc 07.

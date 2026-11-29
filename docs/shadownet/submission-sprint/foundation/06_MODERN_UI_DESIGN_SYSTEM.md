# 06 — Modern UI Design System

## Principles (frozen)

Minimal, refined, calm. Clear hierarchy; restrained color; no decorative gradients,
orbs or clutter. Comfortable ≥48 dp targets. Consistent iconography (Material
Icons Extended, already a dependency). Responsive: respect insets, keyboard,
rotation, font scale, small screens. Excellent accessibility (see doc 12).

## Tokens (implemented in `core/designsystem/`)

| Token | File | Contents |
|---|---|---|
| Colors | `theme/Color.kt` | Casio calculator palette (unchanged) + protected semantic palette: `Light*/Dark*` error, outline, surfaceVariant, containers, `ShadowStatusTone` + `shadowStatusColors()` |
| Schemes | `theme/Theme.kt` | `shadowLightColorScheme()`/`shadowDarkColorScheme()` fill all semantic slots; `CalculatorTheme` (calculator) and `ShadowNetTheme` (protected) |
| Typography | `theme/Type.kt` | Existing `Typography` (display/title/body/label); all `sp` |
| Spacing | `theme/Spacing.kt` | `ShadowSpacing`: xxs 4, xs 8, sm 12, md 16, lg 24, xl 32, xxl 48 |
| Shapes | `theme/Shapes.kt` | `ShadowShapes`: 6/8/12/16/24 dp |
| Theme mode | `ThemePreferenceManager` + privacy settings | SYSTEM/LIGHT/DARK |

## Shared components (`core/designsystem/components/`)

| Component | Contract |
|---|---|
| `ShadowButton` | variants PRIMARY/SECONDARY/TEXT/DANGER; full-width, ≥48 dp; theme colors only |
| `ShadowCard` | flat surface card, `surface` color, medium shape, md padding |
| `ShadowSectionHeader` | title + optional supporting text for groups |
| `ShadowNavRow` | tappable nav row: icon?, title, supporting, trailing; merged semantics + Role.Button |
| `ShadowTextField` / `ShadowSecretField` | label + supporting/error text (errors never color-only) |
| `ShadowLoadingState` | spinner + polite live region |
| `ShadowEmptyState` | icon + title + message + optional action |
| `ShadowErrorState` | assertive live region + optional retry |
| `ShadowConfirmDialog` / `ShadowInfoDialog` | paneTitle semantics; destructive confirm in error color |
| `ProtectedWindowEffect` | FLAG_SECURE while composed (protected screens only) |
| `ShadowStatusChip`* | *implement per doc 07 using `shadowStatusColors` + `ShadowStatusTone` — small component, Agent 03 may add it in components/ |

Rules for agents: use these components; do not create parallel button/card/dialog
styles; new shared components go in `core/designsystem/components/` and must be
listed in the ownership matrix before merge (foundation owns the directory —
coordinate via Agent 06 if a genuinely new shared component is needed).

## Calculator appearance

Preserved. Calculator continues using `CalculatorTheme` + Casio tokens
(`DarkFaceplateBg`, `CasioLcdBg`, key colors). Protected screens use
`ShadowNetTheme`. The two surfaces share the palette but not the chrome.

## Screen transitions

Default Navigation-Compose transitions are acceptable; no custom animation
required. Respect `Settings.Global.ANIMATOR_DURATION_SCALE`/reduced-motion where
Compose exposes it; do not add motion-dependent meaning.

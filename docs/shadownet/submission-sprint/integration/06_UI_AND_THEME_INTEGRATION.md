# 06 — UI and Theme Integration

## Shared design system adopted

All protected screens use `ShadowNetTheme` + shared components: `ShadowTopBar`, `ShadowStatusChip`, `ShadowButton`, `ShadowCard`, `ShadowNavRow`, `ShadowTextField`, `ShadowConfirmDialog`, `ShadowLoadingState`, `ShadowEmptyState`, `ShadowErrorState`. Agent 04's `AlertStateChip` delegates to shared `ShadowStatusChip`; `AlertScreenHeader` extended with optional lock action. Calculator retains its approved Casio-style tokens via `CalculatorTheme`.

## Theme synchronization (WP7)

- Single authority: `ThemePreferenceStore` (observable `StateFlow<ThemeMode>` over the existing `ThemePreferenceManager` SharedPreferences — not a competing system).
- `LocalThemeMode` provided once at the NavHost root; every screen reads `LocalThemeMode.current` and wraps content in `ShadowNetTheme(themeMode = ...)`.
- Agent 03's one-shot `ThemePreferenceManager.getThemeMode(context)` reads were replaced; Agent 05's `ThemePreferenceGateway` writes propagate immediately to calculator, auth and all protected screens without navigation.
- Modes: SYSTEM / LIGHT / DARK, persisted, no resets during navigation.

## Consistency pass

- Uniform top bars with back + optional lock icon (`Icons.Filled.Lock`, contentDescription "Lock private space") on every protected screen.
- Spacing via `ShadowSpacing`, typography via theme `Typography`, restrained surfaces — no decorative cards/gradients added.
- Small screens: screens use `verticalScroll`/`imePadding`; edge-to-edge enabled; system-bar insets handled by Scaffold/Material3.
- Light/dark: both schemes defined in `Theme.kt`; privacy screen exposes the selector.

## Not verified on device

Pixel-level light/dark screenshots, small-screen landscape and font-scaling rendering require a device — pending owner acceptance (checklist in report 16).

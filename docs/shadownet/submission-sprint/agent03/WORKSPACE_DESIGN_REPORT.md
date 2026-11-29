# Agent 03 — Workspace Design Report

## Visual hierarchy (WP4)

The dashboard renders in this order, top to bottom:

1. **Workspace header** — `ShadowTopBar` with title "Private space" (paneTitle)
   and a trailing lock `IconButton` ("Lock private space"). No back button:
   WORKSPACE is a hub destination; Agent 02/06 decide whether a back affordance
   is ever needed.
2. **Primary demonstration safety action** — `DemonstrationActionCard`: a flat
   `ShadowCard` with a `Science` icon, heading "Demonstration alert", explicit
   supporting text ("simulation only — no real emergency service is contacted
   and no message is sent"), and a full-width PRIMARY `ShadowButton` labelled
   "Start demonstration alert" → `ALERT_SETUP`.
3. **Live summary** — `SummarySection` card: "Trusted contacts", "Incident
   journal entries", "Pending alerts" rows with real counts, supporting
   qualifiers ("None added yet" / "Ready for alerts" / "None queued" /
   "N waiting"), a `WARNING`-tone `ShadowStatusChip` "N pending" when alerts
   are queued, and "Last alert: <honest label>" when a record exists.
4. **Supporting navigation** — "Manage" section with five `ShadowNavRow`s:
   Trusted contacts (trailing count), Alert status (trailing "N pending" when
   applicable), Incident journal (trailing count), Support resources,
   Privacy settings.
5. **Prototype limitations** — centered footer: lock icon + "Academic
   prototype. Demonstration data only — this app is not a real emergency
   service and cannot guarantee safety, privacy or delivery." plus "Use the
   lock action to return to the calculator at any time."

## Design-system compliance (WP1)

- All colors from `MaterialTheme.colorScheme` / `shadowStatusColors`; no
  hardcoded colors, no gradients, no decorative elevation (`ShadowCard` is
  flat, 0 dp elevation).
- Spacing exclusively via `ShadowSpacing` tokens (xs → md vertical rhythm,
  md horizontal screen padding).
- Typography via `MaterialTheme.typography` (`titleLarge` header and counts,
  `titleMedium`/`bodyLarge`/`bodySmall` body). All `sp` — scales with font
  size.
- Icons: Material Icons Extended (`Group`, `History`, `Article`, `Info`,
  `PrivacyTip`, `Science`, `Lock`); decorative icons use
  `contentDescription = null`.
- Primary vs secondary actions: the demo alert uses `PRIMARY`; everything else
  is `ShadowNavRow` navigation (visually quiet) — no competing button styles.
- Light/dark: `ShadowNetTheme(themeMode)` driven by `ThemePreferenceManager`
  (SYSTEM/LIGHT/DARK); status-chip tone colors resolve against the *effective*
  scheme via `onSurface` luminance, so forced themes are correct.
- Insets: `Scaffold` + `TopAppBar` handle status/navigation bars via
  `contentWindowInsets`; content scrolls (`verticalScroll`) so landscape and
  large fonts reflow without clipping. No text fields → no IME concerns on
  this screen; the scroll container would still accommodate one.
- Responsive: single-column layout works in portrait and landscape; rows use
  `weight(1f)` and `SpaceBetween` so they reflow at 2× font scale. Counts are
  short numerals — no fixed heights anywhere (`heightIn`/`padding` only).

## States

- **Loading** (`isLoading`): `ShadowLoadingState` "Loading your private space",
  polite live region, replaces content.
- **Error**: full-screen `ShadowErrorState` (assertive live region, "Try
  again" → `viewModel.refresh()`) when every source failed; when only some
  sources fail, an inline `ShadowErrorState` card appears above the content
  and successful counts still render.
- **Empty repositories**: not an error — counts render as `0` with honest
  qualifiers ("None added yet", "No entries yet", "None queued"), and
  `lastAlertStateLabel` is simply absent.

## Prototype-honesty review

- No string in the dashboard claims help is coming, delivery is real, or an
  emergency service is reachable.
- "Send alert" navigation goes to `ALERT_SETUP` (composition), not directly to
  a send action; the confirmation screen (Agent 04) carries the simulated
  notice.
- Alert status row supporting text says "Review demonstration alert records".

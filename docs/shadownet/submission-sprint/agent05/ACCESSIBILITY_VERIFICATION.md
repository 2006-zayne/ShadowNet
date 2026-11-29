# Agent 05 — Accessibility Verification

Scope: source-level verification only. Actual TalkBack / Switch Access testing
is **BLOCKED** (no authorized device/emulator) and must not be claimed. This
mirrors foundation doc 12's requirement to report device testing as unverified.

## Implemented measures

### Semantics & pane titles

- Every screen root sets `Modifier.semantics { paneTitle = … }`:
  "Incident journal", "Journal entry", "New journal entry"/"Edit journal entry",
  "Support resources", "Privacy and settings".
- `ProtectedWindowEffect()` applied at every protected screen root (FLAG_SECURE
  while composed).
- Top bars use `CenterAlignedTopAppBar` with labelled back/cancel icons
  (`contentDescription = "Back"` / `"Cancel"`).

### Lists & rows

- Journal list uses `LazyColumn` + `items(key = { it.id })` — stable keys,
  logical traversal order (newest first matches visual order).
- Entry rows merge descendants with a composed `contentDescription`
  ("title. date time. note preview") and `Role.Button` via `clickable`.
- Per-row delete `IconButton` has `contentDescription = "Delete entry: <title>"`.
- Delete confirmations use `ShadowConfirmDialog(destructive = true)` — error-color
  confirm + explicit "Delete entry?"/counts text announced by the dialog's
  `paneTitle` semantics.

### Forms (entry editor)

- `ShadowTextField` supplies label + supporting/error text (errors are never
  color-only). Validation errors appear inline and again as `saveError` text.
- Date/time selection uses platform `DatePicker`/`TimePicker` inside
  `AlertDialog` — fully keyboard/switch operable, no gesture-only paths.
- Save/Cancel are `ShadowButton`s (≥48dp, native button roles).
- `.imePadding()` + `verticalScroll` keeps the form usable with the keyboard
  open and at large font scales; no fixed heights on content.

### Resources

- Grouped `LazyColumn` with section headers; each card shows title, detail and
  a text "Demo content" badge (not color-only). Footer disclaimer is plain text.

### Privacy

- Theme selector is a `selectableGroup` of `Role.RadioButton` rows — proper
  radio semantics, ≥48dp targets, `selected` state exposed to accessibility
  services.
- Destructive confirmations are `ShadowConfirmDialog`s whose message enumerates
  exactly what will be deleted (live counts).

### Sensitive-content announcements

- Journal notes are **not** placed in live regions; they are read on focus in
  the detail screen only. List rows announce title/date/preview — the preview
  is the user's own note excerpt; residual shoulder-listener/nearby-TalkBack
  risk is documented in foundation doc 12 (T-14) and unchanged.
- No notifications, clipboard writes, or automatic capture anywhere.

## Known gaps / honest notes

- Large-font (1.3×–2.0×) reflow is designed for (sp units, scroll containers,
  `heightIn`/weighted rows) but **not device-verified**.
- Focus order relies on default traversal matching visual order; no custom
  `FocusRequester` was needed since dialogs are platform `AlertDialog`s.
- The "Demo content" badge uses `Surface` + `labelSmall` text — readable at
  large fonts; contrast uses theme semantic colors.
- Delete-confirmation dialogs announce via `paneTitle` + dialog text; the
  destructive action is labeled "Delete"/"Delete everything" in text, not by
  color alone.

## Device verification status

BLOCKED — requires an authorized device/emulator. Recommend Agent 06 run a
TalkBack pass over JOURNAL, JOURNAL_DETAIL, editor, RESOURCES and PRIVACY
routes during integration acceptance.

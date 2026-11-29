# 07 — Screen Design Specifications

All protected screens: `ShadowNetTheme`, `ProtectedWindowEffect`, a
`ShadowTopBar`-style header (Agent 03 provides the shared top-bar component —
simple `TopAppNavigation`/`CenterAlignedTopAppBar` with back + title + optional
lock action), content in `Scaffold`/`Column` with `ShadowSpacing.md` padding,
`LazyColumn` for lists, shared components from doc 06. Every screen must have a
`paneTitle` semantics and meaningful content descriptions.

The 13 required screens + wireframes:

## 1. Calculator (existing — Agent 02 fixes only)
Casio device UI. Add ONE discreet entry affordance to auth flow (see doc 09);
keep appearance otherwise unchanged.

## 2. PIN setup — create (`PIN_SETUP`, step CREATE)
- Title "Create your PIN", supporting "Choose 6–8 digits. This protects your private space."
- PIN pad (6–8 dots + numeric keypad, ≥48 dp keys), Delete key, no visible digits
  (dots only). Auto-advance at max length is allowed but not required.
- Error area (inline text) for invalid input; no error on empty.

## 3. PIN confirmation (`PIN_SETUP`, step CONFIRM)
- Same pad; prompt "Re-enter your PIN". Mismatch → inline error, return to CREATE
  with cleared entry. Match → save verifier → navigate to AUTH→WORKSPACE (session
  unlocks on first successful verify or immediately post-setup — see doc 08).

## 4. Authentication (`AUTH`)
- Neutral title ("Enter PIN"), PIN pad, Delete, lockout countdown when throttled
  ("Too many attempts. Try again in Ns"), generic "Incorrect PIN" on failure.
- "Return to calculator" text button always visible. No hint of what lies beyond.
- Success → `sessionManager.unlock()` → popBackStack to calling destination.

## 5. Workspace dashboard (`WORKSPACE`)
- Greeting header "Private space" + session-lock button (icon, "Lock").
- Summary cards: Trusted contacts (count), Journal entries (count), Pending alerts.
- `ShadowNavRow` list: Trusted contacts → CONTACTS; Send alert → ALERT_SETUP;
  Incident journal → JOURNAL; Support resources → RESOURCES; Privacy → PRIVACY.
- Loading/empty/error states via shared components.

## 6. Trusted contacts (`CONTACTS`)
- List of contacts (name, phone, note) via cards/rows; "Add contact" button;
  per-row edit + delete (delete → `ShadowConfirmDialog` destructive).
- Empty state: "No trusted contacts yet" + add action.

## 7. Alert setup (`ALERT_SETUP`)
- Multi-select contact checkboxes (or toggle rows) + message `ShadowTextField`
  (multiline, counter "n/500", default demo message prefilled).
- Validation: ≥1 recipient, non-blank message, ≤500 chars.
- "Review alert" → ALERT_CONFIRM.

## 8. Alert confirmation (`ALERT_CONFIRM`)
- Read-only summary: recipient names/numbers, full message.
- Prominent simulated-delivery notice: "This is a demonstration — no real message
  will be sent." (visible text + semantics; not color-only).
- "Send (simulated)" primary + "Back" secondary. Cancel before dispatch → DRAFT.

## 9. Alert delivery status (`ALERT_STATUS`)
- Latest record card: state chip (`ShadowStatusChip`), recipients, timestamp,
  honest label (e.g. "Simulated delivery completed — no real alert was sent").
- History list of past records; empty state "No alerts yet".
- Retry on FAILED; Cancel on QUEUED/SENDING.

## 10. Incident journal (`JOURNAL`)
- Chronological list (newest first): title, formatted date/time, note preview.
- "New entry" button; per-row open → JOURNAL_DETAIL; delete via confirm dialog.
- Empty state "No entries yet".

## 11. Incident details (`JOURNAL_DETAIL`)
- Full title, date/time, notes (scrollable); Edit + Delete actions.
- Edit opens editor (same screen in edit mode or JOURNAL_DETAIL?entryId=).

## 12. Support resources (`RESOURCES`)
- Grouped list by `SupportResource.Category`; each row shows title, detail,
  and a "Demo content" badge when `demoOnly`/`!verified`.
- Footer disclaimer: "Demonstration content only — verify real services before use."

## 13. Privacy settings (`PRIVACY`)
- Theme selector (system/light/dark — reuse `ThemeMode` + persistence).
- "Privacy & data" section: explanation text (encryption at rest, no backup,
  fictional data only); "Delete all private data" DANGER button →
  `ShadowConfirmDialog` destructive listing counts (contacts/alerts/journal).
- "About" section: prototype disclaimer (not survivor-ready, academic demo).

## Additional screens required by spec

- **PIN entry editor** for journal entry create/edit — implement as part of
  JOURNAL_DETAIL/JOURNAL routes (entryId arg present ⇒ edit mode). Agent 05 owns.
- **Contact editor** — `CONTACT_EDIT` route with optional `contactId` arg. Agent 04.
- **Session-expired interstitial** — not a separate screen; AUTH route serves it.

## Wireframe conventions

- All lists: `LazyColumn`, `verticalArrangement = spacedBy(ShadowSpacing.sm)`.
- All forms: `ShadowTextField`s stacked with `ShadowSpacing.md`; primary action
  pinned bottom via `Scaffold` bottomBar or trailing Column.
- All destructive actions: `ShadowConfirmDialog(destructive = true)`.
- Status: `ShadowStatusChip`/`ShadowStatusTone` — text label mandatory.

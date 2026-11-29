# 08 — Journal and Resources Acceptance

## Incident journal (Agent 05)

- `SecureStoreIncidentJournalRepository` over shared encrypted `SecureStore`; create/edit/view/delete single entry and delete-all.
- Screens: `JournalScreen` (chronological list, empty/error/loading states), `JournalDetailScreen` (read-only + edit/delete with `ShadowConfirmDialog`), `EntryEditorScreen` (title, notes, date/time pickers, `imePadding`).
- Editing preserves `createdAtEpochMs`; `updatedAtEpochMs` refreshed. Stale-write guard: upserts stamped before a `deleteAll`/wipe are dropped (`staleUpsertAfterDeleteAllIsDropped`, `staleJournalWriteAfterWipeIsRejected`).
- New route `journal/editor?entryId=` added by integration (documented extension); `null` entryId = create.
- Entries are private notes — UI copy states they are not verified/tamper-evident evidence. No audio/photo/location capture exists.
- 19 journal unit tests pass (repository 13, ViewModels 6).

## Support resources (Agent 05)

- `BundledSupportResourceRepository` — fully offline bundled content.
- Every entry shows a "Demo content" badge when `demoOnly || !verified`; footer preserves "Demonstration content only — verify real services before use."
- No helpline numbers, partnerships or availability claims were invented; no live-service integration added.

## Privacy copy

`PrivacyScreen` explains encrypted on-device storage, backup exclusion, session locking and PIN-loss consequences honestly.

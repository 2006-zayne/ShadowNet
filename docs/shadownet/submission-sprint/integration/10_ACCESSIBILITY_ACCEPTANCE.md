# 10 — Accessibility Acceptance

## Preserved and verified at source level

- Calculator accessibility foundation (WP2) and `SpokenMathTest` (4 tests) preserved; scientific functions retained.
- TalkBack: meaningful `contentDescription` on all icon buttons (back, edit, delete, lock "Lock private space"); `paneTitle` semantics on every screen; status chips use `ShadowStatusChip` with text (not color-only); errors are text-announced via `ShadowErrorState`/inline errors.
- Touch targets: Material3 `IconButton`/`ShadowButton` meet 48dp; PIN pad keys are full-size buttons.
- Roles: theme selector uses `Role.RadioButton` + `selectableGroup`; destructive actions use `ShadowConfirmDialog` with explicit labels.
- No gesture-only or speech-required paths; no timed interaction gates authentication.
- Journal/contact/alert content is NOT auto-announced — semantics expose structure, not note bodies.

## Residual risks (documented, not claimed as certified)

- FLAG_SECURE blocks screenshots/recents but NOT TalkBack semantics reading or camera photos of the physical screen — documented limitation in `ProtectedWindow.kt`.
- SpokenMath aliases for new scientific functions: existing aliases preserved; new-function spoken coverage should be owner-verified with TalkBack on device.
- Large-font reflow, Switch Access, landscape and actual TalkBack traversal require device testing — pending (checklist report 16).
- No accessibility certification is claimed.

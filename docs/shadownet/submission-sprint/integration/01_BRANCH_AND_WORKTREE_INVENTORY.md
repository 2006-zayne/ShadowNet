# 01 — Branch and Worktree Inventory

## Canonical repository

- Path: `/home/zayne/Shadownet/ShadowNet`
- Remote: `git@github.com:2006-zayne/ShadowNet.git`
- Package: `com.shadownet.calculator`

## Foundation

- Shared foundation commit: `7891d6ca5f5907101433bbebcdb0f1bba3b9d3c5` (`feat/shadownet-submission-foundation`)
- Verified: all four feature branches have merge-base `7891d6c` with the foundation — no branch was based on divergent work.

## Feature branches (all clean, all pushed before merge)

| Agent | Branch | Head | Worktree |
|---|---|---|---|
| 02 auth/calculator | `feat/agent02-auth-calculator` | `7f3a088` | `/home/zayne/Shadownet/ShadowNet-agent02` |
| 03 workspace | `feat/agent03-workspace` | `9272a6d` | `/home/zayne/Shadownet/agent03-workspace` |
| 04 contacts/alerts | `feat/agent04-contacts-alerts` | `f65194c` | `/home/zayne/Shadownet/shadownet-agent04` |
| 05 journal/privacy | `feat/agent05-journal-privacy` | `58fb1d2` | `/home/zayne/Shadownet/ShadowNet-agent05` |

All worktrees were clean; no uncommitted or untracked agent source existed outside the branches. Implementation reports were committed on each feature branch under `docs/shadownet/submission-sprint/agent0{2,3,4,5}/` and foundation reports under `foundation/` (M18–M30).

## Merge sequence (integration branch `integration/shadownet-submission`)

1. `0e200e2` — merge agent02 (auth, calculator, protected navigation)
2. `e25919c` — merge agent03 (workspace, shared components)
3. `c07ac31` — merge agent04 (contacts, alerts)
4. `aaf0a12` — merge agent05 (journal, resources, privacy)
5. `3b2a5ae` — integration commit: DI completion, real navigation destinations, theme sync, FLAG_SECURE refcounting, deletion-lifecycle fix, regression tests

No textual merge conflicts occurred; all conflicts were semantic and resolved during wiring.

## Pre-merge `main`

`main` was at `8f1941b` ("Init"), an ancestor of the foundation — the integration fast-forwarded `main` to `3b2a5ae`. Note: the old `main` tracked `local.properties` and build artifacts; the merge removed them from tracking (`.gitignore` now covers them). No credentials were committed.

## Preservation

All four feature branches and their worktrees are preserved untouched. No force-push, no branch deletion, no resets.

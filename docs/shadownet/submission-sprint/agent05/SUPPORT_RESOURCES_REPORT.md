# Agent 05 — Support Resources Report

## Implementation

- `BundledSupportResourceRepository` (`feature/resources/data/`) implements the
  frozen `SupportResourceRepository.observeResources(): Flow<List<SupportResource>>`.
- Static bundled list — no network, no permissions, no third-party SDKs.
- `ResourcesViewModel` + `ResourcesScreen` (`feature/resources/presentation/`).

## Content policy applied

Every shipped entry has `verified = false` and `demoOnly = true`. No real
helpline numbers, organization names presented as partners, URLs, or
availability claims are included — nothing was independently verified for this
submission, so only clearly labeled demonstration content ships.

Categories covered (frozen enum): `EMERGENCY`, `COUNSELLING`, `LEGAL`,
`GENERAL` — one demonstration entry each, grouped under section headers on the
screen.

## UI honesty measures

- Every resource card shows a visible **"Demo content"** badge when
  `demoOnly || !verified`.
- Footer disclaimer (exact required string, also exposed as
  `BundledSupportResourceRepository.DEMO_DISCLAIMER`):
  > "Demonstration content only — verify real services before use."
- No implication of partnership with any organization; entries describe
  themselves as placeholders.
- Demo entries deliberately contain no phone-number-like digit sequences
  (enforced by `noRealContactDetailsShipped` test).

## Upgrade path

To ship verified resources later: set `verified = true`, `demoOnly = false`,
add genuinely verified detail text, and keep the disclaimer for any remaining
demo entries. The badge logic already distinguishes the two states.

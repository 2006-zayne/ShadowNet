# Agent 04 — Privacy & Storage Verification

## Storage boundaries

| Data | Store | Key | Protection |
|---|---|---|---|
| Trusted contacts | `SecureStore` (`FileSecureStore`) | `trusted_contacts` | AES-256-GCM per-value, data key wrapped by Keystore (`AndroidKeystoreAesProtector` `…_store` alias); file under `filesDir/secure_store/`; excluded from backup by manifest data-extraction rules |
| Alert records/queue | `SecureStore` | `alert_records` | same |

Both repositories serialize to JSON **only** through `SecureStore.write` —
no plaintext persistence, no SharedPreferences, no logs (`grep` for
`android.util.Log` in feature packages: none), no clipboard, no notifications.

## Fail-closed behavior

- `FileSecureStore.read` already returns null on decrypt failure; both repos
  additionally catch any exception → empty list. Corrupt JSON → empty list.
  There is no code path that writes or reads a plaintext fallback.
- `invalidate()` on both repo impls drops in-memory caches so an external
  `secureStore.clear()` (privacy wipe) cannot be masked — see handoff.

## Sensitive-content handling in UI

- Contact names/phones/notes and alert messages render as ordinary text —
  readable on traversal, **not** live regions, so lists are not announced
  wholesale (doc 12).
- Recipients rows merge semantics with an explicit composed
  contentDescription ("Selected. Amina. +255…") — screen readers get the
  selection state without gesture-only interaction.
- `AlertStateChip` always renders a text label — state is never color-only.
- Simulation notice on `ALERT_CONFIRM` is a plain `Surface`+`Text` block with a
  polite live region — visible and announced.
- `ProtectedWindowEffect` (FLAG_SECURE) is applied at every screen root.
- PIN, credentials, throttle: untouched (Agent 02 / foundation).

## Deletion contract (for Agent 05 `AppDataController`)

`deleteAllPrivateData()` should:

1. `secureStore.clear()` — removes `trusted_contacts`, `alert_records` and all
   other secure keys.
2. Call `invalidate()` on live repo instances if any are still held
   (`SecureStoreTrustedContactRepository.invalidate()`,
   `SecureStorePendingAlertStore.invalidate()`), **or** rely on process
   teardown — VMs are cleared when the session locks, so new instances read
   the wiped store. `invalidate()` is provided for the case where a repo
   instance outlives the wipe.
3. In-flight dispatch safety: `AlertWorkflow` transitions are CAS-guarded;
   after a wipe, `transitionState`/`updateState` find no record and no-op, so
   a completing simulated dispatch cannot resurrect deleted data. A
   `deliver()` already in flight completes into a store that no longer has
   the record — the write is dropped.

## Honest-limitations statement (for submission docs)

- Prototype only; fictional data; simulated alerts deliver nothing.
- Keystore invalidation (credential reset) makes sealed stores unreadable —
  fail-closed, data effectively inaccessible (documented limitation).
- FLAG_SECURE does not stop camera photos of the physical screen.
- TalkBack output can be overheard by a nearby listener (threat model T-14).

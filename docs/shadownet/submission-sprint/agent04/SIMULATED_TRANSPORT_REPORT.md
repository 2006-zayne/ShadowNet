# Agent 04 — Simulated Transport Report

## Implementation

`SimulatedAlertTransport`
(`feature/alerts/data/SimulatedAlertTransport.kt`)

```kotlin
class SimulatedAlertTransport(
    private val deliveryDelayMs: Long = DEFAULT_DELAY_MS,   // 600 ms
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val failureMode: FailureMode = FailureMode.NONE
) : AlertTransport
```

### Frozen-interface conformance

| Contract | Value |
|---|---|
| `transportId` | `"simulated"` |
| `isSimulation` | `true` |
| `deliver(request): AlertReceipt` | suspend, coroutine-based, returns `AlertReceipt(alertId, simulated=true, recipientCount=…)` |

### Behavior

- Validates `request.recipients.isNotEmpty()` (defensive `require`).
- Suspends for `deliveryDelayMs` via `kotlinx.coroutines.delay` on
  `ioDispatcher` — honours coroutine cancellation (used by the cancel/interrupt
  paths in `AlertWorkflow`).
- Returns a receipt marked `simulated = true`. The workflow maps this to
  `SIMULATED_DELIVERED` — the only success state this build can produce.
- **Zero network I/O, zero SMS, zero filesystem, zero logging.** No permissions
  were added; `AndroidManifest.xml` is untouched (verified: no `<uses-permission>`
  entries beyond launcher defaults; grep for `SmsManager`/`INTERNET` in
  feature code returns nothing).

### Deterministic failure paths (WP5 / tests)

- `FailureMode.ALWAYS_FAIL` — every call throws
  `AlertDeliveryException("Simulated delivery failed (injected test failure)")`.
- `@Volatile var failNextCall` — the next `deliver` fails once, then resets.
- `deliveryDelayMs = 0` for instant tests; `ioDispatcher` injectable so JVM
  tests run fully on `Dispatchers.Unconfined`.

### Future live-transport integration point

The frozen `AlertTransport` interface is unchanged. A future owner-approved
live adapter implements the same interface with `isSimulation = false` and
must produce receipts only after *verified* delivery (request acceptance ≠
delivery). `AlertWorkflow` already refuses to map a `simulated=false` receipt
to any success state, so a misconfigured live transport fails closed to
`FAILED` rather than fabricating delivery. See foundation docs 10/13.

### Test evidence

`SimulatedAlertTransportTest` (5 tests): id/simulation flags, simulated
receipt shape, ALWAYS_FAIL, one-shot `failNextCall`, empty-recipient
rejection.

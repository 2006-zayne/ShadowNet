package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.feature.alerts.domain.AlertReceipt
import com.shadownet.calculator.feature.alerts.domain.AlertRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Demonstration [AlertTransport]. Performs ZERO network I/O, sends NO SMS and
 * contacts NO service — it only simulates the workflow so states, persistence
 * and UI can be exercised honestly.
 *
 * - [transportId] is "simulated", [isSimulation] is true.
 * - Every successful receipt has `simulated = true`; the workflow maps it to
 *   [com.shadownet.calculator.feature.alerts.domain.AlertState.SIMULATED_DELIVERED],
 *   never to a real delivery claim.
 * - [deliveryDelayMs] is injectable (use 0 in tests). The delay uses
 *   `kotlinx.coroutines.delay`, so it honours coroutine cancellation.
 * - Deterministic failure paths for tests: construct with
 *   [failureMode] = [FailureMode.ALWAYS_FAIL] (every call throws
 *   [AlertDeliveryException]) or set [failNextCall] before a call.
 *
 * Constructor (integration contract):
 * `SimulatedAlertTransport()` — defaults are production-safe.
 */
class SimulatedAlertTransport(
    private val deliveryDelayMs: Long = DEFAULT_DELAY_MS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val failureMode: FailureMode = FailureMode.NONE
) : AlertTransport {

    enum class FailureMode {
        /** Always succeeds after the simulated delay. */
        NONE,

        /** Every call throws [AlertDeliveryException] after the delay. */
        ALWAYS_FAIL
    }

    /** When true, the next [deliver] call fails once, then resets. Test hook. */
    @Volatile
    var failNextCall: Boolean = false

    override val transportId: String = "simulated"
    override val isSimulation: Boolean = true

    override suspend fun deliver(request: AlertRequest): AlertReceipt {
        require(request.recipients.isNotEmpty()) {
            "Cannot deliver an alert with no recipients"
        }
        withContext(ioDispatcher) { delay(deliveryDelayMs) }

        if (failureMode == FailureMode.ALWAYS_FAIL || failNextCall) {
            failNextCall = false
            throw AlertDeliveryException(
                "Simulated delivery failed (injected test failure)"
            )
        }

        return AlertReceipt(
            alertId = request.alertId,
            simulated = true,
            recipientCount = request.recipients.size
        )
    }

    companion object {
        const val DEFAULT_DELAY_MS: Long = 600L
    }
}

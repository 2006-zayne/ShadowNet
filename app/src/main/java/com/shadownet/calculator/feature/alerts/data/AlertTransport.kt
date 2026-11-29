package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.feature.alerts.domain.AlertReceipt
import com.shadownet.calculator.feature.alerts.domain.AlertRequest

/**
 * Typed boundary between the alert workflow and any delivery mechanism.
 *
 * Contract rules:
 * - Implementations must be honest: a [AlertReceipt.simulated] = true result maps to
 *   [com.shadownet.calculator.feature.alerts.domain.AlertState.SIMULATED_DELIVERED],
 *   never to a real "delivered" claim.
 * - The demonstration implementation performs NO network I/O, sends NO SMS and
 *   contacts NO service. It exists so the workflow, states and UI can be exercised.
 * - A future live transport (Firebase/SMS/provider) is a separate, owner-approved
 *   integration behind this same interface; it must not be enabled by default.
 * - [deliver] must be safe to call from a coroutine; it must not block the main
 *   thread and must honour coroutine cancellation.
 */
interface AlertTransport {
    /** Stable identifier for diagnostics and tests (e.g. "simulated"). */
    val transportId: String

    /** Whether this transport only simulates delivery. */
    val isSimulation: Boolean

    /**
     * Attempt delivery of [request]. Returns a receipt on success; throws
     * [AlertDeliveryException] on failure. Implementations must not fabricate
     * delivery — a receipt means "the transport accepted/completed its defined
     * behavior", which for the demo transport is simulation only.
     */
    suspend fun deliver(request: AlertRequest): AlertReceipt
}

class AlertDeliveryException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

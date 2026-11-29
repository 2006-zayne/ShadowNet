package com.shadownet.calculator.feature.alerts.domain

import java.util.UUID

/**
 * Authoritative alert lifecycle states (frozen contract).
 *
 * Only [SIMULATED_DELIVERED] may be shown by the demonstration transport. Genuine
 * delivered/acknowledged states are reserved for a future verified live transport and
 * MUST NOT be produced by [com.shadownet.calculator.feature.alerts.data.AlertTransport]
 * implementations in this submission.
 */
enum class AlertState {
    /** User is composing; nothing queued or sent. */
    DRAFT,

    /** Validating recipients/message and snapshotting content. */
    PREPARING,

    /** Persisted for later dispatch (offline queue). Not yet sent. */
    QUEUED,

    /** Handed to a transport; awaiting outcome. */
    SENDING,

    /** Demonstration transport completed. NOT real delivery or help arriving. */
    SIMULATED_DELIVERED,

    /** Dispatch failed; safe to retry or cancel. */
    FAILED,

    /** User or system cancelled before dispatch completed. */
    CANCELLED
}

/** A single recipient snapshot captured at alert preparation time. */
data class AlertRecipient(
    val contactId: String,
    val name: String,
    val phone: String
)

/** User-configured alert message template. */
data class AlertMessage(
    val body: String
) {
    companion object {
        const val MAX_LENGTH = 500
        const val DEFAULT_BODY =
            "Demo alert: I may need help. This is a simulated message from Shadow Net " +
                "(academic prototype) — no real emergency service has been contacted."
    }
}

/** Immutable request handed to an [com.shadownet.calculator.feature.alerts.data.AlertTransport]. */
data class AlertRequest(
    val alertId: String = UUID.randomUUID().toString(),
    val recipients: List<AlertRecipient>,
    val message: AlertMessage,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

/** Transport outcome. [simulated] must be true for the demonstration transport. */
data class AlertReceipt(
    val alertId: String,
    val simulated: Boolean,
    val recipientCount: Int,
    val completedAtEpochMs: Long = System.currentTimeMillis()
)

/** Persisted record of an alert attempt for status/history display. */
data class AlertRecord(
    val alertId: String,
    val state: AlertState,
    val recipients: List<AlertRecipient>,
    val messagePreview: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val lastError: String? = null
)

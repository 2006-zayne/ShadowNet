package com.shadownet.calculator.feature.alerts.data

import com.shadownet.calculator.feature.alerts.domain.AlertRecord
import com.shadownet.calculator.feature.alerts.domain.AlertState
import kotlinx.coroutines.flow.Flow

/**
 * Persistence boundary for alert records and the offline queue.
 *
 * Implementation (Agent 04): store records as JSON in
 * [com.shadownet.calculator.core.security.SecureStore]. Records in QUEUED/SENDING
 * state constitute the pending queue; the app drains them on an explicit user action
 * or foreground resume — never silently in the background for the demo build.
 *
 * A queued demo alert must NEVER be reinterpreted as a real alert later; the
 * transport used for draining is fixed at enqueue time ([AlertTransport.isSimulation]).
 */
interface PendingAlertStore {
    fun observeRecords(): Flow<List<AlertRecord>>
    suspend fun save(record: AlertRecord)
    suspend fun updateState(alertId: String, state: AlertState, lastError: String? = null)
    suspend fun pendingRecords(): List<AlertRecord>
    suspend fun clear()
}

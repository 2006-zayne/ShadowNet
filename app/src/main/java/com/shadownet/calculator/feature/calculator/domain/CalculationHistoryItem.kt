package com.shadownet.calculator.feature.calculator.domain

/**
 * Historical record of an evaluated mathematical expression.
 *
 * Calculator history is currently stored in plaintext. See
 * `docs/shadownet/security/THREAT_MODEL.md` for the known limitation.
 */
data class CalculationHistoryItem(
    val id: Long = System.currentTimeMillis(),
    val expression: String,
    val result: String
)

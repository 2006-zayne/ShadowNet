package com.shadownet.calculator.feature.journal.domain

import java.util.UUID

/**
 * A private incident-journal entry.
 *
 * Prototype scope: fictional entries only. `occurredAtEpochMs` is user-recorded
 * (date+time picked in the UI); `notes` is free text. No automatic capture,
 * location, audio or media is attached in this submission.
 */
data class IncidentEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String,
    val occurredAtEpochMs: Long,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_NOTES_LENGTH = 4_000

        fun validate(title: String, notes: String): EntryValidation {
            val t = title.trim()
            val n = notes.trim()
            return when {
                t.isEmpty() -> EntryValidation.Invalid("Title is required")
                t.length > MAX_TITLE_LENGTH -> EntryValidation.Invalid("Title is too long")
                n.length > MAX_NOTES_LENGTH -> EntryValidation.Invalid("Notes are too long")
                else -> EntryValidation.Valid
            }
        }
    }
}

sealed interface EntryValidation {
    data object Valid : EntryValidation
    data class Invalid(val message: String) : EntryValidation
}

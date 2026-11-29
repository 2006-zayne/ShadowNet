package com.shadownet.calculator.feature.contacts.domain

import java.util.UUID

/**
 * A trusted contact the user has explicitly added for alert preparation.
 *
 * Prototype scope: fictional contacts only. `phone` is a free-form contact detail
 * (phone number or label) validated for non-blank content; no contacts-provider
 * permission is used or requested.
 */
data class TrustedContact(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phone: String,
    val relationshipNote: String = "",
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val MAX_NAME_LENGTH = 80
        const val MAX_PHONE_LENGTH = 32
        const val MAX_NOTE_LENGTH = 120

        /** Conservative validation: name required; phone must contain at least 3 digits. */
        fun validate(name: String, phone: String): ContactValidation {
            val trimmedName = name.trim()
            val trimmedPhone = phone.trim()
            return when {
                trimmedName.isEmpty() -> ContactValidation.Invalid("Name is required")
                trimmedName.length > MAX_NAME_LENGTH ->
                    ContactValidation.Invalid("Name is too long")
                trimmedPhone.isEmpty() -> ContactValidation.Invalid("Phone or contact detail is required")
                trimmedPhone.length > MAX_PHONE_LENGTH ->
                    ContactValidation.Invalid("Contact detail is too long")
                trimmedPhone.count { it.isDigit() } < 3 ->
                    ContactValidation.Invalid("Enter a valid phone number")
                else -> ContactValidation.Valid
            }
        }
    }
}

sealed interface ContactValidation {
    data object Valid : ContactValidation
    data class Invalid(val message: String) : ContactValidation
}

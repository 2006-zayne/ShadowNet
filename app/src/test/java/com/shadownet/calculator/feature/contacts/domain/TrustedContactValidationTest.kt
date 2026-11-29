package com.shadownet.calculator.feature.contacts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedContactValidationTest {

    @Test
    fun validContactPasses() {
        assertEquals(
            ContactValidation.Valid,
            TrustedContact.validate("Amina", "+255 700 000 001")
        )
        assertEquals(
            ContactValidation.Valid,
            TrustedContact.validate("Neighbor (demo)", "555-0100")
        )
    }

    @Test
    fun blankAndOverlongNamesAreRejected() {
        assertTrue(
            TrustedContact.validate("   ", "12345") is ContactValidation.Invalid
        )
        assertTrue(
            TrustedContact.validate("x".repeat(81), "12345") is ContactValidation.Invalid
        )
        assertTrue(
            TrustedContact.validate("x".repeat(80), "12345") is ContactValidation.Valid
        )
    }

    @Test
    fun phoneRequiresAtLeastThreeDigits() {
        assertTrue(
            TrustedContact.validate("Amina", "") is ContactValidation.Invalid
        )
        assertTrue(
            TrustedContact.validate("Amina", "ab") is ContactValidation.Invalid
        )
        assertTrue(
            TrustedContact.validate("Amina", "12") is ContactValidation.Invalid
        )
        assertTrue(
            TrustedContact.validate("Amina", "1a2b3") is ContactValidation.Valid
        )
        assertTrue(
            TrustedContact.validate("Amina", "x".repeat(33)) is ContactValidation.Invalid
        )
    }
}

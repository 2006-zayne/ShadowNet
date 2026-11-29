package com.shadownet.calculator.feature.contacts.presentation

import com.shadownet.calculator.feature.contacts.domain.ContactValidation
import com.shadownet.calculator.feature.contacts.domain.TrustedContact

/** UI state for the trusted-contacts list screen. */
data class ContactsUiState(
    val isLoading: Boolean = true,
    val contacts: List<TrustedContact> = emptyList(),
    val errorMessage: String? = null
)

/** UI state for the add/edit contact form. `contactId == null` means create mode. */
data class ContactEditorUiState(
    val contactId: String? = null,
    val name: String = "",
    val phone: String = "",
    val relationshipNote: String = "",
    val validation: ContactValidation = ContactValidation.Valid,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val isSaved: Boolean = false
)

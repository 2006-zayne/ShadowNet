package com.shadownet.calculator.feature.contacts.presentation

import androidx.lifecycle.ViewModel
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.ContactValidation
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * ViewModel for the add/edit trusted-contact form.
 *
 * `contactId == null` means create mode. In edit mode the contact is loaded
 * once from the repository; a missing contact surfaces [ContactEditorUiState.saveError].
 *
 * Constructor (integration contract):
 * `ContactEditorViewModel(contactId: String?, repository: TrustedContactRepository)`.
 */
class ContactEditorViewModel(
    private val contactId: String?,
    private val repository: TrustedContactRepository,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private var originalCreatedAtEpochMs: Long? = null

    private val _uiState = MutableStateFlow(
        ContactEditorUiState(contactId = contactId)
    )
    val uiState: StateFlow<ContactEditorUiState> = _uiState.asStateFlow()

    init {
        if (contactId != null) {
            scope.launch {
                val existing = try {
                    repository.get(contactId)
                } catch (_: Exception) {
                    null
                }
                if (existing == null) {
                    _uiState.update {
                        it.copy(saveError = "This contact could not be found")
                    }
                } else {
                    originalCreatedAtEpochMs = existing.createdAtEpochMs
                    _uiState.update {
                        it.copy(
                            name = existing.name,
                            phone = existing.phone,
                            relationshipNote = existing.relationshipNote,
                            validation = revalidate(
                                existing.name,
                                existing.phone,
                                existing.relationshipNote
                            )
                        )
                    }
                }
            }
        }
    }

    fun onNameChange(value: String) = updateFields(name = value)

    fun onPhoneChange(value: String) = updateFields(phone = value)

    fun onNoteChange(value: String) = updateFields(note = value)

    private fun updateFields(
        name: String? = null,
        phone: String? = null,
        note: String? = null
    ) {
        _uiState.update { state ->
            val newName = name ?: state.name
            val newPhone = phone ?: state.phone
            val newNote = note ?: state.relationshipNote
            state.copy(
                name = newName,
                phone = newPhone,
                relationshipNote = newNote,
                validation = revalidate(newName, newPhone, newNote),
                saveError = null
            )
        }
    }

    /**
     * Validates and persists. On success [ContactEditorUiState.isSaved] becomes
     * true and the screen should navigate back. On validation failure the
     * [ContactEditorUiState.validation] error is surfaced; nothing is written.
     */
    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isSaved) return
        val validation = revalidate(state.name, state.phone, state.relationshipNote)
        _uiState.update { it.copy(validation = validation) }
        if (validation !is ContactValidation.Valid) return

        val existingId = state.contactId
        val contact = TrustedContact(
            id = existingId ?: UUID.randomUUID().toString(),
            name = state.name.trim(),
            phone = state.phone.trim(),
            relationshipNote = state.relationshipNote.trim(),
            createdAtEpochMs = originalCreatedAtEpochMs ?: System.currentTimeMillis()
        )
        scope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null) }
            try {
                if (existingId == null) {
                    repository.add(contact)
                } else {
                    repository.update(contact)
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = "Could not save the contact. Try again."
                    )
                }
            }
        }
    }

    private fun revalidate(name: String, phone: String, note: String): ContactValidation {
        val base = TrustedContact.validate(name, phone)
        if (base is ContactValidation.Invalid) return base
        if (note.length > TrustedContact.MAX_NOTE_LENGTH) {
            return ContactValidation.Invalid("Relationship note is too long")
        }
        return ContactValidation.Valid
    }

    override fun onCleared() {
        scope.coroutineContext[Job]?.cancel()
    }
}

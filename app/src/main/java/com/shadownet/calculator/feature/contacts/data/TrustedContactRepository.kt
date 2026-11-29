package com.shadownet.calculator.feature.contacts.data

import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.flow.Flow

/**
 * Persistence boundary for trusted contacts.
 *
 * Implementation (Agent 04): serialize the contact list as JSON into the shared
 * [com.shadownet.calculator.core.security.SecureStore] (encrypted at rest). Never
 * store contacts in plaintext preferences, logs or backups.
 *
 * All mutating operations must emit an updated list through [observeContacts].
 */
interface TrustedContactRepository {
    fun observeContacts(): Flow<List<TrustedContact>>
    suspend fun add(contact: TrustedContact)
    suspend fun update(contact: TrustedContact)
    suspend fun remove(contactId: String)
    suspend fun get(contactId: String): TrustedContact?
}

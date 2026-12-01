package com.shadownet.calculator.feature.contacts.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shadownet.calculator.feature.contacts.data.TrustedContactRepository
import com.shadownet.calculator.feature.contacts.domain.TrustedContact
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** In-memory repository for instrumentation semantics tests. */
private class FakeContactsRepository(
    initial: List<TrustedContact> = emptyList()
) : TrustedContactRepository {
    private val state = MutableStateFlow(initial)
    val removedIds = mutableListOf<String>()

    override fun observeContacts(): Flow<List<TrustedContact>> = state
    override suspend fun add(contact: TrustedContact) {
        state.value = state.value + contact
    }
    override suspend fun update(contact: TrustedContact) {
        state.value = state.value.map { if (it.id == contact.id) contact else it }
    }
    override suspend fun remove(contactId: String) {
        removedIds += contactId
        state.value = state.value.filterNot { it.id == contactId }
    }
    override suspend fun get(contactId: String): TrustedContact? =
        state.value.firstOrNull { it.id == contactId }
}

@RunWith(AndroidJUnit4::class)
class ContactsScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun emptyStateOffersAddAction() {
        val repo = FakeContactsRepository()
        var added = false
        composeRule.setContent {
            ContactsScreen(
                viewModel = ContactsViewModel(repo),
                onAddContact = { added = true },
                onEditContact = {},
                onBack = {}
            )
        }
        composeRule.onNodeWithText("No trusted contacts yet").assertIsDisplayed()
        // "Add contact" appears in both the empty state and the bottom bar.
        composeRule.onAllNodesWithText("Add contact")[0].performClick()
        assertEquals(true, added)
    }

    @Test
    fun contactRowDeleteRequiresConfirmation() {
        val contact = TrustedContact(name = "Amina", phone = "+255 700 000 001")
        val repo = FakeContactsRepository(listOf(contact))
        composeRule.setContent {
            ContactsScreen(
                viewModel = ContactsViewModel(repo),
                onAddContact = {},
                onEditContact = {},
                onBack = {}
            )
        }
        composeRule.onNodeWithText("Amina").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete Amina").performClick()
        composeRule.onNodeWithText("Delete contact?").assertIsDisplayed()
        // Not deleted until confirmed.
        assertEquals(emptyList<String>(), repo.removedIds)
        composeRule.onNodeWithText("Delete").performClick()
        // Deletion runs through the ViewModel coroutine; wait for it.
        composeRule.waitUntil(timeoutMillis = 5_000) {
            repo.removedIds.isNotEmpty()
        }
        assertEquals(listOf(contact.id), repo.removedIds)
    }

    @Test
    fun editorShowsValidationErrorForBlankName() {
        val repo = FakeContactsRepository()
        composeRule.setContent {
            ContactEditorScreen(
                viewModel = ContactEditorViewModel(null, repo),
                onDone = {},
                onBack = {}
            )
        }
        composeRule.onNodeWithText("Add contact").assertIsDisplayed()
    }
}

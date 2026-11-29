package com.shadownet.calculator.feature.resources

import com.shadownet.calculator.feature.resources.data.BundledSupportResourceRepository
import com.shadownet.calculator.feature.resources.domain.SupportResource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportResourcesTest {

    @Test
    fun allResourcesAreDemoLabeled() = runBlocking {
        val resources = BundledSupportResourceRepository().observeResources().first()
        assertTrue(resources.isNotEmpty())
        resources.forEach { r ->
            assertTrue("${r.id} must be demo-only", r.demoOnly)
            assertTrue("${r.id} must be unverified", !r.verified)
        }
    }

    @Test
    fun categoriesAreCovered() = runBlocking {
        val resources = BundledSupportResourceRepository().observeResources().first()
        val cats = resources.map { it.category }.toSet()
        assertTrue(cats.containsAll(SupportResource.Category.entries))
    }

    @Test
    fun disclaimerIsPresentAndExact() {
        assertEquals(
            "Demonstration content only — verify real services before use.",
            BundledSupportResourceRepository.DEMO_DISCLAIMER
        )
    }

    @Test
    fun noRealContactDetailsShipped() = runBlocking {
        val resources = BundledSupportResourceRepository().observeResources().first()
        // No phone-number-like digit sequences may appear in demo content.
        resources.forEach { r ->
            org.junit.Assert.assertFalse(
                "${r.id} contains digits",
                Regex("\\d{3,}").containsMatchIn(r.detail)
            )
        }
    }
}

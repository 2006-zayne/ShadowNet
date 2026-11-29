package com.shadownet.calculator.feature.resources.data

import com.shadownet.calculator.feature.resources.domain.SupportResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Static, bundled [SupportResourceRepository].
 *
 * All entries in this build are demonstration content (`demoOnly = true`,
 * `verified = false`). No real helpline numbers, organizations or availability
 * claims are included because none have been independently verified for this
 * submission. The UI must always display the demonstration disclaimer.
 */
class BundledSupportResourceRepository : SupportResourceRepository {

    override fun observeResources(): Flow<List<SupportResource>> = flowOf(RESOURCES)

    companion object {
        const val DEMO_DISCLAIMER =
            "Demonstration content only — verify real services before use."

        val RESOURCES: List<SupportResource> = listOf(
            SupportResource(
                id = "demo_emergency_services",
                title = "Emergency services (demo)",
                detail = "In a real emergency, contact your local emergency " +
                    "number. This entry is placeholder demonstration content — " +
                    "no number is provided because it has not been verified " +
                    "for your region.",
                category = SupportResource.Category.EMERGENCY,
                verified = false,
                demoOnly = true
            ),
            SupportResource(
                id = "demo_confidential_support",
                title = "Confidential support line (demo)",
                detail = "Demonstration entry for a counselling or support " +
                    "service. No real contact details are shown until a " +
                    "service is verified for the user's region.",
                category = SupportResource.Category.COUNSELLING,
                verified = false,
                demoOnly = true
            ),
            SupportResource(
                id = "demo_legal_aid",
                title = "Legal aid information (demo)",
                detail = "Demonstration entry describing where legal-aid " +
                    "information would appear. Verify real services before " +
                    "relying on any legal guidance.",
                category = SupportResource.Category.LEGAL,
                verified = false,
                demoOnly = true
            ),
            SupportResource(
                id = "demo_safety_planning",
                title = "Personal safety planning (demo)",
                detail = "General demonstration guidance: keep important " +
                    "documents accessible, identify someone you trust, and " +
                    "plan a safe place to go. This is not professional advice.",
                category = SupportResource.Category.GENERAL,
                verified = false,
                demoOnly = true
            )
        )
    }
}

package com.shadownet.calculator.feature.resources.domain

/**
 * A support resource shown to the user.
 *
 * `verified` distinguishes reviewed real-world resources from clearly labeled
 * demonstration content. The submission build ships demonstration content only;
 * real helpline details require verification before display (see foundation doc 07).
 */
data class SupportResource(
    val id: String,
    val title: String,
    val detail: String,
    val category: Category,
    val verified: Boolean,
    val demoOnly: Boolean = !verified
) {
    enum class Category { EMERGENCY, COUNSELLING, LEGAL, GENERAL }
}

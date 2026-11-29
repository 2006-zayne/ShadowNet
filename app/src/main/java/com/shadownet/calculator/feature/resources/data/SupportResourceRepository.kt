package com.shadownet.calculator.feature.resources.data

import com.shadownet.calculator.feature.resources.domain.SupportResource
import kotlinx.coroutines.flow.Flow

/**
 * Source of support resources.
 *
 * Implementation (Agent 05): return a static, bundled list. Every entry must be
 * either `verified = true` with genuinely verified details, or `demoOnly = true`
 * with a label making clear it is demonstration content. Do NOT include real
 * helpline numbers unless verified; when in doubt ship demo content.
 */
interface SupportResourceRepository {
    fun observeResources(): Flow<List<SupportResource>>
}

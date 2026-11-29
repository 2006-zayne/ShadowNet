package com.shadownet.calculator.feature.resources.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.shadownet.calculator.core.designsystem.components.ProtectedWindowEffect
import com.shadownet.calculator.core.designsystem.components.ShadowCard
import com.shadownet.calculator.core.designsystem.components.ShadowEmptyState
import com.shadownet.calculator.core.designsystem.components.ShadowErrorState
import androidx.compose.material.icons.filled.Lock
import com.shadownet.calculator.core.designsystem.components.ShadowLoadingState
import com.shadownet.calculator.core.designsystem.components.ShadowSectionHeader
import com.shadownet.calculator.core.designsystem.theme.LocalThemeMode
import com.shadownet.calculator.core.designsystem.theme.ShadowNetTheme
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.feature.resources.data.BundledSupportResourceRepository
import com.shadownet.calculator.feature.resources.domain.SupportResource

private fun categoryLabel(category: SupportResource.Category): String = when (category) {
    SupportResource.Category.EMERGENCY -> "Emergency"
    SupportResource.Category.COUNSELLING -> "Counselling & support"
    SupportResource.Category.LEGAL -> "Legal"
    SupportResource.Category.GENERAL -> "General"
}

/**
 * Support resources screen (route `resources`).
 *
 * Shows only bundled demonstration content with a visible "Demo content" badge
 * on every entry and the verification disclaimer in the footer. No network
 * access is required or performed.
 *
 * @param viewModel created via [ResourcesViewModel.factory].
 * @param onBack return to the previous destination.
 * @param onLock lock the session and return to the calculator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(
    viewModel: ResourcesViewModel,
    onBack: () -> Unit,
    onLock: (() -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val themeMode = LocalThemeMode.current

    ShadowNetTheme(themeMode = themeMode) {
    ProtectedWindowEffect()

    Scaffold(
        modifier = Modifier.semantics { paneTitle = "Support resources" },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Support resources") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (onLock != null) {
                        IconButton(onClick = onLock) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Lock private space"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> ShadowLoadingState(message = "Loading resources")
            uiState.errorMessage != null ->
                ShadowErrorState(message = uiState.errorMessage!!)
            uiState.resources.isEmpty() -> ShadowEmptyState(
                title = "No resources available",
                message = "Check back later."
            )
            else -> {
                val grouped = uiState.resources.groupBy { it.category }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(ShadowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(ShadowSpacing.sm)
                ) {
                    grouped.forEach { (category, items) ->
                        item(key = "header_$category") {
                            ShadowSectionHeader(title = categoryLabel(category))
                        }
                        items(items, key = { it.id }) { resource ->
                            ResourceCard(resource)
                        }
                    }
                    item(key = "disclaimer") {
                        Text(
                            text = BundledSupportResourceRepository.DEMO_DISCLAIMER,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = ShadowSpacing.sm)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ResourceCard(resource: SupportResource) {
    ShadowCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            androidx.compose.foundation.layout.Row {
                Text(
                    text = resource.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (resource.demoOnly || !resource.verified) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Demo content",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = ShadowSpacing.xs,
                                vertical = ShadowSpacing.xxs
                            )
                        )
                    }
                }
            }
            Text(
                text = resource.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

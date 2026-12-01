package com.shadownet.calculator.feature.evidence.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shadownet.calculator.core.designsystem.components.ShadowMinTouchTarget
import com.shadownet.calculator.core.designsystem.components.ShadowStatusChip
import com.shadownet.calculator.core.designsystem.theme.ShadowSpacing
import com.shadownet.calculator.core.designsystem.theme.ShadowStatusTone
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.IntegrityState
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Generic type icon — no decrypted thumbnails are rendered in lists. */
fun evidenceTypeIcon(type: EvidenceType): ImageVector = when (type) {
    EvidenceType.PHOTO -> Icons.Filled.Image
    EvidenceType.VIDEO -> Icons.Filled.Movie
    EvidenceType.AUDIO -> Icons.Filled.AudioFile
    EvidenceType.DOCUMENT -> Icons.Filled.Description
}

fun evidenceSourceLabel(source: com.shadownet.calculator.feature.evidence.domain.EvidenceSource): String =
    when (source) {
        com.shadownet.calculator.feature.evidence.domain.EvidenceSource.CAPTURE_PHOTO -> "Captured photo"
        com.shadownet.calculator.feature.evidence.domain.EvidenceSource.CAPTURE_VIDEO -> "Captured video"
        com.shadownet.calculator.feature.evidence.domain.EvidenceSource.RECORD_AUDIO -> "Recorded audio"
        com.shadownet.calculator.feature.evidence.domain.EvidenceSource.IMPORT -> "Imported file"
    }

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(Locale.US, bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(Locale.US, bytes / (1024.0 * 1024))
    else -> "%.2f GB".format(Locale.US, bytes / (1024.0 * 1024 * 1024))
}

fun formatDurationMs(ms: Long?): String {
    if (ms == null || ms < 0) return ""
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    val h = m / 60
    return if (h > 0) "%d:%02d:%02d".format(h, m % 60, s) else "%d:%02d".format(m, s)
}

fun formatTimestamp(epochMs: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
        .format(Date(epochMs))

fun integrityChipTone(state: IntegrityState): ShadowStatusTone = when (state) {
    IntegrityState.VERIFIED -> ShadowStatusTone.SUCCESS
    IntegrityState.UNVERIFIED -> ShadowStatusTone.NEUTRAL
    IntegrityState.FAILED, IntegrityState.UNAVAILABLE -> ShadowStatusTone.DANGER
}

/** One inventory row: type icon, title, metadata line, integrity chip. */
@Composable
fun EvidenceRow(
    item: EvidenceItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ShadowMinTouchTarget)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    append(item.title)
                    append(". ").append(evidenceSourceLabel(item.source))
                    append(". ").append(formatBytes(item.encryptedSizeBytes))
                    item.durationMs?.let { append(". Duration ").append(formatDurationMs(it)) }
                    append(". Integrity: ").append(item.integrity.label)
                }
                role = Role.Button
            }
            .padding(vertical = ShadowSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = evidenceTypeIcon(item.type),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp)
        )
        Spacer(modifier = Modifier.width(ShadowSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(evidenceSourceLabel(item.source))
                    append(" · ").append(formatBytes(item.encryptedSizeBytes))
                    item.durationMs?.let { append(" · ").append(formatDurationMs(it)) }
                    append(" · ").append(formatTimestamp(item.eventAtEpochMs))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(ShadowSpacing.sm))
        ShadowStatusChip(label = item.integrity.label, tone = integrityChipTone(item.integrity))
    }
}

package com.shadownet.calculator.feature.evidence.data

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import java.io.InputStream

/** Probed characteristics of an imported file, used to fill evidence metadata. */
data class ProbedMediaInfo(
    val type: EvidenceType,
    val mimeType: String,
    val displayName: String?,
    val sizeBytes: Long?,
    val durationMs: Long?,
    val widthPx: Int?,
    val heightPx: Int?,
    val sourceTimestampEpochMs: Long?
)

/**
 * Best-effort content probing for imports. Validates actual characteristics
 * (MIME from ContentResolver, dimensions/duration via retriever or bitmap
 * bounds) rather than trusting the filename extension. Never throws; unknown
 * fields stay null.
 */
object MediaProbe {

    fun probe(context: Context, uri: Uri): ProbedMediaInfo {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val displayName = runCatching {
            resolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull()
        val size = runCatching {
            resolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst() && !c.isNull(idx)) c.getLong(idx) else null
            }
        }.getOrNull()

        val type = when {
            mime.startsWith("image/") -> EvidenceType.PHOTO
            mime.startsWith("video/") -> EvidenceType.VIDEO
            mime.startsWith("audio/") -> EvidenceType.AUDIO
            else -> EvidenceType.DOCUMENT
        }

        var duration: Long? = null
        var width: Int? = null
        var height: Int? = null
        var timestamp: Long? = null

        if (type == EvidenceType.PHOTO) {
            runCatching {
                resolver.openInputStream(uri)?.use { probeImageBounds(it) }
            }.getOrNull()?.let { (w, h) -> width = w; height = h }
        } else if (type == EvidenceType.VIDEO || type == EvidenceType.AUDIO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    // METADATA_KEY_DURATION is already in milliseconds.
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.let { duration = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()?.let { width = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()?.let { height = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                        ?.toLongOrNull()?.let { timestamp = it }
                } finally {
                    retriever.release()
                }
            }
        }

        return ProbedMediaInfo(type, mime, displayName, size, duration, width, height, timestamp)
    }

    private fun probeImageBounds(input: InputStream): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(input, null, opts)
        return if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth to opts.outHeight
        } else {
            null
        }
    }
}

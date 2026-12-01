package com.shadownet.calculator.feature.evidence.data

import com.shadownet.calculator.feature.alerts.data.MiniJson
import com.shadownet.calculator.feature.alerts.data.asJsonList
import com.shadownet.calculator.feature.alerts.data.asJsonMap
import com.shadownet.calculator.feature.alerts.data.jsonStr
import com.shadownet.calculator.feature.evidence.domain.EvidenceItem
import com.shadownet.calculator.feature.evidence.domain.EvidenceSource
import com.shadownet.calculator.feature.evidence.domain.EvidenceType
import com.shadownet.calculator.feature.evidence.domain.IntegrityState

/**
 * JSON codec for the encrypted evidence index. Serialized output is stored via
 * [com.shadownet.calculator.core.security.SecureStore], so titles, descriptions
 * and original filenames are AES-256-GCM encrypted at rest. Uses the shared
 * internal MiniJson codec (same module) — no new dependency.
 */
internal object EvidenceJsonCodec {

    fun encode(items: List<EvidenceItem>): String = MiniJson.encode(
        items.map { e ->
            buildMap<String, Any?> {
                put("id", e.id)
                put("type", e.type.storedValue)
                put("source", e.source.storedValue)
                put("title", e.title)
                put("description", e.description)
                put("originalFileName", e.originalFileName)
                put("mimeType", e.mimeType)
                put("eventAtEpochMs", e.eventAtEpochMs)
                put("storedAtEpochMs", e.storedAtEpochMs)
                put("sourceTimestampEpochMs", e.sourceTimestampEpochMs)
                put("sizeBytes", e.sizeBytes)
                put("encryptedSizeBytes", e.encryptedSizeBytes)
                put("durationMs", e.durationMs)
                put("widthPx", e.widthPx)
                put("heightPx", e.heightPx)
                put("contentSha256Hex", e.contentSha256Hex)
                put("formatVersion", e.formatVersion)
                put("integrity", e.integrity.storedValue)
                put("journalEntryIds", e.journalEntryIds)
            }
        }
    )

    fun decode(json: String?): List<EvidenceItem> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val parsed = MiniJson.parse(json).asJsonList()
            parsed.mapNotNull { it.asJsonMap().toItem() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun Map<String, Any?>.toItem(): EvidenceItem? = try {
        EvidenceItem(
            id = jsonStr("id"),
            type = EvidenceType.fromStored(this["type"] as? String),
            source = EvidenceSource.fromStored(this["source"] as? String),
            title = this["title"] as? String ?: "",
            description = this["description"] as? String ?: "",
            originalFileName = this["originalFileName"] as? String,
            mimeType = this["mimeType"] as? String ?: "application/octet-stream",
            eventAtEpochMs = (this["eventAtEpochMs"] as? Number)?.toLong() ?: 0L,
            storedAtEpochMs = (this["storedAtEpochMs"] as? Number)?.toLong() ?: 0L,
            sourceTimestampEpochMs = (this["sourceTimestampEpochMs"] as? Number)?.toLong(),
            sizeBytes = (this["sizeBytes"] as? Number)?.toLong() ?: 0L,
            encryptedSizeBytes = (this["encryptedSizeBytes"] as? Number)?.toLong() ?: 0L,
            durationMs = (this["durationMs"] as? Number)?.toLong(),
            widthPx = (this["widthPx"] as? Number)?.toInt(),
            heightPx = (this["heightPx"] as? Number)?.toInt(),
            contentSha256Hex = this["contentSha256Hex"] as? String ?: "",
            formatVersion = (this["formatVersion"] as? Number)?.toInt()
                ?: EvidenceItem.FORMAT_VERSION,
            integrity = IntegrityState.fromStored(this["integrity"] as? String),
            journalEntryIds = (this["journalEntryIds"] as? List<*>)
                ?.filterIsInstance<String>() ?: emptyList()
        )
    } catch (_: Exception) {
        null
    }
}

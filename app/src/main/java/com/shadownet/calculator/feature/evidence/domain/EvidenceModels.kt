package com.shadownet.calculator.feature.evidence.domain

import java.util.UUID

/** Broad evidence category used for icons, filtering and storage reporting. */
enum class EvidenceType(val storedValue: String) {
    PHOTO("photo"),
    VIDEO("video"),
    AUDIO("audio"),
    DOCUMENT("document");

    companion object {
        fun fromStored(value: String?): EvidenceType =
            entries.firstOrNull { it.storedValue == value } ?: DOCUMENT
    }
}

/** How the plaintext content entered the vault. */
enum class EvidenceSource(val storedValue: String) {
    CAPTURE_PHOTO("capture_photo"),
    CAPTURE_VIDEO("capture_video"),
    RECORD_AUDIO("record_audio"),
    IMPORT("import");

    companion object {
        fun fromStored(value: String?): EvidenceSource =
            entries.firstOrNull { it.storedValue == value } ?: IMPORT
    }
}

/**
 * Integrity state of the stored ciphertext relative to the recorded SHA-256
 * reference digest. [VERIFIED] means a full authenticated decrypt-and-hash
 * pass succeeded; it proves consistency with the stored reference, NOT the
 * truth of the recorded event.
 */
enum class IntegrityState(val storedValue: String, val label: String) {
    UNVERIFIED("unverified", "Not yet verified"),
    VERIFIED("verified", "Integrity verified"),
    FAILED("failed", "Verification failed"),
    UNAVAILABLE("unavailable", "Evidence unavailable");

    companion object {
        fun fromStored(value: String?): IntegrityState =
            entries.firstOrNull { it.storedValue == value } ?: UNVERIFIED
    }
}

/**
 * One encrypted evidence item. All fields are persisted inside the encrypted
 * SecureStore index, so titles, descriptions and original filenames are never
 * stored in plaintext.
 *
 * [contentSha256Hex] is the SHA-256 of the original plaintext bytes, computed
 * during the atomic seal operation. [encryptedSizeBytes] is the on-disk size of
 * the container (slightly larger than [sizeBytes] due to per-chunk tags).
 */
data class EvidenceItem(
    val id: String = UUID.randomUUID().toString(),
    val type: EvidenceType,
    val source: EvidenceSource,
    val title: String,
    val description: String = "",
    val originalFileName: String? = null,
    val mimeType: String,
    /** Wall-clock time the content was captured/recorded/imported (ms). */
    val eventAtEpochMs: Long,
    /** Wall-clock time the item was committed to the vault (ms). */
    val storedAtEpochMs: Long = System.currentTimeMillis(),
    /** Original-source timestamp for imports when the provider supplied one (ms), else null. */
    val sourceTimestampEpochMs: Long? = null,
    val sizeBytes: Long,
    val encryptedSizeBytes: Long,
    val durationMs: Long? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val contentSha256Hex: String,
    val formatVersion: Int = EvidenceItem.FORMAT_VERSION,
    val integrity: IntegrityState = IntegrityState.UNVERIFIED,
    /** IDs of incident-journal entries this item is attached to. */
    val journalEntryIds: List<String> = emptyList()
) {
    companion object {
        const val FORMAT_VERSION = 1
        const val MAX_TITLE_LENGTH = 120
        const val MAX_DESCRIPTION_LENGTH = 2_000
        const val MAX_IMPORT_BYTES = 2L * 1024 * 1024 * 1024 // 2 GiB safety bound
    }
}

/** Aggregate storage statistics for the vault. */
data class EvidenceUsage(
    val itemCount: Int = 0,
    val encryptedBytes: Long = 0,
    val plaintextBytes: Long = 0,
    val byType: Map<EvidenceType, Long> = emptyMap(),
    val freeBytes: Long = 0
)

/** Result of an explicit integrity verification pass. */
enum class IntegrityVerification {
    VERIFIED,
    FAILED,
    UNAVAILABLE
}

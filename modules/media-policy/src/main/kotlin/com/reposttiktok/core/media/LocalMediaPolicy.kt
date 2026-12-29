package com.reposttiktok.core.media

import java.util.Locale

/**
 * Validates metadata for a user-selected local video before preview/share.
 *
 * This is a product-level guard, not a malware scanner or codec validator. The caller must
 * still use Android's picker/SAF, inspect the media with platform APIs, and handle decode errors.
 * Unknown file size is rejected so a provider returning incomplete metadata cannot bypass limits.
 */
class LocalMediaPolicy(
    private val maxSizeBytes: Long = DEFAULT_MAX_SIZE_BYTES,
    private val maxDurationMs: Long = DEFAULT_MAX_DURATION_MS,
    private val allowedMimeTypes: Set<String> = DEFAULT_ALLOWED_MIME_TYPES
) {
    private val normalizedAllowedMimeTypes = allowedMimeTypes
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()

    init {
        require(maxSizeBytes > 0) { "maxSizeBytes must be positive" }
        require(maxDurationMs > 0) { "maxDurationMs must be positive" }
        require(normalizedAllowedMimeTypes.isNotEmpty()) { "allowedMimeTypes must not be empty" }
    }

    fun validate(media: LocalVideoFacts): Decision {
        if (media.mimeType.isNullOrBlank()) return Decision.Rejected(Reason.MIME_UNKNOWN)
        val mime = media.mimeType.substringBefore(';').trim().lowercase(Locale.ROOT)
        if (mime !in normalizedAllowedMimeTypes) return Decision.Rejected(Reason.UNSUPPORTED_FORMAT)
        if (media.sizeBytes == null) return Decision.Rejected(Reason.SIZE_UNKNOWN)
        if (media.sizeBytes <= 0) return Decision.Rejected(Reason.EMPTY_FILE)
        if (media.sizeBytes > maxSizeBytes) return Decision.Rejected(Reason.FILE_TOO_LARGE)
        if (media.durationMs == null || media.durationMs <= 0) return Decision.Rejected(Reason.INVALID_DURATION)
        if (media.durationMs > maxDurationMs) return Decision.Rejected(Reason.VIDEO_TOO_LONG)
        if (media.width == null || media.height == null || media.width <= 0 || media.height <= 0) {
            return Decision.Rejected(Reason.INVALID_DIMENSIONS)
        }
        return Decision.Accepted
    }

    companion object {
        const val DEFAULT_MAX_SIZE_BYTES = 1_073_741_824L // 1 GiB
        const val DEFAULT_MAX_DURATION_MS = 600_000L // 10 minutes
        val DEFAULT_ALLOWED_MIME_TYPES = setOf(
            "video/mp4",
            "video/quicktime",
            "video/webm",
            "video/3gpp",
            "video/3gpp2",
            "video/x-matroska",
            "video/mpeg"
        )
    }
}

data class LocalVideoFacts(
    val mimeType: String?,
    val sizeBytes: Long?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?
)

sealed interface Decision {
    data object Accepted : Decision
    data class Rejected(val reason: Reason) : Decision
}

enum class Reason {
    MIME_UNKNOWN,
    UNSUPPORTED_FORMAT,
    SIZE_UNKNOWN,
    EMPTY_FILE,
    FILE_TOO_LARGE,
    INVALID_DURATION,
    VIDEO_TOO_LONG,
    INVALID_DIMENSIONS
}

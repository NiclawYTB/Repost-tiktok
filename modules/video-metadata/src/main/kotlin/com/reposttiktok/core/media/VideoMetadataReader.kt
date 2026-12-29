package com.reposttiktok.core.media

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads metadata for a user-selected local video URI.
 * Does not download, modify, transcode, or upload media.
 */
class VideoMetadataReader(private val context: Context) {
    suspend fun read(uri: Uri): MetadataResult = withContext(Dispatchers.IO) {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT && uri.scheme != ContentResolver.SCHEME_FILE) {
            return@withContext MetadataResult.Error(MetadataError.UNSUPPORTED_URI_SCHEME)
        }

        val resolver = context.contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: uri.lastPathSegment ?: "video"
        val sizeBytes = querySize(resolver, uri)

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val mimeType = resolver.getType(uri)

            if (durationMs == null || durationMs <= 0L || width == null || height == null || width <= 0 || height <= 0) {
                return@withContext MetadataResult.Error(MetadataError.MISSING_OR_INVALID_METADATA)
            }

            val displayWidth = if (rotation == 90 || rotation == 270) height else width
            val displayHeight = if (rotation == 90 || rotation == 270) width else height

            MetadataResult.Ready(
                VideoMetadata(
                    uri = uri,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    encodedWidth = width,
                    encodedHeight = height,
                    displayWidth = displayWidth,
                    displayHeight = displayHeight,
                    rotationDegrees = rotation
                )
            )
        } catch (_: SecurityException) {
            MetadataResult.Error(MetadataError.ACCESS_DENIED)
        } catch (_: IllegalArgumentException) {
            MetadataResult.Error(MetadataError.UNREADABLE_OR_UNSUPPORTED_MEDIA)
        } catch (_: RuntimeException) {
            MetadataResult.Error(MetadataError.UNREADABLE_OR_UNSUPPORTED_MEDIA)
        } finally {
            try { retriever.release() } catch (_: RuntimeException) { /* best-effort cleanup */ }
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? =
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            }
        } catch (_: SecurityException) { null }

    private fun querySize(resolver: ContentResolver, uri: Uri): Long? =
        try {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (index >= 0) cursor.getLong(index).takeIf { it >= 0L } else null
                } else null
            }
        } catch (_: SecurityException) { null }
}

data class VideoMetadata(
    val uri: Uri,
    val displayName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val durationMs: Long,
    val encodedWidth: Int,
    val encodedHeight: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val rotationDegrees: Int
) {
    val resolutionLabel: String get() = "${displayWidth}×${displayHeight}"
    val durationSeconds: Long get() = durationMs / 1_000L
    val fileSizeLabel: String get() = sizeBytes?.let(::formatBytes) ?: "Unknown size"

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1_000L) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = -1
        do {
            value /= 1_000.0
            unit++
        } while (value >= 1_000.0 && unit < units.lastIndex)
        return "%.1f %s".format(java.util.Locale.ROOT, value, units[unit])
    }
}

sealed interface MetadataResult {
    data class Ready(val metadata: VideoMetadata) : MetadataResult
    data class Error(val reason: MetadataError) : MetadataResult
}

enum class MetadataError {
    UNSUPPORTED_URI_SCHEME,
    ACCESS_DENIED,
    UNREADABLE_OR_UNSUPPORTED_MEDIA,
    MISSING_OR_INVALID_METADATA
}

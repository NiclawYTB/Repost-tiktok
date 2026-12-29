package com.niclaw.reposttiktok

import android.content.ContentResolver
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns

data class VideoMetadata(
    val displayName: String,
    val sizeBytes: Long?,
    val durationMs: Long?,
    val width: Int?,
    val height: Int?,
    val mimeType: String?
) {
    val sizeLabel: String get() = sizeBytes?.let { "%.1f MB".format(it / 1_048_576.0) } ?: "Taille inconnue"
    val durationLabel: String get() = durationMs?.let {
        val totalSeconds = it / 1000
        "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    } ?: "Durée inconnue"
    val resolutionLabel: String get() = if (width != null && height != null) "${width} × ${height}" else "Résolution inconnue"
}

object VideoMetadataReader {
    fun read(resolver: ContentResolver, uri: Uri): VideoMetadata {
        val name = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull() ?: "Vidéo sélectionnée"
        val size = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) it.getLong(0).takeIf { value -> value >= 0 } else null
            }
        }.getOrNull()
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val media = MediaMetadataRetriever()
        val details = runCatching {
            resolver.openFileDescriptor(uri, "r")?.use { descriptor ->
                media.setDataSource(descriptor.fileDescriptor)
                val duration = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val width = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                val height = media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                Triple(duration, width, height)
            }
        }.getOrNull()
        runCatching { media.release() }
        return VideoMetadata(name, size, details?.first, details?.second, details?.third, mime)
    }
}

package com.niclaw.reposttiktok

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Read-only access to downloaded videos, for the app the user shares them with. */
class VideoProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri) = "video/mp4"

    override fun query(uri: Uri, columns: Array<String>?, selection: String?, args: Array<String>?, order: String?): Cursor {
        val file = find(uri)
        val names = (columns ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
            .filter { it == OpenableColumns.DISPLAY_NAME || it == OpenableColumns.SIZE }
        val cursor = MatrixCursor(names.toTypedArray(), 1)
        if (file != null) cursor.addRow(names.map { if (it == OpenableColumns.SIZE) file.length() else file.name })
        return cursor
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Read only")
        return ParcelFileDescriptor.open(find(uri) ?: throw FileNotFoundException(), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    /** Only names actually present in the folder match, so a crafted path cannot leave it. */
    private fun find(uri: Uri): File? = context?.let { c -> folder(c).listFiles()?.firstOrNull { it.name == uri.lastPathSegment } }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        fun folder(c: Context) = File(c.cacheDir, "imports").apply { mkdirs() }
        fun uriFor(file: File): Uri = Uri.Builder().scheme("content").authority("com.niclaw.reposttiktok.files").appendPath(file.name).build()
    }
}

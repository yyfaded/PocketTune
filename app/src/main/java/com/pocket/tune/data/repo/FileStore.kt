package com.pocket.tune.data.repo

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream

class FileStore(private val context: Context) {

    val musicDir: File get() = File(context.filesDir, "music").apply { mkdirs() }
    val artDir: File get() = File(context.filesDir, "art").apply { mkdirs() }

    fun newAudioFile(displayName: String): File {
        val base = displayName.substringBeforeLast('.')
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { "audio" }
        val ext = displayName.substringAfterLast('.', "bin").lowercase()
        return File(musicDir, "${base}_${System.currentTimeMillis()}.$ext")
    }

    fun newArtFile(): File = File(artDir, "art_${System.currentTimeMillis()}.jpg")

    fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return null
    }

    fun copyStream(uri: Uri, target: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { output -> input.copyTo(output) }
        } ?: throw IllegalStateException("无法读取所选文件")
    }

    /** 只允许删除应用私有目录内的文件，避免误删外部内容。 */
    fun deleteQuiet(path: String?) {
        if (path.isNullOrBlank()) return
        val f = File(path)
        if (f.exists() && f.absolutePath.startsWith(context.filesDir.absolutePath)) {
            f.delete()
        }
    }
}

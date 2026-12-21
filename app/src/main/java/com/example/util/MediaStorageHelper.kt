package com.example.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object MediaStorageHelper {
    suspend fun copyUriToPrivateMedia(context: Context, uri: Uri, prefix: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
                val fileName = "${prefix}_${UUID.randomUUID().toString().take(8)}.jpg"
                val destFile = File(mediaDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext null
                destFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    fun getExportCacheFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, fileName)
    }
}

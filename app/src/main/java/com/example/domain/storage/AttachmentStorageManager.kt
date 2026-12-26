package com.example.domain.storage

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object AttachmentStorageManager {

    private const val ATTACHMENTS_DIR = "attachments"
    private const val MAX_IMAGE_BYTES = 25L * 1024L * 1024L // 25 MB safety cap

    /**
     * Copies a user-picked image URI into app-private internal storage so it remains
     * accessible after app restarts without needing persistent external permissions.
     */
    suspend fun copyAttachmentToInternalStorage(
        context: Context,
        sourceUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var destFile: File? = null
        try {
            val dir = File(appContext.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val ext = when (appContext.contentResolver.getType(sourceUri)?.lowercase()) {
                "image/png" -> ".png"
                "image/webp" -> ".webp"
                else -> ".jpg"
            }
            val uniqueToken = UUID.randomUUID().toString().take(8)
            val targetFile = File(dir, "txn_img_${System.currentTimeMillis()}_${uniqueToken}$ext")
            destFile = targetFile

            var totalBytes = 0L
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_IMAGE_BYTES) {
                            output.close()
                            targetFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: run {
                targetFile.delete()
                return@withContext null
            }

            if (totalBytes <= 0L) {
                targetFile.delete()
                return@withContext null
            }

            Uri.fromFile(targetFile).toString()
        } catch (_: Throwable) {
            destFile?.delete()
            null
        }
    }

    /**
     * Resolves a stored attachment URI string (either internal file:// or legacy content://)
     * into a Uri suitable for rendering/decoding.
     */
    fun resolveUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(raw)
            if (uri.scheme == "file" || uri.scheme == "content") uri else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Deletes an internal app-private attachment file strictly confined to filesDir/attachments/.
     * Safely ignores external content:// URIs or null/blank values.
     */
    fun deleteAttachmentIfInternal(context: Context, rawUri: String?) {
        if (rawUri.isNullOrBlank()) return
        try {
            val uri = Uri.parse(rawUri)
            if (uri.scheme != "file") return
            val path = uri.path ?: return
            val target = File(path)
            val attachmentsDir = File(context.filesDir, ATTACHMENTS_DIR)
            if (target.isFile &&
                target.canonicalPath.startsWith(attachmentsDir.canonicalPath + File.separator)
            ) {
                target.delete()
            }
        } catch (_: Exception) { }
    }
}

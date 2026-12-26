package com.example.domain.storage

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object AttachmentStorageManager {

    private const val ATTACHMENTS_DIR = "attachments"
    private const val CAMERA_CACHE_DIR = "camera_captures"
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
            val file = File(dir, "txn_img_${System.currentTimeMillis()}_${uniqueToken}$ext")
            destFile = file

            var totalBytes = 0L
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(file).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > MAX_IMAGE_BYTES) {
                            file.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: return@withContext null

            if (totalBytes <= 0L) {
                file.delete()
                return@withContext null
            }

            Uri.fromFile(file).toString()
        } catch (_: Throwable) {
            try {
                destFile?.delete()
            } catch (_: Throwable) { }
            null
        }
    }

    /**
     * Saves an in-app rendered receipt slip or sketch Bitmap directly into internal attachments storage.
     */
    suspend fun saveBitmapToInternalStorage(
        context: Context,
        bitmap: Bitmap
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var destFile: File? = null
        try {
            val dir = File(appContext.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val uniqueToken = UUID.randomUUID().toString().take(8)
            val file = File(dir, "txn_receipt_${System.currentTimeMillis()}_${uniqueToken}.png")
            destFile = file
            FileOutputStream(file).use { output ->
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
                output.flush()
                if (!ok) {
                    file.delete()
                    return@withContext null
                }
            }
            if (file.length() <= 0L) {
                file.delete()
                return@withContext null
            }
            Uri.fromFile(file).toString()
        } catch (_: Throwable) {
            try {
                destFile?.delete()
            } catch (_: Throwable) { }
            null
        }
    }

    /**
     * Creates a temporary File + FileProvider content URI in cacheDir/camera_captures/
     * for zero-permission TakePicture camera capture.
     */
    fun createCameraCaptureDestination(context: Context): Pair<File, Uri>? {
        return try {
            val appContext = context.applicationContext
            val dir = File(appContext.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
            val uniqueToken = UUID.randomUUID().toString().take(8)
            val file = File(dir, "cam_${System.currentTimeMillis()}_${uniqueToken}.jpg")
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            file to uri
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Returns recently saved internal receipt/photo attachment URIs (newest first).
     */
    suspend fun listSavedAttachmentUris(
        context: Context,
        limit: Int = 12
    ): List<String> = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.applicationContext.filesDir, ATTACHMENTS_DIR)
            if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
            dir.listFiles()
                ?.filter { it.isFile && it.length() > 0L }
                ?.sortedByDescending { it.lastModified() }
                ?.take(limit)
                ?.map { Uri.fromFile(it).toString() }
                ?: emptyList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun deleteTempFileSafe(file: File?) {
        if (file == null) return
        try {
            if (file.exists()) file.delete()
        } catch (_: Throwable) { }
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

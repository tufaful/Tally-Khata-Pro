package com.example.domain.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.example.domain.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.util.UUID

enum class DecodeErrorReason {
    INVALID_URI,
    MISSING_FILE,
    PERMISSION_DENIED,
    CORRUPTED_OR_UNSUPPORTED,
    UNKNOWN
}

sealed interface AttachmentDecodeResult {
    data class Success(val bitmap: Bitmap) : AttachmentDecodeResult
    data class Failure(val reason: DecodeErrorReason) : AttachmentDecodeResult
}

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
            val ext = extensionForMimeType(appContext.contentResolver.getType(sourceUri))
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

    private fun extensionForMimeType(mimeType: String?): String = when (mimeType?.lowercase()) {
        "image/png" -> ".png"
        "image/webp" -> ".webp"
        "image/heic" -> ".heic"
        "image/heif" -> ".heif"
        "image/avif" -> ".avif"
        "image/gif" -> ".gif"
        "image/bmp", "image/x-ms-bmp" -> ".bmp"
        else -> ".jpg"
    }

    fun mimeTypeForUri(context: Context, uriString: String?): String {
        val uri = resolveUri(uriString) ?: return "image/*"
        if (uri.scheme == "content") {
            context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") }?.let { return it }
        }
        val path = uri.path?.lowercase() ?: return "image/*"
        return when {
            path.endsWith(".png") -> "image/png"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".heic") -> "image/heic"
            path.endsWith(".heif") -> "image/heif"
            path.endsWith(".avif") -> "image/avif"
            path.endsWith(".gif") -> "image/gif"
            path.endsWith(".bmp") -> "image/bmp"
            path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
            else -> "image/*"
        }
    }

    /**
     * Resolves a stored attachment URI string (either internal file:// or legacy content://)
     * into a Uri suitable for rendering/decoding.
     */
    fun resolveUri(raw: String?): Uri? {
        if (raw.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(raw.trim())
            if (uri.scheme == "file" || uri.scheme == "content") uri else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves a file:// URI to a readable File, falling back safely to filesDir/attachments/<name>
     * when a stored path references an older app data directory prefix.
     */
    fun resolveLocalFile(context: Context, uri: Uri): File? {
        if (uri.scheme != "file") return null
        val path = uri.path ?: return null
        val direct = File(path)
        if (direct.exists() && direct.isFile && direct.canRead()) {
            return direct
        }
        val fileName = direct.name
        if (fileName.isNotBlank() && !fileName.contains("..")) {
            val attachmentsDir = File(context.applicationContext.filesDir, ATTACHMENTS_DIR)
            val relocated = File(attachmentsDir, fileName)
            if (SecurityUtils.isFileInsideDirectory(relocated, attachmentsDir) &&
                relocated.exists() && relocated.isFile && relocated.canRead()
            ) {
                return relocated
            }
        }
        return null
    }

    /**
     * Decodes an attached receipt image into a software Bitmap suitable for both Compose Image
     * and Canvas PDF rendering.
     *
     * Uses ImageDecoder on API 28+ (supporting HEIC/HEIF/AVIF/WebP/PNG/JPEG and automatic EXIF
     * orientation) and falls back cleanly to BitmapFactory + ExifInterface on older devices
     * or when a decoder does not support a specific source.
     */
    fun decodeAttachmentBitmap(
        context: Context,
        uriString: String?,
        maxDimensionPx: Int = 1024
    ): AttachmentDecodeResult {
        val appContext = context.applicationContext
        val uri = resolveUri(uriString)
            ?: return AttachmentDecodeResult.Failure(DecodeErrorReason.INVALID_URI)
        val safeMaxDimension = maxDimensionPx.coerceAtLeast(64)

        val localFile = if (uri.scheme == "file") {
            val file = resolveLocalFile(appContext, uri)
                ?: return AttachmentDecodeResult.Failure(DecodeErrorReason.MISSING_FILE)
            if (file.length() <= 0L) {
                return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
            }
            file
        } else {
            null
        }

        // Primary path on API 28+: ImageDecoder handles HEIC/HEIF/AVIF/WebP and EXIF orientation natively.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = tryDecodeWithImageDecoder(appContext, uri, localFile, safeMaxDimension)
            if (decoded != null && !decoded.isRecycled) {
                return AttachmentDecodeResult.Success(decoded)
            }
        }

        // Fallback path (API 24-27 and any ImageDecoder fallback): BitmapFactory + ExifInterface.
        return decodeWithBitmapFactory(appContext, uri, localFile, safeMaxDimension)
    }

    private fun tryDecodeWithImageDecoder(
        context: Context,
        uri: Uri,
        localFile: File?,
        maxDimensionPx: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val source = if (localFile != null) {
                ImageDecoder.createSource(localFile)
            } else {
                ImageDecoder.createSource(context.contentResolver, uri)
            }
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val srcWidth = info.size.width
                val srcHeight = info.size.height
                val largestSide = maxOf(srcWidth, srcHeight)
                if (largestSide > maxDimensionPx && srcWidth > 0 && srcHeight > 0) {
                    val scale = maxDimensionPx.toFloat() / largestSide.toFloat()
                    val targetW = (srcWidth * scale).toInt().coerceAtLeast(1)
                    val targetH = (srcHeight * scale).toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeWithBitmapFactory(
        context: Context,
        uri: Uri,
        localFile: File?,
        maxDimensionPx: Int
    ): AttachmentDecodeResult {
        return try {
            if (localFile != null) {
                decodeLocalFileWithBitmapFactory(localFile, maxDimensionPx)
            } else {
                // Single-pass read avoids failures from one-shot/non-seekable content:// streams.
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    readBytesCapped(input, MAX_IMAGE_BYTES)
                } ?: return AttachmentDecodeResult.Failure(DecodeErrorReason.MISSING_FILE)
                if (bytes.isEmpty()) {
                    return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
                }
                decodeBytesWithBitmapFactory(bytes, maxDimensionPx)
            }
        } catch (_: SecurityException) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.PERMISSION_DENIED)
        } catch (_: FileNotFoundException) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.MISSING_FILE)
        } catch (_: OutOfMemoryError) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
        } catch (_: Throwable) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.UNKNOWN)
        }
    }

    private fun readBytesCapped(input: java.io.InputStream, maxBytes: Long): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeLocalFileWithBitmapFactory(
        localFile: File,
        maxDimensionPx: Int
    ): AttachmentDecodeResult {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(localFile.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimensionPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(localFile.absolutePath, decodeOpts)
            ?: return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)

        val orientation = try {
            ExifInterface(localFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val rotated = applyExifOrientation(decoded, orientation)
        return if (rotated.isRecycled) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
        } else {
            AttachmentDecodeResult.Success(rotated)
        }
    }

    private fun decodeBytesWithBitmapFactory(
        bytes: ByteArray,
        maxDimensionPx: Int
    ): AttachmentDecodeResult {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimensionPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: return AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)

        val orientation = try {
            bytes.inputStream().use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val rotated = applyExifOrientation(decoded, orientation)
        return if (rotated.isRecycled) {
            AttachmentDecodeResult.Failure(DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED)
        } else {
            AttachmentDecodeResult.Success(rotated)
        }
    }

    private fun computeSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var sampleSize = 1
        while (sampleSize < 1024 && (width / sampleSize > maxDimensionPx || height / sampleSize > maxDimensionPx)) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            val result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (result !== bitmap) bitmap.recycle()
            result
        } catch (_: Throwable) {
            bitmap
        }
    }

    /**
     * Converts an internal app-private file:// attachment into a FileProvider content:// URI
     * suitable for zero-permission external viewing via ACTION_VIEW.
     */
    fun getShareableUri(context: Context, rawUri: String?): Uri? {
        val uri = resolveUri(rawUri) ?: return null
        return if (uri.scheme == "file") {
            val localFile = resolveLocalFile(context, uri) ?: return null
            val attachmentsDir = File(context.applicationContext.filesDir, ATTACHMENTS_DIR)
            if (!SecurityUtils.isFileInsideDirectory(localFile, attachmentsDir)) return null
            try {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    localFile
                )
            } catch (_: Throwable) {
                null
            }
        } else {
            uri
        }
    }

    fun openAttachmentExternally(
        context: Context,
        rawUri: String?,
        isBangla: Boolean
    ): Boolean {
        val shareUri = getShareableUri(context, rawUri) ?: return false
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(shareUri, mimeTypeForUri(context, rawUri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                viewIntent,
                if (isBangla) "ছবি খুলুন" else "Open photo"
            )
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Throwable) {
            false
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

package com.example.ui.common

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.storage.AttachmentStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

sealed interface AttachmentBitmapState {
    data object Loading : AttachmentBitmapState
    data class Loaded(val bitmap: Bitmap) : AttachmentBitmapState
    data object Error : AttachmentBitmapState
}

@Composable
fun rememberSafeImagePicker(
    isBangla: Boolean,
    onUnavailable: (() -> Unit)? = null,
    onImageSaved: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val savedUri = AttachmentStorageManager.copyAttachmentToInternalStorage(context, uri)
            if (savedUri != null) {
                onImageSaved(savedUri)
            } else {
                Toast.makeText(
                    context,
                    if (isBangla) "ছবি সংরক্ষণ করা যায়নি" else "Could not save photo",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> handlePickedUri(uri) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedUri(uri) }

    val intentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
                ?: result.data?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            handlePickedUri(uri)
        }
    }

    return {
        fun tryLaunch(action: () -> Unit): Boolean = try {
            action()
            true
        } catch (_: Throwable) {
            false
        }

        val launched =
            tryLaunch {
                if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)) {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } else {
                    throw IllegalStateException("PhotoPicker unavailable")
                }
            } ||
            tryLaunch {
                getContentLauncher.launch("image/*")
            } ||
            tryLaunch {
                intentPickerLauncher.launch(
                    Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            } ||
            tryLaunch {
                intentPickerLauncher.launch(
                    Intent(Intent.ACTION_PICK).apply {
                        setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            } ||
            tryLaunch {
                intentPickerLauncher.launch(
                    Intent(Intent.ACTION_PICK).apply {
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            } ||
            tryLaunch {
                intentPickerLauncher.launch(
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "image/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            } ||
            tryLaunch {
                openDocumentLauncher.launch(arrayOf("image/*"))
            } ||
            tryLaunch {
                intentPickerLauncher.launch(
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "*/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            }

        if (!launched) {
            if (onUnavailable != null) {
                onUnavailable()
            } else {
                Toast.makeText(
                    context,
                    if (isBangla) "ছবি বাছাই করার কোনো অ্যাপ পাওয়া যায়নি" else "No gallery or photo picker app available",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

@Composable
fun rememberDecodedAttachmentState(uriString: String?, maxDimensionPx: Int = 512): AttachmentBitmapState {
    val context = LocalContext.current
    val safeMaxPx = maxDimensionPx.coerceAtLeast(64)
    val state by produceState<AttachmentBitmapState>(
        initialValue = AttachmentBitmapState.Loading,
        uriString,
        safeMaxPx
    ) {
        value = AttachmentBitmapState.Loading
        value = withContext(Dispatchers.IO) {
            val uri = AttachmentStorageManager.resolveUri(uriString)
                ?: return@withContext AttachmentBitmapState.Error
            val localFile: File? = if (uri.scheme == "file") {
                uri.path?.let { File(it) }?.takeIf { it.exists() && it.isFile && it.canRead() }
                    ?: return@withContext AttachmentBitmapState.Error
            } else {
                null
            }

            fun openStream(): InputStream? = if (localFile != null) {
                FileInputStream(localFile)
            } else {
                context.contentResolver.openInputStream(uri)
            }

            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openStream()?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext AttachmentBitmapState.Error

                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                    return@withContext AttachmentBitmapState.Error
                }

                var sampleSize = 1
                while (sampleSize < 1024 && (
                        boundsOpts.outWidth / sampleSize > safeMaxPx ||
                            boundsOpts.outHeight / sampleSize > safeMaxPx
                        )
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = openStream()?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext AttachmentBitmapState.Error

                val orientation = try {
                    if (localFile != null) {
                        ExifInterface(localFile.absolutePath).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } else {
                        openStream()?.use { stream ->
                            ExifInterface(stream).getAttributeInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: ExifInterface.ORIENTATION_NORMAL
                    }
                } catch (_: Throwable) {
                    ExifInterface.ORIENTATION_NORMAL
                }

                val rotated = applyExifOrientation(decoded, orientation)
                if (rotated.isRecycled) {
                    AttachmentBitmapState.Error
                } else {
                    AttachmentBitmapState.Loaded(rotated)
                }
            } catch (_: Throwable) {
                AttachmentBitmapState.Error
            }
        }
    }
    return state
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    if (bitmap.isRecycled) return bitmap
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

@Composable
fun AttachmentThumbnail(
    uriString: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val state = rememberDecodedAttachmentState(uriString, maxDimensionPx = 256)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        when (state) {
            is AttachmentBitmapState.Loaded -> {
                if (!state.bitmap.isRecycled) {
                    Image(
                        bitmap = state.bitmap.asImageBitmap(),
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            is AttachmentBitmapState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            }
            is AttachmentBitmapState.Error -> {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AttachmentPreviewDialog(
    uriString: String,
    isBangla: Boolean,
    onDismiss: () -> Unit
) {
    val state = rememberDecodedAttachmentState(uriString, maxDimensionPx = 1440)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 560.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                when (state) {
                    is AttachmentBitmapState.Loaded -> {
                        if (!state.bitmap.isRecycled) {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = if (isBangla) "সংযুক্ত ছবি" else "Attached photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 560.dp)
                                    .align(Alignment.Center)
                                    .padding(8.dp)
                            )
                        }
                    }
                    is AttachmentBitmapState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is AttachmentBitmapState.Error -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.BrokenImage,
                                contentDescription = if (isBangla) "ছবি পাওয়া যায়নি" else "Image unavailable",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (isBangla) {
                                    "ছবিটি লোড করা যায়নি। ফাইলটি মুছে ফেলা বা ক্ষতিগ্রস্ত হতে পারে।"
                                } else {
                                    "Could not load image. The file may have been removed or corrupted."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (isBangla) "বন্ধ করুন" else "Close",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

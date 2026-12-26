package com.example.ui.common

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.storage.AttachmentDecodeResult
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.storage.DecodeErrorReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface AttachmentBitmapState {
    data object Loading : AttachmentBitmapState
    data class Loaded(val bitmap: Bitmap) : AttachmentBitmapState
    data class Error(val reason: DecodeErrorReason = DecodeErrorReason.UNKNOWN) : AttachmentBitmapState
}

/**
 * Zero-permission image picker launcher with ordered intent fallbacks for OEM/custom ROMs
 * where the system Photo Picker activity may not be installed or resolvable.
 *
 * Intentionally catches ONLY ActivityNotFoundException / SecurityException so real
 * configuration or lifecycle bugs (such as FragmentActivity requestCode errors) surface
 * instead of being masked as "no gallery app available".
 */
@Composable
fun rememberSafeImagePicker(
    isBangla: Boolean,
    onBeforeLaunch: () -> Unit = {},
    onLaunchAborted: () -> Unit = {},
    onImagePicked: (Uri) -> Unit
): () -> Unit {
    val context = LocalContext.current

    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) onImagePicked(uri)
    }

    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onImagePicked(uri)
    }

    val actionPickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let(onImagePicked)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onImagePicked(uri)
    }

    return {
        onBeforeLaunch()
        val launched = tryLaunchIntent {
            pickVisualMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } || tryLaunchIntent {
            getContentLauncher.launch("image/*")
        } || tryLaunchIntent {
            val pickIntent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            actionPickLauncher.launch(pickIntent)
        } || tryLaunchIntent {
            openDocumentLauncher.launch(arrayOf("image/*"))
        }

        if (!launched) {
            onLaunchAborted()
            Toast.makeText(
                context,
                if (isBangla) "ছবি বাছাই করার কোনো অ্যাপ পাওয়া যায়নি"
                else "No gallery or photo picker app available",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}

private inline fun tryLaunchIntent(block: () -> Unit): Boolean {
    return try {
        block()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}

@Composable
fun rememberDecodedAttachmentState(
    uriString: String?,
    maxDimensionPx: Int = 512,
    retryKey: Int = 0
): AttachmentBitmapState {
    val context = LocalContext.current
    val state by produceState<AttachmentBitmapState>(
        initialValue = AttachmentBitmapState.Loading,
        uriString,
        maxDimensionPx,
        retryKey
    ) {
        value = AttachmentBitmapState.Loading
        value = withContext(Dispatchers.IO) {
            when (val result = AttachmentStorageManager.decodeAttachmentBitmap(context, uriString, maxDimensionPx)) {
                is AttachmentDecodeResult.Success -> AttachmentBitmapState.Loaded(result.bitmap)
                is AttachmentDecodeResult.Failure -> AttachmentBitmapState.Error(result.reason)
            }
        }
    }
    return state
}

private fun decodeErrorMessage(reason: DecodeErrorReason, isBangla: Boolean): String = when (reason) {
    DecodeErrorReason.MISSING_FILE -> if (isBangla) {
        "সংযুক্ত ছবিটি ডিভাইসে পাওয়া যায়নি। ফাইলটি মুছে ফেলা হতে পারে।"
    } else {
        "The attached image file could not be found. It may have been deleted."
    }
    DecodeErrorReason.PERMISSION_DENIED -> if (isBangla) {
        "ছবিটি পড়ার অনুমতি নেই। অনুগ্রহ করে ছবিটি পুনরায় সংযুক্ত করুন।"
    } else {
        "Permission to read this image was revoked. Please re-attach the photo."
    }
    DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED -> if (isBangla) {
        "ছবিটির ফরম্যাট সমর্থিত নয় বা ফাইলটি ক্ষতিগ্রস্ত। নিচের বাটন থেকে গ্যালারিতে খুলে দেখুন।"
    } else {
        "This image format is unsupported or corrupted. Try opening it in your gallery app."
    }
    DecodeErrorReason.INVALID_URI -> if (isBangla) {
        "ছবির লিংকটি সঠিক নয়।"
    } else {
        "Invalid image link."
    }
    DecodeErrorReason.UNKNOWN -> if (isBangla) {
        "ছবিটি লোড করা যায়নি। পুনরায় চেষ্টা করুন বা গ্যালারিতে খুলে দেখুন।"
    } else {
        "Could not load image. Please retry or open it in an external viewer."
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
                } else {
                    Icon(
                        imageVector = Icons.Default.BrokenImage,
                        contentDescription = contentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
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
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f),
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
    val context = LocalContext.current
    var retryKey by remember(uriString) { mutableIntStateOf(0) }
    val state = rememberDecodedAttachmentState(uriString, maxDimensionPx = 1440, retryKey = retryKey)

    var scale by remember(uriString, retryKey) { mutableFloatStateOf(1f) }
    var offsetX by remember(uriString, retryKey) { mutableFloatStateOf(0f) }
    var offsetY by remember(uriString, retryKey) { mutableFloatStateOf(0f) }

    val openExternally: () -> Unit = {
        val opened = AttachmentStorageManager.openAttachmentExternally(context, uriString, isBangla)
        if (!opened) {
            Toast.makeText(
                context,
                if (isBangla) "ছবি খোলার কোনো অ্যাপ পাওয়া যায়নি" else "No app available to open this photo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(16.dp)
                .testTag("attachment_preview_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBangla) "সংযুক্ত ছবি" else "Attached Photo",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = openExternally,
                            modifier = Modifier.testTag("btn_preview_open_external")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = if (isBangla) "গ্যালারিতে খুলুন" else "Open externally",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_preview_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = if (isBangla) "বন্ধ করুন" else "Close",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp, max = 560.dp)
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(
                            if (state is AttachmentBitmapState.Loaded) Color.Black.copy(alpha = 0.92f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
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
                                        .heightIn(min = 260.dp, max = 560.dp)
                                        .pointerInput(uriString, retryKey) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    if (scale > 1.2f) {
                                                        scale = 1f
                                                        offsetX = 0f
                                                        offsetY = 0f
                                                    } else {
                                                        scale = 2.5f
                                                    }
                                                }
                                            )
                                        }
                                        .pointerInput(uriString, retryKey) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                                scale = newScale
                                                if (newScale > 1f) {
                                                    val maxOffset = (size.width * (newScale - 1f)) / 2f
                                                    offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                                    val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                                    offsetY = (offsetY + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                                } else {
                                                    offsetX = 0f
                                                    offsetY = 0f
                                                }
                                            }
                                        }
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offsetX,
                                            translationY = offsetY
                                        )
                                        .testTag("attachment_preview_image")
                                )
                            } else {
                                PreviewErrorContent(
                                    reason = DecodeErrorReason.CORRUPTED_OR_UNSUPPORTED,
                                    isBangla = isBangla,
                                    onRetry = { retryKey += 1 },
                                    onOpenExternal = openExternally
                                )
                            }
                        }
                        is AttachmentBitmapState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.testTag("attachment_preview_loading"))
                        }
                        is AttachmentBitmapState.Error -> {
                            PreviewErrorContent(
                                reason = state.reason,
                                isBangla = isBangla,
                                onRetry = { retryKey += 1 },
                                onOpenExternal = openExternally
                            )
                        }
                    }

                    if (state is AttachmentBitmapState.Loaded && scale > 1.05f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${String.format("%.1f", scale)}×",
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewErrorContent(
    reason: DecodeErrorReason,
    isBangla: Boolean,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .testTag("attachment_preview_error"),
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
            text = decodeErrorMessage(reason, isBangla),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("btn_preview_retry")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBangla) "পুনরায় চেষ্টা" else "Retry", fontSize = 12.sp)
            }
            if (reason != DecodeErrorReason.MISSING_FILE && reason != DecodeErrorReason.INVALID_URI) {
                Button(
                    onClick = onOpenExternal,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_preview_open_gallery")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBangla) "গ্যালারিতে খুলুন" else "Open in Gallery", fontSize = 12.sp)
                }
            }
        }
    }
}

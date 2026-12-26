package com.example.ui.common

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.receipt.ReceiptAttachmentRenderer
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.utils.BanglaUtils
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ReceiptAttachmentContext(
    val customerName: String = "",
    val amount: Long = 0L,
    val isCredit: Boolean = true,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

private enum class InAppStudioMode {
    DIGITAL_SLIP,
    SKETCH_PAD
}

@Composable
fun ReceiptAttachmentSectionCard(
    attachmentUri: String?,
    isBangla: Boolean,
    pickButtonTag: String,
    removeButtonTag: String,
    onOpenPicker: () -> Unit,
    onPreviewClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TallyTheme.colors
    val hasAttachment = !attachmentUri.isNullOrBlank()

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hasAttachment) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasAttachment) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (attachmentUri != null) {
                    AttachmentThumbnail(
                        uriString = attachmentUri,
                        contentDescription = if (isBangla) "সংযুক্ত ছবি দেখুন" else "View attached receipt",
                        onClick = onPreviewClick,
                        size = 48.dp
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (hasAttachment) {
                            if (isBangla) "রসিদ / ছবি সংযুক্ত আছে" else "Receipt / Photo Attached"
                        } else {
                            if (isBangla) "রসিদ / পণ্যের ছবি" else "Receipt / Product Photo"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasAttachment) {
                            if (isBangla) "বড় করে দেখতে ছবিতে ট্যাপ করুন" else "Tap thumbnail to preview"
                        } else {
                            if (isBangla) "ক্যামেরা, গ্যালারি বা ডিজিটাল স্লিপ" else "Camera, gallery, or digital slip"
                        },
                        fontSize = 11.sp,
                        color = colors.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasAttachment) {
                    IconButton(onClick = onPreviewClick) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = if (isBangla) "প্রিভিউ দেখুন" else "Preview attachment",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onRemoveClick,
                        modifier = Modifier.testTag(removeButtonTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = if (isBangla) "ছবি মুছুন" else "Remove photo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onOpenPicker,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag(pickButtonTag)
                ) {
                    Text(
                        text = if (hasAttachment) {
                            if (isBangla) "পরিবর্তন" else "Change"
                        } else {
                            if (isBangla) "যুক্ত করুন" else "Add"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptAttachmentPickerDialog(
    isBangla: Boolean,
    attachmentContext: ReceiptAttachmentContext,
    onDismiss: () -> Unit,
    onAttachmentSelected: (uri: String, isNewFile: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = TallyTheme.colors

    var externalStatusMessage by remember { mutableStateOf<String?>(null) }
    var studioMode by remember { mutableStateOf(InAppStudioMode.DIGITAL_SLIP) }
    var isSaving by remember { mutableStateOf(false) }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val uri = pendingCameraUri
        pendingCameraFile = null
        pendingCameraUri = null
        if (success && uri != null) {
            isSaving = true
            scope.launch {
                val saved = AttachmentStorageManager.copyAttachmentToInternalStorage(context, uri)
                AttachmentStorageManager.deleteTempFileSafe(file)
                isSaving = false
                if (saved != null) {
                    onAttachmentSelected(saved, true)
                } else {
                    externalStatusMessage = if (isBangla) {
                        "ক্যামেরার ছবি সংরক্ষণ করা যায়নি। নিচে ডিজিটাল রসিদ তৈরি করতে পারেন।"
                    } else {
                        "Could not save camera photo. You can create a digital receipt below."
                    }
                }
            }
        } else {
            AttachmentStorageManager.deleteTempFileSafe(file)
        }
    }

    val launchGalleryPicker = rememberSafeImagePicker(
        isBangla = isBangla,
        onUnavailable = {
            externalStatusMessage = if (isBangla) {
                "এই ডিভাইসে গ্যালারি বা ফাইল পিকার অ্যাপ পাওয়া যায়নি। নিচে ডিজিটাল রসিদ বা হাতে লেখা মেমো তৈরি করে যুক্ত করুন।"
            } else {
                "No gallery or file picker app is available on this device. Create a digital receipt or handwritten memo below."
            }
        },
        onImageSaved = { savedUri ->
            onAttachmentSelected(savedUri, true)
        }
    )

    fun launchCameraCapture() {
        externalStatusMessage = null
        val destination = AttachmentStorageManager.createCameraCaptureDestination(context)
        if (destination == null) {
            externalStatusMessage = if (isBangla) {
                "ক্যামেরা ফাইল তৈরি করা যায়নি। নিচের ডিজিটাল রসিদ ব্যবহার করুন।"
            } else {
                "Could not prepare camera capture. Use the digital receipt option below."
            }
            return
        }
        pendingCameraFile = destination.first
        pendingCameraUri = destination.second
        try {
            cameraLauncher.launch(destination.second)
        } catch (_: Throwable) {
            AttachmentStorageManager.deleteTempFileSafe(destination.first)
            pendingCameraFile = null
            pendingCameraUri = null
            externalStatusMessage = if (isBangla) {
                "এই ডিভাইসে ক্যামেরা অ্যাপ পাওয়া যায়নি। নিচে ডিজিটাল রসিদ বা স্কেচ তৈরি করুন।"
            } else {
                "No camera app found on this device. Create a digital slip or sketch below."
            }
        }
    }

    var recentAttachments by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) {
        recentAttachments = AttachmentStorageManager.listSavedAttachmentUris(context, limit = 10)
    }

    var slipTitle by remember {
        mutableStateOf(if (isBangla) "টালি খাতা প্রো" else "Tally Khata Pro")
    }
    var slipCustomer by remember(attachmentContext.customerName) {
        mutableStateOf(attachmentContext.customerName)
    }
    var slipAmountInput by remember(attachmentContext.amount) {
        mutableStateOf(if (attachmentContext.amount > 0L) attachmentContext.amount.toString() else "")
    }
    var slipNote by remember(attachmentContext.note) {
        mutableStateOf(attachmentContext.note)
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp)
                .testTag("receipt_attachment_studio_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBangla) "রসিদ / ছবি স্টুডিও" else "Receipt & Photo Studio",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isBangla) {
                                "গ্যালারি, ক্যামেরা অথবা অ্যাপের ভেতরেই রসিদ তৈরি করুন"
                            } else {
                                "Choose gallery, camera, or create a receipt in-app"
                            },
                            fontSize = 12.sp,
                            color = colors.mutedText
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("btn_close_attachment_studio")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SourceActionCard(
                        icon = Icons.Default.PhotoLibrary,
                        title = if (isBangla) "গ্যালারি / ফাইল" else "Gallery / Files",
                        subtitle = if (isBangla) "সংরক্ষিত ছবি নিন" else "Pick saved photo",
                        onClick = {
                            externalStatusMessage = null
                            launchGalleryPicker()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attachment_source_gallery")
                    )
                    SourceActionCard(
                        icon = Icons.Default.CameraAlt,
                        title = if (isBangla) "ক্যামেরা" else "Camera",
                        subtitle = if (isBangla) "সরাসরি ছবি তুলুন" else "Take photo now",
                        onClick = { launchCameraCapture() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("attachment_source_camera")
                    )
                }

                AnimatedVisibility(visible = externalStatusMessage != null) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.warningContainer),
                        border = BorderStroke(1.dp, colors.warningBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attachment_unavailable_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = externalStatusMessage.orEmpty(),
                                fontSize = 12.sp,
                                color = colors.onWarningContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (recentAttachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isBangla) "পূর্বে সংরক্ষিত রসিদ" else "Recent Saved Receipts",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(recentAttachments) { index, uriStr ->
                                Box(modifier = Modifier.testTag("recent_attachment_$index")) {
                                    AttachmentThumbnail(
                                        uriString = uriStr,
                                        contentDescription = if (isBangla) "সংরক্ষিত রসিদ বাছাই করুন" else "Select saved receipt",
                                        onClick = { onAttachmentSelected(uriStr, false) },
                                        size = 56.dp
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.divider)

                Text(
                    text = if (isBangla) "ইন-অ্যাপ রসিদ তৈরি করুন" else "Create In-App Receipt",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = studioMode == InAppStudioMode.DIGITAL_SLIP,
                        onClick = { studioMode = InAppStudioMode.DIGITAL_SLIP },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("tab_digital_slip")
                    ) {
                        Text(
                            text = if (isBangla) "ডিজিটাল স্লিপ" else "Digital Slip",
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    SegmentedButton(
                        selected = studioMode == InAppStudioMode.SKETCH_PAD,
                        onClick = { studioMode = InAppStudioMode.SKETCH_PAD },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Draw,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("tab_sketch_pad")
                    ) {
                        Text(
                            text = if (isBangla) "হাতে লেখা / স্বাক্ষর" else "Sketch / Sign",
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }

                AnimatedContent(targetState = studioMode, label = "receipt_studio_mode") { mode ->
                    when (mode) {
                        InAppStudioMode.DIGITAL_SLIP -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = slipTitle,
                                    onValueChange = { slipTitle = it.take(40) },
                                    label = { Text(if (isBangla) "দোকান / রসিদ শিরোনাম" else "Shop / Slip Title") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = slipCustomer,
                                        onValueChange = { slipCustomer = it.take(40) },
                                        label = { Text(if (isBangla) "কাস্টমার" else "Customer") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = slipAmountInput,
                                        onValueChange = { raw ->
                                            slipAmountInput = BanglaUtils.toEnglishDigits(raw)
                                                .filter { it.isDigit() }
                                                .take(12)
                                        },
                                        label = { Text(if (isBangla) "টাকা (৳)" else "Amount (৳)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = slipNote,
                                    onValueChange = { slipNote = it.take(160) },
                                    label = { Text(if (isBangla) "পণ্যের তালিকা / বিবরণ" else "Items / Receipt Note") },
                                    minLines = 2,
                                    maxLines = 3,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("digital_slip_note_input")
                                )

                                val parsedSlipAmt = BanglaUtils.parseLongSafe(slipAmountInput) ?: 0L
                                val formattedAmt = BanglaUtils.formatTaka(parsedSlipAmt, isBangla = isBangla, showSymbol = true)
                                val typeLabel = if (attachmentContext.isCredit) {
                                    if (isBangla) "পাওনা" else "CREDIT"
                                } else {
                                    if (isBangla) "জমা" else "PAYMENT"
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = slipTitle.ifBlank { if (isBangla) "টালি খাতা প্রো" else "Tally Khata Pro" },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${slipCustomer.ifBlank { if (isBangla) "কাস্টমার" else "Customer" }} • $typeLabel",
                                                fontSize = 11.sp,
                                                color = colors.mutedText
                                            )
                                        }
                                        Text(
                                            text = formattedAmt,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (attachmentContext.isCredit) colors.credit else colors.payment
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (isSaving) return@Button
                                        isSaving = true
                                        val dateStr = "${BanglaUtils.formatDate(attachmentContext.timestamp, isBangla)}, ${
                                            BanglaUtils.formatTime(attachmentContext.timestamp, isBangla)
                                        }"
                                        scope.launch {
                                            val savedUri = withContext(Dispatchers.Default) {
                                                val bmp = ReceiptAttachmentRenderer.renderDigitalSlipBitmap(
                                                    headerTitle = slipTitle,
                                                    customerName = slipCustomer.ifBlank {
                                                        if (isBangla) "সাধারণ কাস্টমার" else "Walk-in Customer"
                                                    },
                                                    typeLabel = typeLabel,
                                                    amountText = formattedAmt,
                                                    dateText = dateStr,
                                                    noteText = slipNote,
                                                    isCredit = attachmentContext.isCredit,
                                                    isBangla = isBangla
                                                )
                                                try {
                                                    AttachmentStorageManager.saveBitmapToInternalStorage(context, bmp)
                                                } finally {
                                                    if (!bmp.isRecycled) bmp.recycle()
                                                }
                                            }
                                            isSaving = false
                                            if (savedUri != null) {
                                                onAttachmentSelected(savedUri, true)
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    if (isBangla) "রসিদ তৈরি করা যায়নি" else "Could not create receipt",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("btn_attach_digital_slip")
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isBangla) "ডিজিটাল রসিদ তৈরি ও যুক্ত করুন" else "Create & Attach Digital Slip",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        InAppStudioMode.SKETCH_PAD -> {
                            ReceiptSketchPadSection(
                                isBangla = isBangla,
                                initialCaption = attachmentContext.note,
                                timestamp = attachmentContext.timestamp,
                                isSaving = isSaving,
                                onSavingChange = { isSaving = it },
                                onAttachmentSelected = onAttachmentSelected
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { if (!isSaving) onDismiss() }) {
                        Text(if (isBangla) "বাতিল" else "Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

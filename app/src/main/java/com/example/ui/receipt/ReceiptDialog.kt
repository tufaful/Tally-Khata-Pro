package com.example.ui.receipt

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.AppLanguage
import com.example.domain.model.ReceiptData
import com.example.domain.model.TransactionType
import com.example.domain.pdf.ReceiptPdfGenerator
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import com.example.ui.common.AttachmentPreviewDialog
import com.example.ui.common.AttachmentThumbnail
import com.example.ui.common.PdfActionBottomSheet
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ReceiptDialog(
    receipt: ReceiptData,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isBangla = language == AppLanguage.BANGLA
    val isCredit = receipt.transactionType == TransactionType.CREDIT
    val colors = TallyTheme.colors
    var showPdfSheet by remember { mutableStateOf(false) }
    val attachmentUri = receipt.attachmentUri?.takeIf { it.isNotBlank() }
    var showAttachmentPreview by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBangla) "ডিজিটাল রসিদ" else "Digital Receipt",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (isBangla) "বন্ধ করুন" else "Close"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(vertical = 16.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = receipt.businessName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isBangla) {
                                        "টালি খাতা রসিদ (${receipt.khataName})"
                                    } else {
                                        "Ledger Receipt (${receipt.khataName})"
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isBangla) "রসিদ নং: ${receipt.receiptNo}" else "Receipt: ${receipt.receiptNo}",
                                    fontSize = 12.sp,
                                    color = colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${receipt.dateString}, ${receipt.timeString}",
                                    fontSize = 12.sp,
                                    color = colors.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = colors.divider)
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = if (isBangla) "কাস্টমার: ${receipt.customerName}" else "Customer: ${receipt.customerName}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (receipt.customerPhone.isNotEmpty()) {
                                Text(
                                    text = if (isBangla) "মোবাইল: ${receipt.customerPhone}" else "Phone: ${receipt.customerPhone}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isBangla) "পূর্বের জের:" else "Previous Balance:",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = BanglaUtils.formatTaka(receipt.previousBalance, isBangla = isBangla),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val typeText = if (isBangla) {
                                            if (isCredit) "পাওনা যোগ:" else "জমা গ্রহণ:"
                                        } else {
                                            if (isCredit) "Credit Added:" else "Payment Received:"
                                        }
                                        Text(
                                            text = typeText,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = BanglaUtils.formatTaka(receipt.transactionAmount, isBangla = isBangla),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCredit) colors.credit else colors.payment
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    HorizontalDivider(color = colors.divider)
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isBangla) "বর্তমান জের:" else "Current Balance:",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = BanglaUtils.formatTaka(receipt.currentBalance, isBangla = isBangla),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                receipt.currentBalance > 0 -> colors.credit
                                                receipt.currentBalance < 0 -> colors.payment
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }

                                    if (receipt.note.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (isBangla) "বিবরণ: ${receipt.note}" else "Note: ${receipt.note}",
                                            fontSize = 11.sp,
                                            color = colors.mutedText
                                        )
                                    }
                                }
                            }

                            if (attachmentUri != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showAttachmentPreview = true }
                                        .testTag("btn_receipt_view_attachment")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AttachmentThumbnail(
                                            uriString = attachmentUri,
                                            contentDescription = if (isBangla) "সংযুক্ত ছবি দেখুন" else "View attached photo",
                                            onClick = { showAttachmentPreview = true },
                                            size = 48.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isBangla) "সংযুক্ত ছবি / রসিদ" else "Attached Photo / Receipt",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (isBangla) "বড় করে দেখতে ট্যাপ করুন" else "Tap to view full image",
                                                fontSize = 11.sp,
                                                color = colors.mutedText
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (isBangla) "ধন্যবাদ! আবার আসবেন।" else "Thank you for your business!",
                                fontSize = 12.sp,
                                color = colors.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showPdfSheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_pdf_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBangla) "PDF" else "PDF", fontSize = 13.5.sp, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val amountText = BanglaUtils.formatTaka(receipt.transactionAmount, isBangla = isBangla)
                            val balanceText = BanglaUtils.formatBalanceForMessage(receipt.currentBalance, isBangla)
                            val smsText = if (isBangla) {
                                "প্রিয় ${receipt.customerName}, ${receipt.businessName}-এ আপনার ${if (isCredit) "পাওনা যোগ" else "জমা"} হয়েছে $amountText। বর্তমান অবস্থা: $balanceText। ধন্যবাদ।"
                            } else {
                                "Dear ${receipt.customerName}, a ${if (isCredit) "credit" else "payment"} of $amountText was recorded at ${receipt.businessName}. Current status: $balanceText. Thank you."
                            }
                            val cleanPhone = SecurityUtils.sanitizePhoneForUri(receipt.customerPhone)
                            fun launchTextShareFallback() {
                                try {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, smsText)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            shareIntent,
                                            if (isBangla) "শেয়ার করুন" else "Share"
                                        )
                                    )
                                } catch (_: Exception) {
                                    Toast.makeText(
                                        context,
                                        if (isBangla) "শেয়ার অ্যাপ পাওয়া যায়নি" else "No app available to share",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            if (cleanPhone.isNotEmpty()) {
                                val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.fromParts("smsto", cleanPhone, null)
                                    putExtra("sms_body", smsText)
                                }
                                try {
                                    context.startActivity(smsIntent)
                                } catch (_: Exception) {
                                    launchTextShareFallback()
                                }
                            } else {
                                launchTextShareFallback()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sms_share_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBangla) "এসএমএস" else "SMS", fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    if (showAttachmentPreview && attachmentUri != null) {
        AttachmentPreviewDialog(
            uriString = attachmentUri,
            isBangla = isBangla,
            onDismiss = { showAttachmentPreview = false }
        )
    }

    if (showPdfSheet) {
        PdfActionBottomSheet(
            title = if (isBangla) "ডিজিটাল রসিদ PDF" else "Digital Receipt PDF",
            subtitle = "${receipt.receiptNo} • ${receipt.customerName}",
            isBangla = isBangla,
            onDismiss = { showPdfSheet = false },
            onSharePdf = { useInkSaver ->
                val pdfFile = withContext(Dispatchers.IO) {
                    ReceiptPdfGenerator.generateReceiptPdf(
                        context = context,
                        receipt = receipt,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
                if (pdfFile != null) {
                    val shared = ReceiptPdfGenerator.shareReceiptFile(
                        context = context,
                        file = pdfFile,
                        customerName = receipt.customerName,
                        isBangla = isBangla
                    )
                    if (!shared) {
                        Toast.makeText(
                            context,
                            if (isBangla) "রসিদ শেয়ার করা যায়নি" else "Could not share receipt",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    shared
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "PDF তৈরি করা যায়নি" else "Failed to generate PDF",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            },
            onPrintPdf = { useInkSaver ->
                val pdfFile = withContext(Dispatchers.IO) {
                    ReceiptPdfGenerator.generateReceiptPdf(
                        context = context,
                        receipt = receipt,
                        isBangla = isBangla,
                        inkSaver = useInkSaver
                    )
                }
                if (pdfFile != null) {
                    val printed = ReceiptPdfGenerator.printReceiptFile(
                        context = context,
                        file = pdfFile,
                        customerName = receipt.customerName,
                        isBangla = isBangla
                    )
                    if (!printed) {
                        Toast.makeText(
                            context,
                            if (isBangla) "প্রিন্ট সার্ভিস চালু করা যায়নি" else "Could not open print preview",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    printed
                } else {
                    Toast.makeText(
                        context,
                        if (isBangla) "PDF তৈরি করা যায়নি" else "Failed to generate PDF",
                        Toast.LENGTH_SHORT
                    ).show()
                    false
                }
            }
        )
    }
}

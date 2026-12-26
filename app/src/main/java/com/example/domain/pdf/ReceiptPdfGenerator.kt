package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.domain.model.ReceiptData
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.storage.AttachmentDecodeResult
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.utils.BanglaUtils
import java.io.File
import java.io.FileOutputStream

object ReceiptPdfGenerator {

    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun generateReceiptPdf(
        context: Context,
        receipt: ReceiptData,
        isBangla: Boolean = true
    ): File? {
        val pdfDocument = PdfDocument()
        return try {
            // Standard receipt slip dimension: 400 pt width x 600 pt height
            val pageInfo = PdfDocument.PageInfo.Builder(400, 600, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            drawReceiptOnCanvas(canvas, receipt, isBangla)

            pdfDocument.finishPage(page)

            if (!receipt.attachmentUri.isNullOrBlank()) {
                val decodeResult = AttachmentStorageManager.decodeAttachmentBitmap(
                    context = context,
                    uriString = receipt.attachmentUri,
                    maxDimensionPx = 1200
                )
                if (decodeResult is AttachmentDecodeResult.Success && !decodeResult.bitmap.isRecycled) {
                    val bitmap = decodeResult.bitmap
                    var attachPage: PdfDocument.Page? = null
                    try {
                        val attachPageInfo = PdfDocument.PageInfo.Builder(400, 600, 2).create()
                        attachPage = pdfDocument.startPage(attachPageInfo)
                        drawAttachmentPageOnCanvas(attachPage.canvas, receipt, bitmap, isBangla)
                    } catch (_: Throwable) {
                        // Keep Page 1 receipt slip valid even if optional Page 2 image rendering fails.
                    } finally {
                        if (attachPage != null) {
                            try {
                                pdfDocument.finishPage(attachPage)
                            } catch (_: Throwable) { }
                        }
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
            }

            val outputDir = File(context.cacheDir, "receipts").apply { mkdirs() }
            cleanupOldCacheFiles(outputDir)

            val safeReceiptNo = SecurityUtils.sanitizeFileNameToken(receipt.receiptNo, 24)
            val outputFile = File(outputDir, "receipt_${safeReceiptNo}_${System.currentTimeMillis()}.pdf")
            if (!SecurityUtils.isFileInsideDirectory(outputFile, outputDir)) {
                return null
            }

            FileOutputStream(outputFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.flush()
            }

            outputFile
        } catch (_: Throwable) {
            null
        } finally {
            pdfDocument.close()
        }
    }

    private fun drawReceiptOnCanvas(canvas: Canvas, receipt: ReceiptData, isBangla: Boolean) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        // Background
        canvas.drawColor(Color.WHITE)

        // Header Emerald Teal banner
        paint.color = Color.parseColor("#006A60")
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, 400f, 90f, paint)

        // Shop / Business Title
        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.typeface = boldTypeface
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(fitText(receipt.businessName, paint, 360f), 200f, 40f, paint)

        // Tagline / Khata
        paint.textSize = 12f
        paint.typeface = Typeface.DEFAULT
        val tagline = if (isBangla) {
            "টালি খাতা রসিদ — ${receipt.khataName}"
        } else {
            "Ledger Receipt — ${receipt.khataName}"
        }
        canvas.drawText(fitText(tagline, paint, 360f), 200f, 65f, paint)

        // Receipt Meta info box
        paint.color = Color.parseColor("#374151")
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 11f

        var y = 120f
        val rLabel = if (isBangla) "রসিদ নং" else "Receipt No"
        canvas.drawText(fitText("$rLabel: ${receipt.receiptNo}", paint, 155f), 30f, y, paint)
        paint.textAlign = Paint.Align.RIGHT
        val dLabel = if (isBangla) "তারিখ" else "Date"
        canvas.drawText(fitText("$dLabel: ${receipt.dateString}, ${receipt.timeString}", paint, 175f), 370f, y, paint)

        // Divider
        y += 15f
        paint.color = Color.parseColor("#E5E7EB")
        paint.strokeWidth = 1.5f
        canvas.drawLine(30f, y, 370f, y, paint)

        // Customer Info
        y += 25f
        paint.color = Color.parseColor("#111827")
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 14f
        paint.typeface = boldTypeface
        val cLabel = if (isBangla) "কাস্টমার" else "Customer"
        canvas.drawText(fitText("$cLabel: ${receipt.customerName}", paint, 340f), 30f, y, paint)

        if (receipt.customerPhone.isNotEmpty()) {
            y += 20f
            paint.textSize = 12f
            paint.typeface = Typeface.DEFAULT
            paint.color = Color.parseColor("#4B5563")
            val pLabel = if (isBangla) "মোবাইল" else "Phone"
            canvas.drawText(fitText("$pLabel: ${receipt.customerPhone}", paint, 340f), 30f, y, paint)
        }

        // Details Box
        y += 30f
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#F9FAFB")
        canvas.drawRoundRect(25f, y, 375f, y + 210f, 12f, 12f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#E5E7EB")
        canvas.drawRoundRect(25f, y, 375f, y + 210f, 12f, 12f, paint)

        paint.style = Paint.Style.FILL

        // Row: Previous Balance
        var rowY = y + 35f
        paint.color = Color.parseColor("#4B5563")
        paint.textSize = 12f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "পূর্বের জের:" else "Previous Balance:", 45f, rowY, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(BanglaUtils.formatTaka(receipt.previousBalance, isBangla = isBangla), 355f, rowY, paint)

        // Row: Transaction Type & Amount
        rowY += 40f
        paint.textAlign = Paint.Align.LEFT
        val isCredit = receipt.transactionType == TransactionType.CREDIT
        val typeTitle = if (isCredit) {
            if (isBangla) "পাওনা যোগ:" else "Credit Added:"
        } else {
            if (isBangla) "জমা গ্রহণ:" else "Payment Received:"
        }
        canvas.drawText(typeTitle, 45f, rowY, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 14f
        paint.typeface = boldTypeface
        paint.color = if (isCredit) Color.parseColor("#006A60") else Color.parseColor("#B91C1C")
        canvas.drawText(BanglaUtils.formatTaka(receipt.transactionAmount, isBangla = isBangla), 355f, rowY, paint)

        // Line
        rowY += 25f
        paint.color = Color.parseColor("#E2E8F0")
        paint.strokeWidth = 1f
        canvas.drawLine(45f, rowY, 355f, rowY, paint)

        // Row: Current Balance
        rowY += 35f
        paint.typeface = boldTypeface
        paint.textSize = 14f
        paint.color = Color.parseColor("#0F172A")
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "বর্তমান জের:" else "Current Balance:", 45f, rowY, paint)
        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 16f
        val balanceColor = when {
            receipt.currentBalance > 0 -> Color.parseColor("#006A60")
            receipt.currentBalance < 0 -> Color.parseColor("#B91C1C")
            else -> Color.parseColor("#0F172A")
        }
        paint.color = balanceColor
        canvas.drawText(BanglaUtils.formatTaka(receipt.currentBalance, isBangla = isBangla), 355f, rowY, paint)

        if (receipt.note.isNotEmpty()) {
            rowY += 40f
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 11f
            paint.color = Color.parseColor("#6B7280")
            paint.textAlign = Paint.Align.LEFT
            val nLabel = if (isBangla) "বিবরণ" else "Note"
            canvas.drawText(fitText("$nLabel: ${receipt.note}", paint, 310f), 45f, rowY, paint)
        }

        // Footer Thank you note
        val footerY = 530f
        paint.color = Color.parseColor("#9CA3AF")
        paint.textSize = 11f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (isBangla) "ধন্যবাদ! আবার আসবেন।" else "Thank you for your business!",
            200f,
            footerY,
            paint
        )
        paint.textSize = 9f
        canvas.drawText(
            if (isBangla) "টালি খাতা প্রো দ্বারা তৈরি" else "Generated by Tally Khata Pro",
            200f,
            footerY + 20f,
            paint
        )
    }

    private fun drawAttachmentPageOnCanvas(
        canvas: Canvas,
        receipt: ReceiptData,
        bitmap: Bitmap,
        isBangla: Boolean
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val boldTypeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        canvas.drawColor(Color.WHITE)

        // Matching Emerald Teal header
        paint.color = Color.parseColor("#006A60")
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, 400f, 64f, paint)

        paint.color = Color.WHITE
        paint.textSize = 15f
        paint.typeface = boldTypeface
        paint.textAlign = Paint.Align.CENTER
        val title = if (isBangla) "সংযুক্ত রসিদ / ছবি" else "Attached Receipt / Photo"
        canvas.drawText(fitText(title, paint, 360f), 200f, 30f, paint)

        paint.textSize = 11f
        paint.typeface = Typeface.DEFAULT
        val meta = if (isBangla) {
            "রসিদ নং: ${receipt.receiptNo} • ${receipt.customerName}"
        } else {
            "Receipt: ${receipt.receiptNo} • ${receipt.customerName}"
        }
        canvas.drawText(fitText(meta, paint, 360f), 200f, 49f, paint)

        // Frame & preserve aspect ratio for attached photo
        val frameLeft = 24f
        val frameTop = 84f
        val frameRight = 376f
        val frameBottom = 548f
        val frameWidth = frameRight - frameLeft
        val frameHeight = frameBottom - frameTop

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#F9FAFB")
        canvas.drawRoundRect(frameLeft, frameTop, frameRight, frameBottom, 10f, 10f, paint)

        val imgW = bitmap.width.toFloat().coerceAtLeast(1f)
        val imgH = bitmap.height.toFloat().coerceAtLeast(1f)
        val innerPad = 8f
        val availW = frameWidth - innerPad * 2f
        val availH = frameHeight - innerPad * 2f
        val scale = minOf(availW / imgW, availH / imgH)
        val drawW = imgW * scale
        val drawH = imgH * scale
        val left = frameLeft + (frameWidth - drawW) / 2f
        val top = frameTop + (frameHeight - drawH) / 2f
        val destRect = RectF(left, top, left + drawW, top + drawH)

        canvas.drawBitmap(bitmap, null, destRect, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#E5E7EB")
        paint.strokeWidth = 1f
        canvas.drawRoundRect(frameLeft, frameTop, frameRight, frameBottom, 10f, 10f, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#9CA3AF")
        paint.textSize = 9f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (isBangla) "টালি খাতা প্রো দ্বারা তৈরি" else "Generated by Tally Khata Pro",
            200f,
            574f,
            paint
        )
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        val tp = TextPaint(paint)
        return TextUtils.ellipsize(text, tp, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    fun shareReceiptFile(
        context: Context,
        file: File,
        customerName: String,
        isBangla: Boolean = true
    ): Boolean {
        return try {
            val receiptsDir = File(context.cacheDir, "receipts")
            if (!SecurityUtils.isFileInsideDirectory(file, receiptsDir)) return false

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    if (isBangla) "টালি খাতা রসিদ — $customerName" else "Ledger Receipt — $customerName"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    if (isBangla) "প্রিয় $customerName, আপনার লেনদেনের ডিজিটাল রসিদ সংযুক্ত করা হলো।"
                    else "Dear $customerName, please find your digital transaction receipt attached."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isBangla) "রসিদ পাঠান" else "Share Receipt"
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

    private fun cleanupOldCacheFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - TEMP_FILE_MAX_AGE_MS
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) {
                f.delete()
            }
        }
    }
}

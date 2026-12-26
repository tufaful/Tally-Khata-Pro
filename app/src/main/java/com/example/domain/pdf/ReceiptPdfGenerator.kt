package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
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

    private const val PAGE_WIDTH = 400
    private const val PAGE_HEIGHT = 640
    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun generateReceiptPdf(
        context: Context,
        receipt: ReceiptData,
        isBangla: Boolean = true,
        inkSaver: Boolean = false
    ): File? {
        val pdfDocument = PdfDocument()
        var decodedBitmap: Bitmap? = null
        return try {
            val fonts = PdfDesignSystem.loadFonts(context)
            val palette = PdfDesignSystem.palette(inkSaver)

            // Pre-decode optional attachment so Page 1 footer can show accurate total page count (1/2 vs 1/1).
            if (!receipt.attachmentUri.isNullOrBlank()) {
                val decodeResult = AttachmentStorageManager.decodeAttachmentBitmap(
                    context = context,
                    uriString = receipt.attachmentUri,
                    maxDimensionPx = 1200
                )
                if (decodeResult is AttachmentDecodeResult.Success && !decodeResult.bitmap.isRecycled) {
                    decodedBitmap = decodeResult.bitmap
                }
            }

            val totalPages = if (decodedBitmap != null) 2 else 1

            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            drawReceiptOnCanvas(
                canvas = page.canvas,
                receipt = receipt,
                fonts = fonts,
                palette = palette,
                isBangla = isBangla,
                totalPages = totalPages
            )
            pdfDocument.finishPage(page)

            val bitmap = decodedBitmap
            if (bitmap != null && !bitmap.isRecycled) {
                var attachPage: PdfDocument.Page? = null
                try {
                    val attachPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
                    attachPage = pdfDocument.startPage(attachPageInfo)
                    drawAttachmentPageOnCanvas(
                        canvas = attachPage.canvas,
                        receipt = receipt,
                        bitmap = bitmap,
                        fonts = fonts,
                        palette = palette,
                        isBangla = isBangla,
                        totalPages = totalPages
                    )
                } catch (_: Throwable) {
                    // Keep Page 1 receipt slip valid even if optional Page 2 image rendering fails.
                } finally {
                    if (attachPage != null) {
                        try {
                            pdfDocument.finishPage(attachPage)
                        } catch (_: Throwable) { }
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
            decodedBitmap?.let { if (!it.isRecycled) it.recycle() }
            pdfDocument.close()
        }
    }

    private fun drawReceiptOnCanvas(
        canvas: Canvas,
        receipt: ReceiptData,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        isBangla: Boolean,
        totalPages: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val isCredit = receipt.transactionType == TransactionType.CREDIT

        canvas.drawColor(android.graphics.Color.WHITE)

        // Subtle outer dashed tear-off receipt border
        val outerRect = RectF(10f, 10f, PAGE_WIDTH - 10f, PAGE_HEIGHT - 10f)
        paint.style = Paint.Style.STROKE
        paint.color = palette.border
        paint.strokeWidth = 1f
        paint.pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
        canvas.drawRoundRect(outerRect, 10f, 10f, paint)
        paint.pathEffect = null

        // Subtle rotated status watermark in the slip background
        val watermarkText = when {
            receipt.currentBalance > 0L -> if (isBangla) "বকেয়া" else "DUE"
            receipt.currentBalance < 0L -> if (isBangla) "জমা" else "ADVANCE"
            else -> if (isBangla) "পরিশোধিত" else "PAID"
        }
        PdfDesignSystem.drawWatermark(
            canvas = canvas,
            paint = paint,
            bold = fonts.bold,
            text = watermarkText,
            centerX = PAGE_WIDTH / 2f,
            centerY = 340f,
            palette = palette,
            fontSize = 52f
        )

        // Header banner (solid Emerald Teal in color mode, crisp bordered white in ink-saver mode)
        val headerRect = RectF(16f, 16f, PAGE_WIDTH - 16f, 106f)
        paint.style = Paint.Style.FILL
        paint.color = palette.headerBg
        canvas.drawRoundRect(headerRect, 8f, 8f, paint)
        if (palette.inkSaver) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = palette.headerBorder
            canvas.drawRoundRect(headerRect, 8f, 8f, paint)
        }

        // Business title
        paint.style = Paint.Style.FILL
        paint.color = palette.headerText
        paint.textSize = 18f
        paint.typeface = fonts.bold
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            PdfDesignSystem.fitText(receipt.businessName, paint, 336f),
            PAGE_WIDTH / 2f,
            45f,
            paint
        )

        // Subtitle: Khata + receipt label
        paint.textSize = 10.5f
        paint.typeface = fonts.regular
        paint.color = palette.headerSubtext
        val tagline = if (isBangla) {
            "ডিজিটাল রসিদ • ${receipt.khataName}"
        } else {
            "Digital Receipt • ${receipt.khataName}"
        }
        canvas.drawText(
            PdfDesignSystem.fitText(tagline, paint, 336f),
            PAGE_WIDTH / 2f,
            66f,
            paint
        )

        // Optional owner name & shop phone line
        val shopMeta = buildShopMetaLine(receipt.ownerName, receipt.businessPhone, isBangla)
        if (shopMeta.isNotEmpty()) {
            paint.textSize = 9.5f
            paint.color = palette.headerSubtext
            canvas.drawText(
                PdfDesignSystem.fitText(shopMeta, paint, 336f),
                PAGE_WIDTH / 2f,
                86f,
                paint
            )
        }

        // Receipt meta row (No + Date/Time)
        val leftX = 28f
        val rightX = PAGE_WIDTH - 28f
        var y = 128f

        paint.typeface = fonts.bold
        paint.textSize = 10f
        paint.color = palette.textSecondary
        paint.textAlign = Paint.Align.LEFT
        val rLabel = if (isBangla) "রসিদ নং" else "Receipt No"
        canvas.drawText(
            PdfDesignSystem.fitText("$rLabel: ${receipt.receiptNo}", paint, 155f),
            leftX,
            y,
            paint
        )

        paint.typeface = fonts.regular
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            PdfDesignSystem.fitText("${receipt.dateString}, ${receipt.timeString}", paint, 185f),
            rightX,
            y,
            paint
        )

        // Hairline divider
        y += 10f
        paint.style = Paint.Style.STROKE
        paint.color = palette.divider
        paint.strokeWidth = 0.8f
        canvas.drawLine(leftX, y, rightX, y, paint)

        // Customer info + status pill badge
        y += 22f
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = fonts.bold
        paint.textSize = 13f
        paint.color = palette.textPrimary
        val cLabel = if (isBangla) "কাস্টমার" else "Customer"
        canvas.drawText(
            PdfDesignSystem.fitText("$cLabel: ${receipt.customerName}", paint, 232f),
            leftX,
            y,
            paint
        )

        val pillText = if (isCredit) {
            if (isBangla) "পাওনা যোগ" else "Credit Added"
        } else {
            if (isBangla) "জমা গ্রহণ" else "Payment"
        }
        PdfDesignSystem.drawPillBadge(
            canvas = canvas,
            paint = paint,
            bold = fonts.bold,
            text = pillText,
            centerX = rightX - 42f,
            centerY = y - 4f,
            textColor = if (isCredit) palette.creditText else palette.paymentText,
            bgColor = if (isCredit) palette.creditBg else palette.paymentBg,
            borderColor = if (isCredit) palette.creditBorder else palette.paymentBorder,
            height = 17f,
            paddingH = 9f,
            fontSize = 8.5f,
            maxWidth = 92f
        )

        if (receipt.customerPhone.isNotBlank() || receipt.category.isNotBlank()) {
            y += 16f
            paint.typeface = fonts.regular
            paint.textSize = 10f
            paint.color = palette.textMuted
            paint.textAlign = Paint.Align.LEFT
            if (receipt.customerPhone.isNotBlank()) {
                val pLabel = if (isBangla) "মোবাইল" else "Phone"
                canvas.drawText(
                    PdfDesignSystem.fitText("$pLabel: ${receipt.customerPhone}", paint, 200f),
                    leftX,
                    y,
                    paint
                )
            }
            if (receipt.category.isNotBlank()) {
                paint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    PdfDesignSystem.fitText(receipt.category, paint, 130f),
                    rightX,
                    y,
                    paint
                )
            }
        }

        // Optional itemized breakdown table when qty/unitPrice/discount exist
        val hasItemized = (receipt.quantity != null && receipt.quantity > 0.0) ||
            (receipt.unitPrice != null && receipt.unitPrice > 0L) ||
            (receipt.discount != null && receipt.discount > 0L)

        if (hasItemized) {
            y += 16f
            y = drawItemizedTable(canvas, paint, fonts, palette, receipt, leftX, y, rightX - leftX, isBangla)
        }

        // Highlighted Balance Summary Card
        y += 14f
        val boxTop = y
        val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 9.5f
            color = palette.textSecondary
        }
        val wordsTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 9f
            color = palette.textMuted
        }
        val wordsLabel = if (isBangla) "কথায়: " else "In words: "
        val wordsContent = wordsLabel + AmountInWordsConverter.toTakaWords(receipt.transactionAmount, isBangla)
        val wordsHeight = PdfDesignSystem.measureWrappedHeight(wordsContent, wordsTextPaint, 312f, maxLines = 2)

        val noteLabel = if (isBangla) "বিবরণ: " else "Note: "
        val noteContent = if (receipt.note.isNotBlank()) noteLabel + receipt.note else ""
        val noteHeight = if (noteContent.isNotEmpty()) {
            PdfDesignSystem.measureWrappedHeight(noteContent, noteTextPaint, 312f, maxLines = 3)
        } else {
            0f
        }

        val boxHeight = 148f + wordsHeight + (if (noteHeight > 0f) noteHeight + 14f else 0f)
        val cardRect = RectF(leftX, boxTop, rightX, boxTop + boxHeight)

        paint.style = Paint.Style.FILL
        paint.color = palette.surfaceAlt
        canvas.drawRoundRect(cardRect, 10f, 10f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = palette.border
        canvas.drawRoundRect(cardRect, 10f, 10f, paint)

        var rowY = boxTop + 26f
        paint.style = Paint.Style.FILL
        paint.typeface = fonts.regular
        paint.textSize = 11f
        paint.color = palette.textSecondary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "পূর্বের জের" else "Previous Balance", leftX + 16f, rowY, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(BanglaUtils.formatTaka(receipt.previousBalance, isBangla = isBangla), rightX - 16f, rowY, paint)

        rowY += 28f
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = fonts.regular
        paint.textSize = 11f
        paint.color = palette.textSecondary
        canvas.drawText(
            if (isCredit) {
                if (isBangla) "পাওনা যোগ" else "Credit Added"
            } else {
                if (isBangla) "জমা গ্রহণ" else "Payment Received"
            },
            leftX + 16f,
            rowY,
            paint
        )
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = fonts.bold
        paint.textSize = 13.5f
        paint.color = if (isCredit) palette.creditText else palette.paymentText
        canvas.drawText(BanglaUtils.formatTaka(receipt.transactionAmount, isBangla = isBangla), rightX - 16f, rowY, paint)

        // Highlighted Current Balance sub-banner
        rowY += 16f
        val currentRect = RectF(leftX + 10f, rowY, rightX - 10f, rowY + 42f)
        paint.style = Paint.Style.FILL
        paint.color = if (palette.inkSaver) palette.neutralBg else palette.brandSoftBg
        canvas.drawRoundRect(currentRect, 7f, 7f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.9f
        paint.color = if (palette.inkSaver) palette.border else palette.brandBorder
        canvas.drawRoundRect(currentRect, 7f, 7f, paint)

        paint.style = Paint.Style.FILL
        paint.typeface = fonts.bold
        paint.textSize = 12f
        paint.color = palette.textPrimary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "বর্তমান জের" else "Current Balance", leftX + 22f, rowY + 25.5f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 15.5f
        paint.color = when {
            receipt.currentBalance > 0L -> palette.creditText
            receipt.currentBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }
        canvas.drawText(BanglaUtils.formatTaka(receipt.currentBalance, isBangla = isBangla), rightX - 22f, rowY + 26.5f, paint)

        // Amount in words
        var contentY = rowY + 54f
        PdfDesignSystem.drawWrappedText(canvas, wordsContent, wordsTextPaint, leftX + 16f, contentY, 312f, maxLines = 2)
        contentY += wordsHeight + 10f

        if (noteContent.isNotEmpty()) {
            paint.style = Paint.Style.STROKE
            paint.color = palette.divider
            paint.strokeWidth = 0.7f
            canvas.drawLine(leftX + 16f, contentY - 4f, rightX - 16f, contentY - 4f, paint)
            PdfDesignSystem.drawWrappedText(canvas, noteContent, noteTextPaint, leftX + 16f, contentY + 3f, 312f, maxLines = 3)
        }

        // Signature row near bottom
        val sigLineY = 550f
        PdfDesignSystem.drawSignatureRow(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            leftX = leftX + 8f,
            rightX = rightX - 8f,
            lineY = sigLineY,
            lineWidth = 112f,
            palette = palette,
            isBangla = isBangla
        )

        // Thank you message
        paint.style = Paint.Style.FILL
        paint.color = palette.textMuted
        paint.typeface = fonts.regular
        paint.textSize = 9.5f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            if (isBangla) "ধন্যবাদ! আবার আসবেন।" else "Thank you for your business!",
            PAGE_WIDTH / 2f,
            590f,
            paint
        )

        // Accurate Page X / Y footer
        PdfDesignSystem.drawPageFooter(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            pageWidth = PAGE_WIDTH,
            footerY = 618f,
            marginH = 24f,
            leftText = if (isBangla) "টালি খাতা প্রো — ডিজিটাল রসিদ" else "Tally Khata Pro — Digital Receipt",
            pageNumber = 1,
            totalPages = totalPages,
            palette = palette,
            isBangla = isBangla
        )
    }

    private fun drawItemizedTable(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        receipt: ReceiptData,
        x: Float,
        y: Float,
        w: Float,
        isBangla: Boolean
    ): Float {
        val headerH = 20f
        val rowH = 22f
        val hasDiscount = (receipt.discount ?: 0L) > 0L
        val totalH = headerH + rowH + (if (hasDiscount) rowH else 0f)

        // Outer border
        paint.style = Paint.Style.STROKE
        paint.color = palette.border
        paint.strokeWidth = 0.8f
        canvas.drawRoundRect(x, y, x + w, y + totalH, 6f, 6f, paint)

        // Header fill
        paint.style = Paint.Style.FILL
        paint.color = palette.tableHeaderBg
        canvas.drawRect(x + 0.5f, y + 0.5f, x + w - 0.5f, y + headerH, paint)

        paint.typeface = fonts.bold
        paint.textSize = 9f
        paint.color = palette.tableHeaderText
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "পরিমাণ (Qty)" else "Qty", x + 10f, y + 13.5f, paint)
        canvas.drawText(if (isBangla) "একক দর" else "Unit Price", x + w * 0.34f, y + 13.5f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (isBangla) "মোট" else "Line Total", x + w - 10f, y + 13.5f, paint)

        val qty = receipt.quantity ?: 1.0
        val qtyStr = formatQuantity(qty, isBangla)
        val discountAmt = receipt.discount ?: 0L
        val unitPrice = receipt.unitPrice ?: (receipt.transactionAmount + discountAmt)
        val lineSubtotal = if (receipt.unitPrice != null) {
            kotlin.math.round(qty * unitPrice).toLong()
        } else {
            receipt.transactionAmount + discountAmt
        }

        val r1Y = y + headerH + 14.5f
        paint.typeface = fonts.regular
        paint.textSize = 9.5f
        paint.color = palette.textPrimary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(qtyStr, x + 10f, r1Y, paint)
        canvas.drawText(BanglaUtils.formatTaka(unitPrice, isBangla = isBangla), x + w * 0.34f, r1Y, paint)
        paint.typeface = fonts.bold
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(BanglaUtils.formatTaka(lineSubtotal, isBangla = isBangla), x + w - 10f, r1Y, paint)

        if (hasDiscount) {
            val discY = y + headerH + rowH
            paint.style = Paint.Style.STROKE
            paint.color = palette.divider
            paint.strokeWidth = 0.6f
            canvas.drawLine(x + 8f, discY, x + w - 8f, discY, paint)

            paint.style = Paint.Style.FILL
            paint.typeface = fonts.regular
            paint.textSize = 9f
            paint.color = palette.textSecondary
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText(if (isBangla) "ছাড় (Discount)" else "Discount", x + 10f, discY + 14.5f, paint)
            paint.typeface = fonts.bold
            paint.color = palette.paymentText
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("−${BanglaUtils.formatTaka(receipt.discount ?: 0L, isBangla = isBangla)}", x + w - 10f, discY + 14.5f, paint)
        }

        return y + totalH
    }

    private fun drawAttachmentPageOnCanvas(
        canvas: Canvas,
        receipt: ReceiptData,
        bitmap: Bitmap,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        isBangla: Boolean,
        totalPages: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(android.graphics.Color.WHITE)

        val headerRect = RectF(16f, 16f, PAGE_WIDTH - 16f, 78f)
        paint.style = Paint.Style.FILL
        paint.color = palette.headerBg
        canvas.drawRoundRect(headerRect, 8f, 8f, paint)
        if (palette.inkSaver) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.2f
            paint.color = palette.headerBorder
            canvas.drawRoundRect(headerRect, 8f, 8f, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = palette.headerText
        paint.textSize = 14.5f
        paint.typeface = fonts.bold
        paint.textAlign = Paint.Align.CENTER
        val title = if (isBangla) "সংযুক্ত রসিদ / ছবি" else "Attached Receipt / Photo"
        canvas.drawText(PdfDesignSystem.fitText(title, paint, 336f), PAGE_WIDTH / 2f, 43f, paint)

        paint.textSize = 10f
        paint.typeface = fonts.regular
        paint.color = palette.headerSubtext
        val meta = if (isBangla) {
            "রসিদ নং: ${receipt.receiptNo} • ${receipt.customerName}"
        } else {
            "Receipt: ${receipt.receiptNo} • ${receipt.customerName}"
        }
        canvas.drawText(PdfDesignSystem.fitText(meta, paint, 336f), PAGE_WIDTH / 2f, 62f, paint)

        // Frame & preserve aspect ratio for attached photo
        val frameLeft = 20f
        val frameTop = 94f
        val frameRight = PAGE_WIDTH - 20f
        val frameBottom = 588f
        val frameWidth = frameRight - frameLeft
        val frameHeight = frameBottom - frameTop

        paint.style = Paint.Style.FILL
        paint.color = palette.surfaceAlt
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
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)

        paint.style = Paint.Style.STROKE
        paint.color = palette.border
        paint.strokeWidth = 1f
        canvas.drawRoundRect(frameLeft, frameTop, frameRight, frameBottom, 10f, 10f, paint)

        PdfDesignSystem.drawPageFooter(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            pageWidth = PAGE_WIDTH,
            footerY = 618f,
            marginH = 24f,
            leftText = if (isBangla) "টালি খাতা প্রো — সংযুক্ত ছবি" else "Tally Khata Pro — Attachment",
            pageNumber = 2,
            totalPages = totalPages,
            palette = palette,
            isBangla = isBangla
        )
    }

    private fun buildShopMetaLine(ownerName: String, phone: String, isBangla: Boolean): String {
        val parts = mutableListOf<String>()
        if (ownerName.isNotBlank()) parts.add(ownerName.trim())
        if (phone.isNotBlank()) {
            val label = if (isBangla) "ফোন: " else "Ph: "
            parts.add("$label${phone.trim()}")
        }
        return parts.joinToString("  •  ")
    }

    private fun formatQuantity(qty: Double, isBangla: Boolean): String {
        val raw = if (qty % 1.0 == 0.0) qty.toLong().toString() else String.format(java.util.Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
        return if (isBangla) {
            raw.map { ch ->
                if (ch in '0'..'9') BanglaUtils.toBanglaDigits((ch - '0').toLong())[0] else ch
            }.joinToString("")
        } else {
            raw
        }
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

    fun printReceiptFile(
        context: Context,
        file: File,
        customerName: String,
        isBangla: Boolean = true
    ): Boolean {
        val receiptsDir = File(context.cacheDir, "receipts")
        val jobName = if (isBangla) "রসিদ - $customerName" else "Receipt - $customerName"
        return PdfDesignSystem.printPdfFile(context, file, receiptsDir, jobName, isBangla)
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

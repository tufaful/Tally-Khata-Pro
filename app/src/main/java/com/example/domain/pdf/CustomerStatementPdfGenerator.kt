package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.entities.CustomerEntity
import com.example.data.entities.TransactionEntity
import com.example.domain.model.CustomerStatementPdfData
import com.example.domain.model.CustomerStatementRow
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a dedicated multi-page A4 Customer Ledger Statement PDF with running balance
 * after every transaction, visual Credit vs Payment ratio bar, amount in words, and signatures.
 */
object CustomerStatementPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 34f
    private const val CONTENT_W = PAGE_WIDTH - MARGIN_H * 2f
    private const val MIN_ROW_HEIGHT = 23f
    private const val TABLE_HEADER_HEIGHT = 24f
    private const val TOTAL_ROW_HEIGHT = 26f
    private const val CLOSING_BLOCK_HEIGHT = 96f
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 54f
    private const val MAX_PAGES = 50
    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    private const val FIRST_PAGE_TABLE_TOP = 296f
    private const val CONT_PAGE_TABLE_TOP = 60f

    private const val COL_DATE_X = MARGIN_H + 6f
    private const val COL_DATE_W = 64f
    private const val COL_TYPE_CX = MARGIN_H + 94f
    private const val COL_NOTE_X = MARGIN_H + 128f
    private const val COL_NOTE_W = 148f
    private const val COL_CREDIT_RIGHT = MARGIN_H + 356f
    private const val COL_PAYMENT_RIGHT = MARGIN_H + 436f
    private const val COL_BALANCE_RIGHT = PAGE_WIDTH - MARGIN_H - 6f
    private const val COL_NUM_W = 74f

    private data class MeasuredRow(
        val row: CustomerStatementRow,
        val height: Float
    )

    private data class PageSlice(
        val rows: List<MeasuredRow>,
        val showTotalRow: Boolean,
        val showClosingBlock: Boolean,
        val omittedCount: Int = 0
    )

    /**
     * Pure builder that sorts transactions chronologically and computes exact running balance
     * after each transaction (Credit adds to balance, Payment subtracts from balance).
     */
    fun buildStatementData(
        businessName: String,
        ownerName: String = "",
        businessPhone: String = "",
        khataName: String,
        customer: CustomerEntity,
        transactions: List<TransactionEntity>,
        generatedAt: String,
        isBangla: Boolean
    ): CustomerStatementPdfData {
        val sorted = transactions
            .filter { !it.isDeleted }
            .sortedWith(compareBy<TransactionEntity> { it.date }.thenBy { it.id })

        var runningBalance = 0L
        var totalCredit = 0L
        var totalPayment = 0L

        val rows = sorted.map { txn ->
            val type = TransactionType.fromString(txn.type)
            val creditAmt = if (type == TransactionType.CREDIT) txn.amount else 0L
            val paymentAmt = if (type == TransactionType.PAYMENT) txn.amount else 0L
            totalCredit += creditAmt
            totalPayment += paymentAmt
            runningBalance += (creditAmt - paymentAmt)

            val displayNote = txn.note.ifBlank { txn.category }
            CustomerStatementRow(
                dateString = BanglaUtils.formatDate(txn.date, isBangla = isBangla),
                type = type,
                note = displayNote,
                creditAmount = creditAmt,
                paymentAmount = paymentAmt,
                runningBalance = runningBalance
            )
        }

        // Fallback to stored balance if no transactions exist yet (e.g., opening balance scenario)
        val finalBalance = if (sorted.isEmpty()) customer.currentBalance else runningBalance

        return CustomerStatementPdfData(
            businessName = businessName,
            ownerName = ownerName,
            businessPhone = businessPhone,
            khataName = khataName,
            customerName = customer.name,
            customerPhone = customer.phone,
            customerAddress = customer.address,
            generatedAt = generatedAt,
            totalCredit = if (sorted.isEmpty()) customer.totalCredit else totalCredit,
            totalPayment = if (sorted.isEmpty()) customer.totalPayment else totalPayment,
            currentBalance = finalBalance,
            totalTransactions = sorted.size,
            rows = rows
        )
    }

    fun generateStatementPdf(
        context: Context,
        statement: CustomerStatementPdfData,
        isBangla: Boolean,
        inkSaver: Boolean = false
    ): File? {
        val pdfDocument = PdfDocument()
        return try {
            val fonts = PdfDesignSystem.loadFonts(context)
            val palette = PdfDesignSystem.palette(inkSaver)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = fonts.regular
                textSize = 8.2f
                color = palette.textSecondary
            }

            val measuredRows = statement.rows.map { row ->
                val noteStr = row.note.ifBlank { "—" }
                val wrappedH = PdfDesignSystem.measureWrappedHeight(noteStr, noteTextPaint, COL_NOTE_W, maxLines = 2)
                MeasuredRow(row, maxOf(MIN_ROW_HEIGHT, wrappedH + 9f))
            }

            val pages = paginateRows(measuredRows)
            val totalPages = pages.size

            pages.forEachIndexed { index, slice ->
                val pageNumber = index + 1
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawColor(android.graphics.Color.WHITE)

                var y = if (pageNumber == 1) {
                    drawFirstPageHeader(canvas, paint, fonts, palette, statement, isBangla)
                } else {
                    drawContinuationHeader(canvas, paint, fonts, palette, statement, isBangla)
                }

                y = drawTableHeader(canvas, paint, fonts, palette, y, isBangla)

                if (measuredRows.isEmpty() && pageNumber == 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = palette.textMuted
                    paint.typeface = fonts.regular
                    paint.textSize = 10.5f
                    paint.textAlign = Paint.Align.CENTER
                    canvas.drawText(
                        if (isBangla) "এই কাস্টমারের এখনো কোনো লেনদেন নেই" else "No transactions recorded for this customer",
                        PAGE_WIDTH / 2f,
                        y + 34f,
                        paint
                    )
                    y += 56f
                } else {
                    slice.rows.forEachIndexed { rIdx, measured ->
                        drawStatementRow(
                            canvas = canvas,
                            paint = paint,
                            fonts = fonts,
                            noteTextPaint = noteTextPaint,
                            palette = palette,
                            y = y,
                            measured = measured,
                            isEven = rIdx % 2 == 1,
                            isBangla = isBangla
                        )
                        y += measured.height
                    }

                    if (slice.showTotalRow && measuredRows.isNotEmpty()) {
                        drawGrandTotalRow(canvas, paint, fonts, palette, y, statement, isBangla)
                        y += TOTAL_ROW_HEIGHT
                    }

                    if (slice.omittedCount > 0) {
                        paint.style = Paint.Style.FILL
                        paint.color = palette.warningText
                        paint.typeface = fonts.bold
                        paint.textSize = 9f
                        paint.textAlign = Paint.Align.CENTER
                        val notice = if (isBangla) {
                            "নিরাপত্তা সীমার কারণে আরও ${BanglaUtils.toBanglaDigits(slice.omittedCount.toLong())} টি লেনদেন দেখানো হয়নি"
                        } else {
                            "${slice.omittedCount} more transactions omitted due to page limit"
                        }
                        canvas.drawText(notice, PAGE_WIDTH / 2f, y + 16f, paint)
                        y += 22f
                    }
                }

                if (slice.showClosingBlock) {
                    drawClosingBlock(canvas, paint, fonts, palette, y + 14f, statement, isBangla)
                }

                PdfDesignSystem.drawPageFooter(
                    canvas = canvas,
                    paint = paint,
                    fonts = fonts,
                    pageWidth = PAGE_WIDTH,
                    footerY = PAGE_HEIGHT - 26f,
                    marginH = MARGIN_H,
                    leftText = if (isBangla) "টালি খাতা প্রো — কাস্টমার লেজার স্টেটমেন্ট" else "Tally Khata Pro — Customer Statement",
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    palette = palette,
                    isBangla = isBangla
                )

                pdfDocument.finishPage(page)
            }

            val outputDir = File(context.cacheDir, "reports").apply { mkdirs() }
            cleanupOldCacheFiles(outputDir)

            val safeCustomer = SecurityUtils.sanitizeFileNameToken(statement.customerName, 20)
            val outputFile = File(outputDir, "statement_${safeCustomer}_${System.currentTimeMillis()}.pdf")
            if (!SecurityUtils.isFileInsideDirectory(outputFile, outputDir)) return null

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

    private fun paginateRows(rows: List<MeasuredRow>): List<PageSlice> {
        if (rows.isEmpty()) {
            return listOf(PageSlice(emptyList(), showTotalRow = false, showClosingBlock = true))
        }
        val slices = mutableListOf<PageSlice>()
        var idx = 0
        var pageNum = 1

        while (idx < rows.size && pageNum <= MAX_PAGES) {
            val startY = (if (pageNum == 1) FIRST_PAGE_TABLE_TOP else CONT_PAGE_TABLE_TOP) + TABLE_HEADER_HEIGHT
            val reserveNotice = if (pageNum == MAX_PAGES) 22f else 0f
            val pageRows = mutableListOf<MeasuredRow>()
            var y = startY

            while (idx < rows.size && y + rows[idx].height <= BOTTOM_LIMIT - reserveNotice) {
                pageRows.add(rows[idx])
                y += rows[idx].height
                idx++
            }

            val isLastChunk = idx >= rows.size
            if (isLastChunk) {
                val fitsTotal = y + TOTAL_ROW_HEIGHT <= BOTTOM_LIMIT
                val fitsClosing = fitsTotal && (y + TOTAL_ROW_HEIGHT + CLOSING_BLOCK_HEIGHT + 14f <= BOTTOM_LIMIT)
                if (fitsClosing || pageNum == MAX_PAGES) {
                    slices.add(PageSlice(pageRows, showTotalRow = fitsTotal, showClosingBlock = fitsClosing))
                } else {
                    slices.add(PageSlice(pageRows, showTotalRow = fitsTotal, showClosingBlock = false))
                    slices.add(PageSlice(emptyList(), showTotalRow = !fitsTotal, showClosingBlock = true))
                }
            } else {
                val omitted = if (pageNum == MAX_PAGES) rows.size - idx else 0
                slices.add(PageSlice(pageRows, showTotalRow = false, showClosingBlock = false, omittedCount = omitted))
            }
            pageNum++
        }

        return slices
    }

    private fun drawFirstPageHeader(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        statement: CustomerStatementPdfData,
        isBangla: Boolean
    ): Float {
        // Brand banner
        paint.style = Paint.Style.FILL
        paint.color = palette.headerBg
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, paint)
        if (palette.inkSaver) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = palette.headerBorder
            canvas.drawLine(0f, 88f, PAGE_WIDTH.toFloat(), 88f, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = palette.headerText
        paint.typeface = fonts.bold
        paint.textSize = 18.5f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(PdfDesignSystem.fitText(statement.businessName, paint, 320f), MARGIN_H, 34f, paint)

        paint.typeface = fonts.regular
        paint.textSize = 10f
        paint.color = palette.headerSubtext
        val shopSubtitle = if (isBangla) {
            "কাস্টমার লেজার স্টেটমেন্ট — ${statement.khataName}"
        } else {
            "Customer Ledger Statement — ${statement.khataName}"
        }
        canvas.drawText(PdfDesignSystem.fitText(shopSubtitle, paint, 320f), MARGIN_H, 54f, paint)

        val shopMeta = buildList {
            if (statement.ownerName.isNotBlank()) add(statement.ownerName.trim())
            if (statement.businessPhone.isNotBlank()) {
                add((if (isBangla) "ফোন: " else "Ph: ") + statement.businessPhone.trim())
            }
        }.joinToString("  •  ")
        if (shopMeta.isNotEmpty()) {
            paint.textSize = 9f
            canvas.drawText(PdfDesignSystem.fitText(shopMeta, paint, 320f), MARGIN_H, 71f, paint)
        }

        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = fonts.bold
        paint.textSize = 11f
        paint.color = palette.headerText
        canvas.drawText(if (isBangla) "হিসাব বিবরণী" else "STATEMENT", PAGE_WIDTH - MARGIN_H, 36f, paint)
        paint.typeface = fonts.regular
        paint.textSize = 8.8f
        paint.color = palette.headerSubtext
        val genLabel = if (isBangla) "তৈরি: ${statement.generatedAt}" else "Generated: ${statement.generatedAt}"
        canvas.drawText(PdfDesignSystem.fitText(genLabel, paint, 195f), PAGE_WIDTH - MARGIN_H, 56f, paint)

        // Customer profile card
        val cardTop = 102f
        val cardH = 54f
        val cardRect = RectF(MARGIN_H, cardTop, PAGE_WIDTH - MARGIN_H, cardTop + cardH)
        paint.style = Paint.Style.FILL
        paint.color = palette.surfaceAlt
        canvas.drawRoundRect(cardRect, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.9f
        paint.color = palette.border
        canvas.drawRoundRect(cardRect, 8f, 8f, paint)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = fonts.bold
        paint.textSize = 12.5f
        paint.color = palette.textPrimary
        val cTitle = if (isBangla) "কাস্টমার: ${statement.customerName}" else "Customer: ${statement.customerName}"
        canvas.drawText(PdfDesignSystem.fitText(cTitle, paint, 320f), MARGIN_H + 14f, cardTop + 23f, paint)

        paint.typeface = fonts.regular
        paint.textSize = 9.5f
        paint.color = palette.textSecondary
        val custDetails = buildList {
            if (statement.customerPhone.isNotBlank()) add((if (isBangla) "মোবাইল: " else "Phone: ") + statement.customerPhone)
            if (statement.customerAddress.isNotBlank()) add((if (isBangla) "ঠিকানা: " else "Address: ") + statement.customerAddress)
        }.joinToString("   •   ").ifBlank {
            if (isBangla) "যোগাযোগের তথ্য দেওয়া নেই" else "No contact details recorded"
        }
        canvas.drawText(PdfDesignSystem.fitText(custDetails, paint, CONTENT_W - 140f), MARGIN_H + 14f, cardTop + 41f, paint)

        val statusText = when {
            statement.currentBalance > 0L -> if (isBangla) "বকেয়া" else "DUE"
            statement.currentBalance < 0L -> if (isBangla) "অগ্রিম" else "ADVANCE"
            else -> if (isBangla) "পরিশোধিত" else "SETTLED"
        }
        PdfDesignSystem.drawPillBadge(
            canvas = canvas,
            paint = paint,
            bold = fonts.bold,
            text = statusText,
            centerX = PAGE_WIDTH - MARGIN_H - 46f,
            centerY = cardTop + cardH / 2f,
            textColor = when {
                statement.currentBalance > 0L -> palette.creditText
                statement.currentBalance < 0L -> palette.paymentText
                else -> palette.textPrimary
            },
            bgColor = when {
                statement.currentBalance > 0L -> palette.creditBg
                statement.currentBalance < 0L -> palette.paymentBg
                else -> palette.neutralBg
            },
            borderColor = when {
                statement.currentBalance > 0L -> palette.creditBorder
                statement.currentBalance < 0L -> palette.paymentBorder
                else -> palette.border
            },
            height = 18f,
            paddingH = 10f,
            fontSize = 8.5f,
            maxWidth = 84f
        )

        // 4 KPI boxes
        val kpiTop = cardTop + cardH + 12f
        val kpiH = 54f
        val gap = 10f
        val boxW = (CONTENT_W - gap * 3f) / 4f
        val balColor = when {
            statement.currentBalance > 0L -> palette.creditText
            statement.currentBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }

        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H, kpiTop, boxW, kpiH,
            if (isBangla) "মোট পাওনা" else "Total Credit",
            BanglaUtils.formatTaka(statement.totalCredit, isBangla = isBangla),
            palette.creditText, palette.creditBg
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap), kpiTop, boxW, kpiH,
            if (isBangla) "মোট জমা" else "Total Payment",
            BanglaUtils.formatTaka(statement.totalPayment, isBangla = isBangla),
            palette.paymentText, palette.paymentBg
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap) * 2f, kpiTop, boxW, kpiH,
            if (isBangla) "বর্তমান জের" else "Current Balance",
            BanglaUtils.formatTaka(statement.currentBalance, isBangla = isBangla),
            balColor, palette.surfaceAlt
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap) * 3f, kpiTop, boxW, kpiH,
            if (isBangla) "মোট লেনদেন" else "Transactions",
            if (isBangla) BanglaUtils.toBanglaDigits(statement.totalTransactions.toLong()) else statement.totalTransactions.toString(),
            palette.textPrimary, palette.surfaceAlt
        )

        // Credit vs Payment ratio bar
        val afterBarY = PdfDesignSystem.drawRatioBar(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            x = MARGIN_H,
            y = kpiTop + kpiH + 12f,
            w = CONTENT_W,
            creditAmount = statement.totalCredit,
            paymentAmount = statement.totalPayment,
            palette = palette,
            isBangla = isBangla
        )

        paint.style = Paint.Style.FILL
        paint.color = palette.textPrimary
        paint.typeface = fonts.bold
        paint.textSize = 11f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            if (isBangla) "লেনদেনের ধারাবাহিক বিবরণী (Running Balance)" else "Chronological Statement (Running Balance)",
            MARGIN_H,
            afterBarY + 14f,
            paint
        )

        return FIRST_PAGE_TABLE_TOP
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        statement: CustomerStatementPdfData,
        isBangla: Boolean
    ): Float {
        paint.style = Paint.Style.FILL
        paint.color = palette.headerBg
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, paint)
        if (palette.inkSaver) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            paint.color = palette.headerBorder
            canvas.drawLine(0f, 44f, PAGE_WIDTH.toFloat(), 44f, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = palette.headerText
        paint.typeface = fonts.bold
        paint.textSize = 11f
        paint.textAlign = Paint.Align.LEFT
        val rightLabel = if (isBangla) "হিসাব বিবরণী (চলমান)" else "Statement (cont.)"
        val rightW = paint.measureText(rightLabel)
        canvas.drawText(
            PdfDesignSystem.fitText("${statement.customerName} — ${statement.businessName}", paint, CONTENT_W - rightW - 16f),
            MARGIN_H,
            27f,
            paint
        )
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = fonts.regular
        paint.textSize = 9.5f
        paint.color = palette.headerSubtext
        canvas.drawText(rightLabel, PAGE_WIDTH - MARGIN_H, 27f, paint)
        return CONT_PAGE_TABLE_TOP
    }

    private fun drawSummaryBox(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        value: String,
        valueColor: Int,
        bgColor: Int
    ) {
        paint.style = Paint.Style.FILL
        paint.color = bgColor
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.9f
        paint.color = palette.border
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint)

        val maxW = (w - 16f).coerceAtLeast(10f)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = fonts.regular
        paint.textSize = 9f
        paint.color = palette.textMuted
        canvas.drawText(PdfDesignSystem.fitText(label, paint, maxW), x + 8f, y + 19f, paint)

        paint.typeface = fonts.bold
        paint.textSize = 11.5f
        paint.color = valueColor
        if (paint.measureText(value) > maxW) paint.textSize = 9.5f
        canvas.drawText(PdfDesignSystem.fitText(value, paint, maxW), x + 8f, y + 40f, paint)
    }

    private fun drawTableHeader(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        y: Float,
        isBangla: Boolean
    ): Float {
        paint.style = Paint.Style.FILL
        paint.color = palette.tableHeaderBg
        canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + TABLE_HEADER_HEIGHT, paint)

        paint.color = palette.tableHeaderText
        paint.typeface = fonts.bold
        paint.textSize = 8.8f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "তারিখ" else "Date", COL_DATE_X, y + 15.5f, paint)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(if (isBangla) "ধরন" else "Type", COL_TYPE_CX, y + 15.5f, paint)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "বিবরণ" else "Note", COL_NOTE_X, y + 15.5f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (isBangla) "পাওনা" else "Credit", COL_CREDIT_RIGHT, y + 15.5f, paint)
        canvas.drawText(if (isBangla) "জমা" else "Payment", COL_PAYMENT_RIGHT, y + 15.5f, paint)
        canvas.drawText(if (isBangla) "জের" else "Balance", COL_BALANCE_RIGHT, y + 15.5f, paint)

        return y + TABLE_HEADER_HEIGHT
    }

    private fun drawStatementRow(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        noteTextPaint: TextPaint,
        palette: PdfDesignSystem.PdfPalette,
        y: Float,
        measured: MeasuredRow,
        isEven: Boolean,
        isBangla: Boolean
    ) {
        val row = measured.row
        val h = measured.height
        val centerY = y + h / 2f

        if (isEven) {
            paint.style = Paint.Style.FILL
            paint.color = palette.surfaceAlt
            canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + h, paint)
        }

        paint.style = Paint.Style.FILL
        paint.typeface = fonts.regular
        paint.textSize = 8.2f
        paint.color = palette.textSecondary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(PdfDesignSystem.fitText(row.dateString, paint, COL_DATE_W), COL_DATE_X, centerY + 3f, paint)

        val isCredit = row.type == TransactionType.CREDIT
        PdfDesignSystem.drawPillBadge(
            canvas = canvas,
            paint = paint,
            bold = fonts.bold,
            text = if (isCredit) (if (isBangla) "পাওনা" else "Credit") else (if (isBangla) "জমা" else "Pay"),
            centerX = COL_TYPE_CX,
            centerY = centerY,
            textColor = if (isCredit) palette.creditText else palette.paymentText,
            bgColor = if (isCredit) palette.creditBg else palette.paymentBg,
            borderColor = if (isCredit) palette.creditBorder else palette.paymentBorder,
            height = 13.5f,
            paddingH = 5.5f,
            fontSize = 7.2f,
            maxWidth = 50f
        )

        val noteStr = row.note.ifBlank { "—" }
        val noteH = PdfDesignSystem.measureWrappedHeight(noteStr, noteTextPaint, COL_NOTE_W, maxLines = 2)
        PdfDesignSystem.drawWrappedText(canvas, noteStr, noteTextPaint, COL_NOTE_X, y + (h - noteH) / 2f, COL_NOTE_W, maxLines = 2)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 8.5f

        // Credit column
        if (row.creditAmount > 0L) {
            paint.typeface = fonts.bold
            paint.color = palette.creditText
            canvas.drawText(
                PdfDesignSystem.fitText(BanglaUtils.formatTaka(row.creditAmount, isBangla = isBangla), paint, COL_NUM_W),
                COL_CREDIT_RIGHT, centerY + 3f, paint
            )
        } else {
            paint.typeface = fonts.regular
            paint.color = palette.textMuted
            canvas.drawText("—", COL_CREDIT_RIGHT, centerY + 3f, paint)
        }

        // Payment column
        if (row.paymentAmount > 0L) {
            paint.typeface = fonts.bold
            paint.color = palette.paymentText
            canvas.drawText(
                PdfDesignSystem.fitText(BanglaUtils.formatTaka(row.paymentAmount, isBangla = isBangla), paint, COL_NUM_W),
                COL_PAYMENT_RIGHT, centerY + 3f, paint
            )
        } else {
            paint.typeface = fonts.regular
            paint.color = palette.textMuted
            canvas.drawText("—", COL_PAYMENT_RIGHT, centerY + 3f, paint)
        }

        // Running balance column
        paint.typeface = fonts.bold
        paint.color = when {
            row.runningBalance > 0L -> palette.creditText
            row.runningBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }
        canvas.drawText(
            PdfDesignSystem.fitText(BanglaUtils.formatTaka(row.runningBalance, isBangla = isBangla), paint, COL_NUM_W + 6f),
            COL_BALANCE_RIGHT, centerY + 3f, paint
        )

        paint.style = Paint.Style.STROKE
        paint.color = palette.divider
        paint.strokeWidth = 0.55f
        canvas.drawLine(MARGIN_H, y + h, PAGE_WIDTH - MARGIN_H, y + h, paint)
    }

    private fun drawGrandTotalRow(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        y: Float,
        statement: CustomerStatementPdfData,
        isBangla: Boolean
    ) {
        paint.style = Paint.Style.FILL
        paint.color = palette.grandTotalBg
        canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + TOTAL_ROW_HEIGHT, paint)

        paint.style = Paint.Style.STROKE
        paint.color = palette.brand
        paint.strokeWidth = 1f
        canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paint)
        canvas.drawLine(MARGIN_H, y + TOTAL_ROW_HEIGHT, PAGE_WIDTH - MARGIN_H, y + TOTAL_ROW_HEIGHT, paint)

        val textY = y + 17f
        paint.style = Paint.Style.FILL
        paint.typeface = fonts.bold
        paint.textSize = 9f
        paint.color = palette.textPrimary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "সর্বমোট (Grand Total)" else "Grand Total", COL_DATE_X, textY, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 8.8f
        paint.color = palette.creditText
        canvas.drawText(
            PdfDesignSystem.fitText(BanglaUtils.formatTaka(statement.totalCredit, isBangla = isBangla), paint, COL_NUM_W),
            COL_CREDIT_RIGHT, textY, paint
        )
        paint.color = palette.paymentText
        canvas.drawText(
            PdfDesignSystem.fitText(BanglaUtils.formatTaka(statement.totalPayment, isBangla = isBangla), paint, COL_NUM_W),
            COL_PAYMENT_RIGHT, textY, paint
        )
        paint.color = when {
            statement.currentBalance > 0L -> palette.creditText
            statement.currentBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }
        canvas.drawText(
            PdfDesignSystem.fitText(BanglaUtils.formatTaka(statement.currentBalance, isBangla = isBangla), paint, COL_NUM_W + 6f),
            COL_BALANCE_RIGHT, textY, paint
        )
    }

    private fun drawClosingBlock(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        topY: Float,
        statement: CustomerStatementPdfData,
        isBangla: Boolean
    ) {
        val wordsLabel = if (isBangla) "বর্তমান জের (কথায়): " else "Current Balance (in words): "
        val wordsText = wordsLabel + AmountInWordsConverter.toTakaWords(statement.currentBalance, isBangla)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = fonts.regular
            textSize = 9.2f
            color = palette.textSecondary
        }
        PdfDesignSystem.drawWrappedText(canvas, wordsText, tp, MARGIN_H, topY, CONTENT_W, maxLines = 2)

        PdfDesignSystem.drawSignatureRow(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            leftX = MARGIN_H + 16f,
            rightX = PAGE_WIDTH - MARGIN_H - 16f,
            lineY = topY + 66f,
            lineWidth = 148f,
            palette = palette,
            isBangla = isBangla
        )
    }

    fun shareStatementFile(
        context: Context,
        file: File,
        customerName: String,
        isBangla: Boolean
    ): Boolean {
        return try {
            val reportsDir = File(context.cacheDir, "reports")
            if (!SecurityUtils.isFileInsideDirectory(file, reportsDir)) return false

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
                    if (isBangla) "হিসাব বিবরণী — $customerName" else "Account Statement — $customerName"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    if (isBangla) "প্রিয় $customerName, আপনার সম্পূর্ণ হিসাব বিবরণী (PDF) সংযুক্ত করা হলো।"
                    else "Dear $customerName, please find your complete account statement (PDF) attached."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isBangla) "স্টেটমেন্ট শেয়ার করুন" else "Share Statement"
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

    fun printStatementFile(
        context: Context,
        file: File,
        customerName: String,
        isBangla: Boolean
    ): Boolean {
        val reportsDir = File(context.cacheDir, "reports")
        val jobName = if (isBangla) "স্টেটমেন্ট - $customerName" else "Statement - $customerName"
        return PdfDesignSystem.printPdfFile(context, file, reportsDir, jobName, isBangla)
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

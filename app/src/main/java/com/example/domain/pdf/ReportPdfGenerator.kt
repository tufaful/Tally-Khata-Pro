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
import com.example.domain.model.ReportPdfData
import com.example.domain.model.ReportPdfRow
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import java.io.File
import java.io.FileOutputStream

object ReportPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN_H = 34f
    private const val CONTENT_W = PAGE_WIDTH - MARGIN_H * 2f
    private const val MIN_ROW_HEIGHT = 24f
    private const val TOTAL_ROW_HEIGHT = 28f
    private const val TABLE_HEADER_HEIGHT = 25f
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 54f
    private const val MAX_PAGES = 50
    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    private const val FIRST_PAGE_TABLE_TOP = 240f
    private const val CONT_PAGE_TABLE_TOP = 60f

    private const val COL_DATE_X = MARGIN_H + 8f
    private const val COL_DATE_W = 72f
    private const val COL_CUST_X = MARGIN_H + 86f
    private const val COL_CUST_W = 136f
    private const val COL_TYPE_CX = MARGIN_H + 258f
    private const val COL_NOTE_X = MARGIN_H + 298f
    private const val COL_NOTE_W = 134f
    private const val COL_AMT_RIGHT = PAGE_WIDTH - MARGIN_H - 8f
    private const val COL_AMT_W = 84f

    private data class MeasuredRow(
        val row: ReportPdfRow,
        val height: Float
    )

    private data class PageSlice(
        val rows: List<MeasuredRow>,
        val showTotalRow: Boolean,
        val omittedCount: Int = 0
    )

    fun generateReportPdf(
        context: Context,
        report: ReportPdfData,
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
                textSize = 8.5f
                color = palette.textSecondary
            }

            val measuredRows = report.rows.map { row ->
                val noteStr = row.note.ifBlank { "—" }
                val wrappedH = PdfDesignSystem.measureWrappedHeight(noteStr, noteTextPaint, COL_NOTE_W, maxLines = 2)
                val rowH = maxOf(MIN_ROW_HEIGHT, wrappedH + 10f)
                MeasuredRow(row, rowH)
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
                    drawFirstPageHeader(canvas, paint, fonts, palette, report, isBangla)
                } else {
                    drawContinuationHeader(canvas, paint, fonts, palette, report, isBangla)
                }

                y = drawTableHeader(canvas, paint, fonts, palette, y, isBangla)

                if (measuredRows.isEmpty() && pageNumber == 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = palette.textMuted
                    paint.typeface = fonts.regular
                    paint.textSize = 11f
                    paint.textAlign = Paint.Align.CENTER
                    val emptyMsg = if (isBangla) "নির্বাচিত সময়ে কোনো লেনদেন নেই" else "No transactions found for this period"
                    canvas.drawText(emptyMsg, PAGE_WIDTH / 2f, y + 36f, paint)
                } else {
                    slice.rows.forEachIndexed { rIdx, measured ->
                        drawTableRow(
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
                        drawGrandTotalRow(canvas, paint, fonts, palette, y, report, isBangla)
                        y += TOTAL_ROW_HEIGHT
                    }

                    if (slice.omittedCount > 0) {
                        paint.style = Paint.Style.FILL
                        paint.color = palette.warningText
                        paint.typeface = fonts.bold
                        paint.textSize = 9f
                        paint.textAlign = Paint.Align.CENTER
                        val notice = if (isBangla) {
                            "নিরাপত্তা সীমার কারণে আরও ${BanglaUtils.toBanglaDigits(slice.omittedCount.toLong())} টি লেনদেন দেখানো হয়নি (CSV ব্যবহার করুন)"
                        } else {
                            "${slice.omittedCount} more transactions omitted due to page limit (export CSV for all rows)"
                        }
                        canvas.drawText(notice, PAGE_WIDTH / 2f, y + 16f, paint)
                    }
                }

                PdfDesignSystem.drawPageFooter(
                    canvas = canvas,
                    paint = paint,
                    fonts = fonts,
                    pageWidth = PAGE_WIDTH,
                    footerY = PAGE_HEIGHT - 26f,
                    marginH = MARGIN_H,
                    leftText = if (isBangla) "টালি খাতা প্রো — অফলাইন আর্থিক রিপোর্ট" else "Tally Khata Pro — Offline Financial Report",
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    palette = palette,
                    isBangla = isBangla
                )
                pdfDocument.finishPage(page)
            }

            val outputDir = File(context.cacheDir, "reports").apply { mkdirs() }
            cleanupOldCacheFiles(outputDir)

            val safeKhata = SecurityUtils.sanitizeFileNameToken(report.khataName, 20)
            val outputFile = File(outputDir, "report_${safeKhata}_${System.currentTimeMillis()}.pdf")
            if (!SecurityUtils.isFileInsideDirectory(outputFile, outputDir)) return null

            FileOutputStream(outputFile).use { fos ->
                pdfDocument.writeTo(fos)
                fos.flush()
            }
            outputFile
        } catch (_: Exception) {
            null
        } finally {
            pdfDocument.close()
        }
    }

    private fun paginateRows(rows: List<MeasuredRow>): List<PageSlice> {
        if (rows.isEmpty()) return listOf(PageSlice(emptyList(), showTotalRow = false))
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

            val isLastDataChunk = idx >= rows.size
            if (isLastDataChunk) {
                if (y + TOTAL_ROW_HEIGHT <= BOTTOM_LIMIT || pageNum == MAX_PAGES) {
                    slices.add(PageSlice(pageRows, showTotalRow = (y + TOTAL_ROW_HEIGHT <= BOTTOM_LIMIT)))
                    if (y + TOTAL_ROW_HEIGHT > BOTTOM_LIMIT && pageNum < MAX_PAGES) {
                        slices.add(PageSlice(emptyList(), showTotalRow = true))
                    }
                } else {
                    slices.add(PageSlice(pageRows, showTotalRow = false))
                    slices.add(PageSlice(emptyList(), showTotalRow = true))
                }
            } else {
                val omitted = if (pageNum == MAX_PAGES) rows.size - idx else 0
                slices.add(PageSlice(pageRows, showTotalRow = false, omittedCount = omitted))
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
        report: ReportPdfData,
        isBangla: Boolean
    ): Float {
        // Brand banner
        paint.style = Paint.Style.FILL
        paint.color = palette.headerBg
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, paint)
        if (palette.inkSaver) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = palette.headerBorder
            canvas.drawLine(0f, 92f, PAGE_WIDTH.toFloat(), 92f, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = palette.headerText
        paint.typeface = fonts.bold
        paint.textSize = 19f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(PdfDesignSystem.fitText(report.businessName, paint, 320f), MARGIN_H, 36f, paint)

        paint.typeface = fonts.regular
        paint.textSize = 10.5f
        paint.color = palette.headerSubtext
        val subtitle = if (isBangla) {
            "আর্থিক হিসাব রিপোর্ট — ${report.khataName}"
        } else {
            "Financial Report — ${report.khataName}"
        }
        canvas.drawText(PdfDesignSystem.fitText(subtitle, paint, 320f), MARGIN_H, 56f, paint)

        val shopMeta = buildList {
            if (report.ownerName.isNotBlank()) add(report.ownerName.trim())
            if (report.businessPhone.isNotBlank()) {
                add((if (isBangla) "ফোন: " else "Ph: ") + report.businessPhone.trim())
            }
        }.joinToString("  •  ")
        if (shopMeta.isNotEmpty()) {
            paint.textSize = 9.5f
            canvas.drawText(PdfDesignSystem.fitText(shopMeta, paint, 320f), MARGIN_H, 74f, paint)
        }

        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = fonts.bold
        paint.textSize = 11.5f
        paint.color = palette.headerText
        canvas.drawText(PdfDesignSystem.fitText(report.periodLabel, paint, 195f), PAGE_WIDTH - MARGIN_H, 38f, paint)
        paint.typeface = fonts.regular
        paint.textSize = 9f
        paint.color = palette.headerSubtext
        val genLabel = if (isBangla) "তৈরি: ${report.generatedAt}" else "Generated: ${report.generatedAt}"
        canvas.drawText(PdfDesignSystem.fitText(genLabel, paint, 195f), PAGE_WIDTH - MARGIN_H, 58f, paint)

        // 4 KPI boxes
        val topY = 108f
        val boxHeight = 56f
        val gap = 10f
        val boxW = (CONTENT_W - gap * 3f) / 4f

        val netColor = when {
            report.netBalance > 0L -> palette.creditText
            report.netBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }

        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H, topY, boxW, boxHeight,
            label = if (isBangla) "মোট পাওনা" else "Total Credit",
            value = BanglaUtils.formatTaka(report.totalCredit, isBangla = isBangla),
            valueColor = palette.creditText,
            bgColor = palette.creditBg
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap), topY, boxW, boxHeight,
            label = if (isBangla) "মোট জমা" else "Total Payment",
            value = BanglaUtils.formatTaka(report.totalPayment, isBangla = isBangla),
            valueColor = palette.paymentText,
            bgColor = palette.paymentBg
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap) * 2f, topY, boxW, boxHeight,
            label = if (isBangla) "নিট বাকি" else "Net Balance",
            value = BanglaUtils.formatTaka(report.netBalance, isBangla = isBangla),
            valueColor = netColor,
            bgColor = palette.surfaceAlt
        )
        drawSummaryBox(
            canvas, paint, fonts, palette, MARGIN_H + (boxW + gap) * 3f, topY, boxW, boxHeight,
            label = if (isBangla) "মোট লেনদেন" else "Transactions",
            value = if (isBangla) BanglaUtils.toBanglaDigits(report.totalTransactions.toLong()) else report.totalTransactions.toString(),
            valueColor = palette.textPrimary,
            bgColor = palette.surfaceAlt
        )

        // Proportional Credit vs Payment visual ratio bar
        val barTopY = topY + boxHeight + 14f
        val afterBarY = PdfDesignSystem.drawRatioBar(
            canvas = canvas,
            paint = paint,
            fonts = fonts,
            x = MARGIN_H,
            y = barTopY,
            w = CONTENT_W,
            creditAmount = report.totalCredit,
            paymentAmount = report.totalPayment,
            palette = palette,
            isBangla = isBangla
        )

        val sectionY = afterBarY + 14f
        paint.style = Paint.Style.FILL
        paint.color = palette.textPrimary
        paint.typeface = fonts.bold
        paint.textSize = 11.5f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            if (isBangla) "লেনদেনের বিস্তারিত বিবরণ" else "Transaction Details",
            MARGIN_H,
            sectionY,
            paint
        )

        return FIRST_PAGE_TABLE_TOP
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfDesignSystem.PdfFonts,
        palette: PdfDesignSystem.PdfPalette,
        report: ReportPdfData,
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
        paint.textSize = 11.5f
        paint.textAlign = Paint.Align.LEFT
        val rightLabel = if (isBangla) "লেনদেনের তালিকা (চলমান)" else "Transactions (cont.)"
        val rightW = paint.measureText(rightLabel)
        canvas.drawText(
            PdfDesignSystem.fitText("${report.businessName} — ${report.periodLabel}", paint, CONTENT_W - rightW - 16f),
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

        val maxTextW = (w - 16f).coerceAtLeast(10f)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = fonts.regular
        paint.textSize = 9f
        paint.color = palette.textMuted
        canvas.drawText(PdfDesignSystem.fitText(label, paint, maxTextW), x + 8f, y + 20f, paint)

        paint.typeface = fonts.bold
        paint.textSize = 12f
        paint.color = valueColor
        if (paint.measureText(value) > maxTextW) paint.textSize = 10f
        canvas.drawText(PdfDesignSystem.fitText(value, paint, maxTextW), x + 8f, y + 41f, paint)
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
        paint.textSize = 9f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "তারিখ" else "Date", COL_DATE_X, y + 16f, paint)
        canvas.drawText(if (isBangla) "কাস্টমার" else "Customer", COL_CUST_X, y + 16f, paint)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(if (isBangla) "ধরন" else "Type", COL_TYPE_CX, y + 16f, paint)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "বিবরণ" else "Note", COL_NOTE_X, y + 16f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (isBangla) "পরিমাণ" else "Amount", COL_AMT_RIGHT, y + 16f, paint)

        return y + TABLE_HEADER_HEIGHT
    }

    private fun drawTableRow(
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
        paint.textSize = 8.5f
        paint.typeface = fonts.regular
        paint.textAlign = Paint.Align.LEFT
        paint.color = palette.textSecondary
        canvas.drawText(PdfDesignSystem.fitText(row.dateString, paint, COL_DATE_W), COL_DATE_X, centerY + 3f, paint)

        paint.color = palette.textPrimary
        paint.typeface = fonts.bold
        canvas.drawText(PdfDesignSystem.fitText(row.customerName, paint, COL_CUST_W), COL_CUST_X, centerY + 3f, paint)

        val isCredit = row.type == TransactionType.CREDIT
        val typeText = if (isCredit) {
            if (isBangla) "পাওনা" else "Credit"
        } else {
            if (isBangla) "জমা" else "Payment"
        }
        PdfDesignSystem.drawPillBadge(
            canvas = canvas,
            paint = paint,
            bold = fonts.bold,
            text = typeText,
            centerX = COL_TYPE_CX,
            centerY = centerY,
            textColor = if (isCredit) palette.creditText else palette.paymentText,
            bgColor = if (isCredit) palette.creditBg else palette.paymentBg,
            borderColor = if (isCredit) palette.creditBorder else palette.paymentBorder,
            height = 14f,
            paddingH = 6f,
            fontSize = 7.5f,
            maxWidth = 60f
        )

        val noteStr = row.note.ifBlank { "—" }
        val noteH = PdfDesignSystem.measureWrappedHeight(noteStr, noteTextPaint, COL_NOTE_W, maxLines = 2)
        val noteTopY = y + (h - noteH) / 2f
        PdfDesignSystem.drawWrappedText(canvas, noteStr, noteTextPaint, COL_NOTE_X, noteTopY, COL_NOTE_W, maxLines = 2)

        paint.style = Paint.Style.FILL
        paint.typeface = fonts.bold
        paint.textSize = 9f
        paint.color = if (isCredit) palette.creditText else palette.paymentText
        paint.textAlign = Paint.Align.RIGHT
        val prefix = if (isCredit) "+" else "−"
        val amtText = "$prefix${BanglaUtils.formatTaka(row.amount, isBangla = isBangla)}"
        canvas.drawText(PdfDesignSystem.fitText(amtText, paint, COL_AMT_W), COL_AMT_RIGHT, centerY + 3f, paint)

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
        report: ReportPdfData,
        isBangla: Boolean
    ) {
        val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + TOTAL_ROW_HEIGHT)
        paint.style = Paint.Style.FILL
        paint.color = palette.grandTotalBg
        canvas.drawRect(rect, paint)

        paint.style = Paint.Style.STROKE
        paint.color = palette.brand
        paint.strokeWidth = 1f
        canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paint)
        canvas.drawLine(MARGIN_H, y + TOTAL_ROW_HEIGHT, PAGE_WIDTH - MARGIN_H, y + TOTAL_ROW_HEIGHT, paint)

        val textY = y + 18f
        paint.style = Paint.Style.FILL
        paint.typeface = fonts.bold
        paint.textSize = 9.5f
        paint.color = palette.textPrimary
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "সর্বমোট (Grand Total)" else "Grand Total", COL_DATE_X, textY, paint)

        paint.textSize = 8.5f
        paint.color = palette.creditText
        val crText = (if (isBangla) "পাওনা: " else "Credit: ") + BanglaUtils.formatTaka(report.totalCredit, isBangla = isBangla)
        canvas.drawText(crText, COL_CUST_X + 20f, textY, paint)

        paint.color = palette.paymentText
        val pyText = (if (isBangla) "জমা: " else "Paid: ") + BanglaUtils.formatTaka(report.totalPayment, isBangla = isBangla)
        canvas.drawText(pyText, COL_NOTE_X - 10f, textY, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 9.5f
        paint.color = when {
            report.netBalance > 0L -> palette.creditText
            report.netBalance < 0L -> palette.paymentText
            else -> palette.textPrimary
        }
        canvas.drawText(
            PdfDesignSystem.fitText(BanglaUtils.formatTaka(report.netBalance, isBangla = isBangla), paint, COL_AMT_W + 10f),
            COL_AMT_RIGHT,
            textY,
            paint
        )
    }

    fun shareReportFile(context: Context, file: File, title: String, isBangla: Boolean): Boolean {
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
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(
                    Intent.EXTRA_TEXT,
                    if (isBangla) "$title — টালি খাতা প্রো" else "$title — Tally Khata Pro"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                intent,
                if (isBangla) "রিপোর্ট শেয়ার করুন" else "Share Report"
            )
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun printReportFile(context: Context, file: File, title: String, isBangla: Boolean): Boolean {
        val reportsDir = File(context.cacheDir, "reports")
        return PdfDesignSystem.printPdfFile(context, file, reportsDir, title, isBangla)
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

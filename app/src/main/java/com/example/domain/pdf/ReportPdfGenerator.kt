package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.domain.model.ReportPdfData
import com.example.domain.model.TransactionType
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import java.io.File
import java.io.FileOutputStream

object ReportPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN_H = 36f
    private const val ROW_HEIGHT = 24f
    private const val TEMP_FILE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun generateReportPdf(
        context: Context,
        report: ReportPdfData,
        isBangla: Boolean
    ): File? {
        val pdfDocument = PdfDocument()
        return try {
            val rows = report.rows
            var pageNumber = 1
            var rowIndex = 0
            val totalRows = rows.size

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

            while (rowIndex < totalRows || pageNumber == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawColor(Color.WHITE)

                var y: Float
                if (pageNumber == 1) {
                    y = drawFirstPageHeader(canvas, paint, bold, report, isBangla)
                } else {
                    y = drawContinuationHeader(canvas, paint, bold, report, isBangla)
                }

                // Table column header
                y = drawTableHeader(canvas, paint, bold, y, isBangla)

                val bottomLimit = PAGE_HEIGHT - 56f
                val maxPages = 50
                val reserveNoticeSpace = if (pageNumber == maxPages) ROW_HEIGHT else 0f
                if (totalRows == 0 && pageNumber == 1) {
                    paint.color = Color.parseColor("#64748B")
                    paint.typeface = Typeface.DEFAULT
                    paint.textSize = 11f
                    paint.textAlign = Paint.Align.CENTER
                    val emptyMsg = if (isBangla) "নির্বাচিত সময়ে কোনো লেনদেন নেই" else "No transactions found for this period"
                    canvas.drawText(emptyMsg, PAGE_WIDTH / 2f, y + 36f, paint)
                } else {
                    var isEven = false
                    while (rowIndex < totalRows && y + ROW_HEIGHT <= (bottomLimit - reserveNoticeSpace)) {
                        val row = rows[rowIndex]
                        drawTableRow(canvas, paint, bold, y, row, isEven, isBangla)
                        y += ROW_HEIGHT
                        rowIndex++
                        isEven = !isEven
                    }
                    if (pageNumber == maxPages && rowIndex < totalRows) {
                        val remaining = totalRows - rowIndex
                        paint.color = Color.parseColor("#B45309")
                        paint.typeface = bold
                        paint.textSize = 9.5f
                        paint.textAlign = Paint.Align.CENTER
                        val notice = if (isBangla) {
                            "নিরাপত্তা সীমার কারণে আরও ${BanglaUtils.toBanglaDigits(remaining.toLong())} টি লেনদেন দেখানো হয়নি (CSV ব্যবহার করুন)"
                        } else {
                            "$remaining more transactions omitted due to page limit (export CSV for all rows)"
                        }
                        canvas.drawText(notice, PAGE_WIDTH / 2f, y + 15.5f, paint)
                    }
                }

                // Footer
                drawFooter(canvas, paint, pageNumber, isBangla)
                pdfDocument.finishPage(page)
                pageNumber++

                // Safety cap against unexpected huge PDFs
                if (pageNumber > maxPages) break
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

    private fun drawFirstPageHeader(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        report: ReportPdfData,
        isBangla: Boolean
    ): Float {
        // Brand Emerald Teal banner
        paint.color = Color.parseColor("#006A60")
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, paint)

        paint.color = Color.WHITE
        paint.typeface = bold
        paint.textSize = 20f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(report.businessName.take(36), MARGIN_H, 40f, paint)

        paint.typeface = Typeface.DEFAULT
        paint.textSize = 11f
        val subtitle = if (isBangla) {
            "আর্থিক হিসাব রিপোর্ট — ${report.khataName.take(32)}"
        } else {
            "Financial Report — ${report.khataName.take(32)}"
        }
        canvas.drawText(subtitle, MARGIN_H, 62f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = bold
        paint.textSize = 12f
        canvas.drawText(report.periodLabel, PAGE_WIDTH - MARGIN_H, 40f, paint)
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 9.5f
        val genLabel = if (isBangla) "তৈরির সময়: ${report.generatedAt}" else "Generated: ${report.generatedAt}"
        canvas.drawText(genLabel, PAGE_WIDTH - MARGIN_H, 62f, paint)

        // Summary KPI strip (4 boxes)
        val topY = 108f
        val boxHeight = 58f
        val gap = 10f
        val totalW = PAGE_WIDTH - (MARGIN_H * 2)
        val boxW = (totalW - gap * 3) / 4f

        val netColor = when {
            report.netBalance > 0 -> "#006A60"
            report.netBalance < 0 -> "#B91C1C"
            else -> "#334155"
        }

        drawSummaryBox(
            canvas, paint, bold, MARGIN_H, topY, boxW, boxHeight,
            label = if (isBangla) "মোট পাওনা" else "Total Credit",
            value = BanglaUtils.formatTaka(report.totalCredit, isBangla = isBangla),
            valueColor = "#006A60",
            bgColor = "#F0FDFA"
        )
        drawSummaryBox(
            canvas, paint, bold, MARGIN_H + (boxW + gap), topY, boxW, boxHeight,
            label = if (isBangla) "মোট জমা" else "Total Payment",
            value = BanglaUtils.formatTaka(report.totalPayment, isBangla = isBangla),
            valueColor = "#B91C1C",
            bgColor = "#FEF2F2"
        )
        drawSummaryBox(
            canvas, paint, bold, MARGIN_H + (boxW + gap) * 2, topY, boxW, boxHeight,
            label = if (isBangla) "নিট বাকি" else "Net Balance",
            value = BanglaUtils.formatTaka(report.netBalance, isBangla = isBangla),
            valueColor = netColor,
            bgColor = "#F8FAFC"
        )
        drawSummaryBox(
            canvas, paint, bold, MARGIN_H + (boxW + gap) * 3, topY, boxW, boxHeight,
            label = if (isBangla) "মোট লেনদেন" else "Transactions",
            value = if (isBangla) BanglaUtils.toBanglaDigits(report.totalTransactions.toLong()) else report.totalTransactions.toString(),
            valueColor = "#0F172A",
            bgColor = "#F8FAFC"
        )

        val sectionY = topY + boxHeight + 26f
        paint.color = Color.parseColor("#0F172A")
        paint.typeface = bold
        paint.textSize = 12f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            if (isBangla) "লেনদেনের বিস্তারিত বিবরণ" else "Transaction Details",
            MARGIN_H,
            sectionY,
            paint
        )

        return sectionY + 10f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        report: ReportPdfData,
        isBangla: Boolean
    ): Float {
        paint.color = Color.parseColor("#006A60")
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, paint)

        paint.color = Color.WHITE
        paint.typeface = bold
        paint.textSize = 12f
        paint.textAlign = Paint.Align.LEFT
        val rightLabel = if (isBangla) "লেনদেনের তালিকা (চলমান)" else "Transactions (cont.)"
        val rightLabelW = paint.measureText(rightLabel)
        val availLeftW = (PAGE_WIDTH - MARGIN_H * 2) - rightLabelW - 16f
        canvas.drawText(fitText("${report.businessName} — ${report.periodLabel}", paint, availLeftW), MARGIN_H, 27f, paint)
        paint.textAlign = Paint.Align.RIGHT
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 10f
        canvas.drawText(rightLabel, PAGE_WIDTH - MARGIN_H, 27f, paint)
        return 62f
    }

    private fun drawSummaryBox(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        label: String,
        value: String,
        valueColor: String,
        bgColor: String
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor(bgColor)
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRoundRect(x, y, x + w, y + h, 8f, 8f, paint)

        val maxTextW = (w - 16f).coerceAtLeast(10f)

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.LEFT
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 9.5f
        paint.color = Color.parseColor("#64748B")
        canvas.drawText(fitText(label, paint, maxTextW), x + 8f, y + 20f, paint)

        paint.typeface = bold
        paint.textSize = 12f
        paint.color = Color.parseColor(valueColor)
        if (paint.measureText(value) > maxTextW) {
            paint.textSize = 10f
        }
        canvas.drawText(fitText(value, paint, maxTextW), x + 8f, y + 43f, paint)
    }

    private fun drawTableHeader(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        y: Float,
        isBangla: Boolean
    ): Float {
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 24f, paint)

        paint.color = Color.parseColor("#1E293B")
        paint.typeface = bold
        paint.textSize = 9.5f

        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(if (isBangla) "তারিখ" else "Date", MARGIN_H + 8f, y + 15.5f, paint)
        canvas.drawText(if (isBangla) "কাস্টমার" else "Customer", MARGIN_H + 92f, y + 15.5f, paint)
        canvas.drawText(if (isBangla) "ধরন" else "Type", MARGIN_H + 245f, y + 15.5f, paint)
        canvas.drawText(if (isBangla) "বিবরণ" else "Note", MARGIN_H + 310f, y + 15.5f, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(if (isBangla) "পরিমাণ" else "Amount", PAGE_WIDTH - MARGIN_H - 8f, y + 15.5f, paint)

        return y + 24f
    }

    private fun drawTableRow(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        y: Float,
        row: com.example.domain.model.ReportPdfRow,
        isEven: Boolean,
        isBangla: Boolean
    ) {
        if (isEven) {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F8FAFC")
            canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + ROW_HEIGHT, paint)
        }

        paint.style = Paint.Style.FILL
        paint.textSize = 9f
        paint.typeface = Typeface.DEFAULT
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.parseColor("#334155")
        canvas.drawText(fitText(row.dateString, paint, 78f), MARGIN_H + 8f, y + 15.5f, paint)

        paint.color = Color.parseColor("#0F172A")
        canvas.drawText(fitText(row.customerName, paint, 146f), MARGIN_H + 92f, y + 15.5f, paint)

        val isCredit = row.type == TransactionType.CREDIT
        paint.typeface = bold
        paint.color = Color.parseColor(if (isCredit) "#006A60" else "#B91C1C")
        val typeText = if (isCredit) {
            if (isBangla) "পাওনা" else "Credit"
        } else {
            if (isBangla) "জমা" else "Payment"
        }
        canvas.drawText(fitText(typeText, paint, 58f), MARGIN_H + 245f, y + 15.5f, paint)

        paint.typeface = Typeface.DEFAULT
        paint.color = Color.parseColor("#64748B")
        canvas.drawText(fitText(row.note.ifEmpty { "—" }, paint, 122f), MARGIN_H + 310f, y + 15.5f, paint)

        paint.typeface = bold
        paint.color = Color.parseColor(if (isCredit) "#006A60" else "#B91C1C")
        paint.textAlign = Paint.Align.RIGHT
        val prefix = if (isCredit) "+" else "−"
        val amtText = "$prefix${BanglaUtils.formatTaka(row.amount, isBangla = isBangla)}"
        canvas.drawText(
            fitText(amtText, paint, 82f),
            PAGE_WIDTH - MARGIN_H - 8f,
            y + 15.5f,
            paint
        )

        // Subtle row divider
        paint.color = Color.parseColor("#E2E8F0")
        paint.strokeWidth = 0.6f
        canvas.drawLine(MARGIN_H, y + ROW_HEIGHT, PAGE_WIDTH - MARGIN_H, y + ROW_HEIGHT, paint)
    }

    private fun drawFooter(
        canvas: Canvas,
        paint: Paint,
        pageNumber: Int,
        isBangla: Boolean
    ) {
        val footerY = PAGE_HEIGHT - 28f
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#94A3B8")
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 9f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            if (isBangla) "টালি খাতা প্রো — অফলাইন আর্থিক রিপোর্ট" else "Tally Khata Pro — Offline Financial Report",
            MARGIN_H,
            footerY,
            paint
        )
        paint.textAlign = Paint.Align.RIGHT
        val pageStr = if (isBangla) {
            "পৃষ্ঠা ${BanglaUtils.toBanglaDigits(pageNumber.toLong())}"
        } else {
            "Page $pageNumber"
        }
        canvas.drawText(pageStr, PAGE_WIDTH - MARGIN_H, footerY, paint)
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        val tp = TextPaint(paint)
        return TextUtils.ellipsize(text, tp, maxWidth, TextUtils.TruncateAt.END).toString()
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

    private fun cleanupOldCacheFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - TEMP_FILE_MAX_AGE_MS
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.lastModified() < cutoff) {
                f.delete()
            }
        }
    }
}

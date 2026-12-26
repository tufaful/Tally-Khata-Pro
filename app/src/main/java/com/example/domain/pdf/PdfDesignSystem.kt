package com.example.domain.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.security.SecurityUtils
import com.example.domain.utils.BanglaUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Shared visual tokens, bundled Hind Siliguri typography loader, drawing primitives,
 * and zero-permission Android PrintManager integration for all generated PDFs.
 */
object PdfDesignSystem {

    data class PdfPalette(
        val inkSaver: Boolean,
        val headerBg: Int,
        val headerText: Int,
        val headerSubtext: Int,
        val headerBorder: Int,
        val brand: Int,
        val brandSoftBg: Int,
        val brandBorder: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val textMuted: Int,
        val surfaceAlt: Int,
        val border: Int,
        val divider: Int,
        val creditText: Int,
        val creditBg: Int,
        val creditBorder: Int,
        val paymentText: Int,
        val paymentBg: Int,
        val paymentBorder: Int,
        val neutralBg: Int,
        val watermarkColor: Int,
        val warningText: Int,
        val tableHeaderBg: Int,
        val tableHeaderText: Int,
        val grandTotalBg: Int
    )

    data class PdfFonts(
        val regular: Typeface,
        val bold: Typeface
    )

    fun palette(inkSaver: Boolean): PdfPalette {
        return if (inkSaver) {
            PdfPalette(
                inkSaver = true,
                headerBg = Color.WHITE,
                headerText = Color.parseColor("#111827"),
                headerSubtext = Color.parseColor("#4B5563"),
                headerBorder = Color.parseColor("#374151"),
                brand = Color.parseColor("#1F2937"),
                brandSoftBg = Color.parseColor("#F9FAFB"),
                brandBorder = Color.parseColor("#9CA3AF"),
                textPrimary = Color.parseColor("#111827"),
                textSecondary = Color.parseColor("#374151"),
                textMuted = Color.parseColor("#6B7280"),
                surfaceAlt = Color.parseColor("#F9FAFB"),
                border = Color.parseColor("#D1D5DB"),
                divider = Color.parseColor("#E5E7EB"),
                creditText = Color.parseColor("#111827"),
                creditBg = Color.WHITE,
                creditBorder = Color.parseColor("#6B7280"),
                paymentText = Color.parseColor("#374151"),
                paymentBg = Color.parseColor("#F3F4F6"),
                paymentBorder = Color.parseColor("#9CA3AF"),
                neutralBg = Color.WHITE,
                watermarkColor = Color.argb(14, 17, 24, 39),
                warningText = Color.parseColor("#374151"),
                tableHeaderBg = Color.parseColor("#F3F4F6"),
                tableHeaderText = Color.parseColor("#111827"),
                grandTotalBg = Color.parseColor("#F3F4F6")
            )
        } else {
            PdfPalette(
                inkSaver = false,
                headerBg = Color.parseColor("#006A60"),
                headerText = Color.WHITE,
                headerSubtext = Color.parseColor("#CCFBF1"),
                headerBorder = Color.parseColor("#006A60"),
                brand = Color.parseColor("#006A60"),
                brandSoftBg = Color.parseColor("#F0FDFA"),
                brandBorder = Color.parseColor("#99F6E4"),
                textPrimary = Color.parseColor("#0F172A"),
                textSecondary = Color.parseColor("#334155"),
                textMuted = Color.parseColor("#64748B"),
                surfaceAlt = Color.parseColor("#F8FAFC"),
                border = Color.parseColor("#CBD5E1"),
                divider = Color.parseColor("#E2E8F0"),
                creditText = Color.parseColor("#006A60"),
                creditBg = Color.parseColor("#F0FDFA"),
                creditBorder = Color.parseColor("#5EEAD4"),
                paymentText = Color.parseColor("#B91C1C"),
                paymentBg = Color.parseColor("#FEF2F2"),
                paymentBorder = Color.parseColor("#FCA5A5"),
                neutralBg = Color.parseColor("#F8FAFC"),
                watermarkColor = Color.argb(18, 0, 106, 96),
                warningText = Color.parseColor("#B45309"),
                tableHeaderBg = Color.parseColor("#E2E8F0"),
                tableHeaderText = Color.parseColor("#1E293B"),
                grandTotalBg = Color.parseColor("#ECFEFF")
            )
        }
    }

    fun loadFonts(context: Context): PdfFonts {
        val regular = try {
            ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
        } catch (_: Throwable) {
            Typeface.DEFAULT
        }
        val bold = try {
            Typeface.create(regular, Typeface.BOLD)
        } catch (_: Throwable) {
            Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        return PdfFonts(regular = regular, bold = bold)
    }

    fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        val tp = TextPaint(paint)
        return TextUtils.ellipsize(text, tp, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    fun buildStaticLayout(
        text: String,
        textPaint: TextPaint,
        width: Int,
        maxLines: Int = 2,
        lineSpacingMult: Float = 1.15f
    ): StaticLayout {
        val safeWidth = width.coerceAtLeast(8)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, lineSpacingMult)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    fun measureWrappedHeight(
        text: String,
        textPaint: TextPaint,
        width: Float,
        maxLines: Int = 2,
        lineSpacingMult: Float = 1.15f
    ): Float {
        if (text.isBlank()) return 0f
        return buildStaticLayout(text, textPaint, width.toInt(), maxLines, lineSpacingMult).height.toFloat()
    }

    fun drawWrappedText(
        canvas: Canvas,
        text: String,
        textPaint: TextPaint,
        x: Float,
        topY: Float,
        width: Float,
        maxLines: Int = 2,
        lineSpacingMult: Float = 1.15f
    ): Float {
        if (text.isBlank()) return 0f
        val layout = buildStaticLayout(text, textPaint, width.toInt(), maxLines, lineSpacingMult)
        canvas.save()
        canvas.translate(x, topY)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    fun drawPillBadge(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        text: String,
        centerX: Float,
        centerY: Float,
        textColor: Int,
        bgColor: Int,
        borderColor: Int,
        height: Float = 15f,
        paddingH: Float = 7f,
        fontSize: Float = 8f,
        maxWidth: Float = Float.MAX_VALUE
    ) {
        paint.typeface = bold
        paint.textSize = fontSize
        val safeText = if (maxWidth < Float.MAX_VALUE) {
            fitText(text, paint, (maxWidth - paddingH * 2f).coerceAtLeast(8f))
        } else {
            text
        }
        val textW = paint.measureText(safeText)
        val pillW = (textW + paddingH * 2f).coerceAtMost(maxWidth)
        val rect = RectF(
            centerX - pillW / 2f,
            centerY - height / 2f,
            centerX + pillW / 2f,
            centerY + height / 2f
        )

        paint.style = Paint.Style.FILL
        paint.color = bgColor
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.7f
        paint.color = borderColor
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint)

        paint.style = Paint.Style.FILL
        paint.color = textColor
        paint.textAlign = Paint.Align.CENTER
        val fm = paint.fontMetrics
        val baseline = centerY - (fm.ascent + fm.descent) / 2f
        canvas.drawText(safeText, centerX, baseline, paint)
    }

    /**
     * Proportional Credit vs Payment ratio bar with percentage legend.
     */
    fun drawRatioBar(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfFonts,
        x: Float,
        y: Float,
        w: Float,
        creditAmount: Long,
        paymentAmount: Long,
        palette: PdfPalette,
        isBangla: Boolean
    ): Float {
        val safeCredit = creditAmount.coerceAtLeast(0L)
        val safePayment = paymentAmount.coerceAtLeast(0L)
        val total = (safeCredit + safePayment).toDouble()

        val creditFrac = if (total > 0.0) (safeCredit / total).toFloat() else 0.5f
        val creditPct = if (total > 0.0) kotlin.math.round(creditFrac * 100f).toInt() else 0
        val paymentPct = if (total > 0.0) 100 - creditPct else 0

        val barH = 10f
        val rect = RectF(x, y, x + w, y + barH)

        // Track background
        paint.style = Paint.Style.FILL
        paint.color = palette.divider
        canvas.drawRoundRect(rect, 5f, 5f, paint)

        if (total > 0.0) {
            canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(rect, 5f, 5f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            val creditW = w * creditFrac
            if (creditW > 0f) {
                paint.color = if (palette.inkSaver) Color.parseColor("#1F2937") else palette.creditText
                canvas.drawRect(x, y, x + creditW, y + barH, paint)
            }
            if (creditW < w) {
                paint.color = if (palette.inkSaver) Color.parseColor("#9CA3AF") else palette.paymentText
                canvas.drawRect(x + creditW, y, x + w, y + barH, paint)
            }
            canvas.restore()
        }

        val legendY = y + barH + 12f
        val creditPctText = if (isBangla) {
            "পাওনা: ${BanglaUtils.toBanglaDigits(creditPct.toLong())}%"
        } else {
            "Credit: $creditPct%"
        }
        val paymentPctText = if (isBangla) {
            "জমা: ${BanglaUtils.toBanglaDigits(paymentPct.toLong())}%"
        } else {
            "Payment: $paymentPct%"
        }

        // Left legend dot + text
        paint.style = Paint.Style.FILL
        paint.color = if (palette.inkSaver) Color.parseColor("#1F2937") else palette.creditText
        canvas.drawCircle(x + 4f, legendY - 3f, 3f, paint)
        paint.typeface = fonts.bold
        paint.textSize = 8.5f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(creditPctText, x + 11f, legendY, paint)

        // Right legend dot + text
        paint.color = if (palette.inkSaver) Color.parseColor("#6B7280") else palette.paymentText
        paint.textAlign = Paint.Align.RIGHT
        val pTextW = paint.measureText(paymentPctText)
        canvas.drawText(paymentPctText, x + w, legendY, paint)
        paint.color = if (palette.inkSaver) Color.parseColor("#9CA3AF") else palette.paymentText
        canvas.drawCircle(x + w - pTextW - 7f, legendY - 3f, 3f, paint)

        return legendY + 8f
    }

    fun drawSignatureRow(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfFonts,
        leftX: Float,
        rightX: Float,
        lineY: Float,
        lineWidth: Float,
        palette: PdfPalette,
        isBangla: Boolean
    ) {
        paint.style = Paint.Style.STROKE
        paint.color = palette.border
        paint.strokeWidth = 0.9f
        paint.pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        canvas.drawLine(leftX, lineY, leftX + lineWidth, lineY, paint)
        canvas.drawLine(rightX - lineWidth, lineY, rightX, lineY, paint)
        paint.pathEffect = null

        paint.style = Paint.Style.FILL
        paint.typeface = fonts.regular
        paint.textSize = 8.5f
        paint.color = palette.textMuted
        paint.textAlign = Paint.Align.CENTER

        canvas.drawText(
            if (isBangla) "কাস্টমারের স্বাক্ষর" else "Customer Signature",
            leftX + lineWidth / 2f,
            lineY + 12f,
            paint
        )
        canvas.drawText(
            if (isBangla) "বিক্রেতার স্বাক্ষর" else "Seller Signature",
            rightX - lineWidth / 2f,
            lineY + 12f,
            paint
        )
    }

    fun drawPageFooter(
        canvas: Canvas,
        paint: Paint,
        fonts: PdfFonts,
        pageWidth: Int,
        footerY: Float,
        marginH: Float,
        leftText: String,
        pageNumber: Int,
        totalPages: Int,
        palette: PdfPalette,
        isBangla: Boolean
    ) {
        // Subtle top divider line above footer
        paint.style = Paint.Style.STROKE
        paint.color = palette.divider
        paint.strokeWidth = 0.6f
        canvas.drawLine(marginH, footerY - 13f, pageWidth - marginH, footerY - 13f, paint)

        paint.style = Paint.Style.FILL
        paint.color = palette.textMuted
        paint.typeface = fonts.regular
        paint.textSize = 8.5f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(
            fitText(leftText, paint, pageWidth - marginH * 2f - 85f),
            marginH,
            footerY,
            paint
        )

        paint.textAlign = Paint.Align.RIGHT
        val pageStr = if (isBangla) {
            "পৃষ্ঠা ${BanglaUtils.toBanglaDigits(pageNumber.toLong())} / ${BanglaUtils.toBanglaDigits(totalPages.toLong())}"
        } else {
            "Page $pageNumber / $totalPages"
        }
        canvas.drawText(pageStr, pageWidth - marginH, footerY, paint)
    }

    fun drawWatermark(
        canvas: Canvas,
        paint: Paint,
        bold: Typeface,
        text: String,
        centerX: Float,
        centerY: Float,
        palette: PdfPalette,
        fontSize: Float = 44f
    ) {
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(-28f)
        paint.style = Paint.Style.FILL
        paint.typeface = bold
        paint.textSize = fontSize
        paint.color = palette.watermarkColor
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(text, 0f, fontSize * 0.35f, paint)
        canvas.restore()
    }

    /**
     * Streams a validated local PDF file directly into Android's system print preview
     * ("Print" or "Save as PDF") with zero additional manifest permissions.
     */
    fun printPdfFile(
        context: Context,
        file: File,
        allowedDir: File,
        jobName: String,
        isBangla: Boolean
    ): Boolean {
        return try {
            if (!SecurityUtils.isFileInsideDirectory(file, allowedDir) || !file.exists() || file.length() <= 0L) {
                return false
            }
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return false

            val safeJobName = jobName.ifBlank {
                if (isBangla) "টালি খাতা প্রো PDF" else "Tally Khata Pro PDF"
            }

            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    if (destination == null) {
                        callback?.onWriteFailed("Invalid print destination")
                        return
                    }
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                val buffer = ByteArray(8192)
                                while (true) {
                                    if (cancellationSignal?.isCanceled == true) {
                                        callback?.onWriteCancelled()
                                        return
                                    }
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                }
                                output.flush()
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message ?: "Print write error")
                    }
                }
            }

            printManager.print(safeJobName, adapter, null)
            true
        } catch (_: Throwable) {
            false
        }
    }
}

package com.example.domain.receipt

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

data class SketchStroke(
    val points: List<Pair<Float, Float>>,
    val colorArgb: Int,
    val strokeWidth: Float = 6f
)

object ReceiptAttachmentRenderer {

    /**
     * Renders a crisp digital cash-memo / receipt slip onto an Android Bitmap so users can
     * attach verified transaction slips even without a camera or external gallery app.
     */
    fun renderDigitalSlipBitmap(
        headerTitle: String,
        customerName: String,
        typeLabel: String,
        amountText: String,
        dateText: String,
        noteText: String,
        isCredit: Boolean,
        isBangla: Boolean
    ): Bitmap {
        val width = 720
        val padding = 44f
        val contentWidth = (width - padding * 2).toInt()

        val bitmap = Bitmap.createBitmap(width, 920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Warm receipt paper background
        canvas.drawColor(Color.parseColor("#FAF8F2"))

        // Outer border card
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8DDD8")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val cardRect = RectF(24f, 24f, width - 24f, 896f)
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)

        // Top accent header banner
        val accentColor = if (isCredit) Color.parseColor("#D84315") else Color.parseColor("#00796B")
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(cardRect, 28f, 28f, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(24f, 24f, width - 24f, 186f, headerPaint)
        canvas.restore()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            headerTitle.ifBlank { if (isBangla) "টালি খাতা প্রো" else "Tally Khata Pro" },
            width / 2f,
            96f,
            titlePaint
        )
        canvas.drawText(
            if (isBangla) "ডিজিটাল লেনদেন রসিদ" else "Digital Transaction Slip",
            width / 2f,
            144f,
            subtitlePaint
        )

        var y = 240f
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#607D8B")
            textSize = 22f
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C2526")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CFD8DC")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }

        // Date
        canvas.drawText(if (isBangla) "তারিখ ও সময়" else "Date & Time", padding, y, labelPaint)
        y += 38f
        canvas.drawText(dateText, padding, y, valuePaint)
        y += 34f
        canvas.drawLine(padding, y, width - padding, y, dashPaint)
        y += 46f

        // Customer
        canvas.drawText(if (isBangla) "কাস্টমার" else "Customer", padding, y, labelPaint)
        y += 40f
        val customerLayout = StaticLayout.Builder
            .obtain(customerName.ifBlank { "-" }, 0, customerName.ifBlank { "-" }.length, valuePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(padding, y - 24f)
        customerLayout.draw(canvas)
        canvas.restore()
        y += customerLayout.height + 18f

        // Type & Amount box
        val amountBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCredit) Color.parseColor("#FFF3E0") else Color.parseColor("#E0F2F1")
            style = Paint.Style.FILL
        }
        val amountBox = RectF(padding, y, width - padding, y + 148f)
        canvas.drawRoundRect(amountBox, 18f, 18f, amountBgPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bigAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(typeLabel, padding + 24f, y + 48f, badgePaint)
        canvas.drawText(amountText, padding + 24f, y + 114f, bigAmountPaint)
        y += 188f

        // Note / Items
        canvas.drawLine(padding, y, width - padding, y, dashPaint)
        y += 42f
        canvas.drawText(if (isBangla) "বিবরণ / পণ্যের নোট" else "Description / Item Note", padding, y, labelPaint)
        y += 16f
        val safeNote = noteText.ifBlank { if (isBangla) "কোনো অতিরিক্ত বিবরণ নেই" else "No additional note" }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#263238")
            textSize = 25f
        }
        val noteLayout = StaticLayout.Builder
            .obtain(safeNote, 0, safeNote.length, notePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1f)
            .setMaxLines(6)
            .build()
        canvas.save()
        canvas.translate(padding, y)
        noteLayout.draw(canvas)
        canvas.restore()

        // Footer watermark
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#78909C")
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            if (isBangla) "টালি খাতা প্রো দ্বারা সংরক্ষিত রসিদ" else "Verified Attachment • Tally Khata Pro",
            width / 2f,
            856f,
            footerPaint
        )

        return bitmap
    }

    /**
     * Renders freehand strokes (handwritten bill / signature / memo) onto a crisp receipt Bitmap.
     */
    fun renderSketchMemoBitmap(
        strokes: List<SketchStroke>,
        sourceWidth: Float,
        sourceHeight: Float,
        caption: String,
        dateText: String,
        isBangla: Boolean
    ): Bitmap {
        val outWidth = 720
        val outHeight = 640
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.parseColor("#FFFDF7"))

        // Header bar
        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00695C")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, outWidth.toFloat(), 84f, headerBg)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            if (isBangla) "হাতে লেখা মেমো / স্বাক্ষর" else "Handwritten Receipt / Signature",
            28f,
            52f,
            titlePaint
        )
        canvas.drawText(dateText, outWidth - 28f, 50f, datePaint)

        // Subtle ruled notebook lines
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#ECE8DC")
            strokeWidth = 1.5f
        }
        var lineY = 140f
        while (lineY < outHeight - 90f) {
            canvas.drawLine(24f, lineY, outWidth - 24f, lineY, linePaint)
            lineY += 56f
        }

        // Draw user strokes scaled to drawing area
        val drawTop = 96f
        val drawBottom = outHeight - 96f
        val safeW = sourceWidth.coerceAtLeast(1f)
        val safeH = sourceHeight.coerceAtLeast(1f)
        val scaleX = (outWidth - 48f) / safeW
        val scaleY = (drawBottom - drawTop) / safeH

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            strokePaint.color = stroke.colorArgb
            strokePaint.strokeWidth = (stroke.strokeWidth * ((scaleX + scaleY) / 2f)).coerceIn(4f, 16f)
            if (stroke.points.size == 1) {
                val (px, py) = stroke.points.first()
                strokePaint.style = Paint.Style.FILL
                canvas.drawCircle(24f + px * scaleX, drawTop + py * scaleY, strokePaint.strokeWidth / 2f, strokePaint)
                strokePaint.style = Paint.Style.STROKE
            } else {
                val path = Path()
                stroke.points.forEachIndexed { idx, (px, py) ->
                    val x = 24f + px * scaleX
                    val y = drawTop + py * scaleY
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                canvas.drawPath(path, strokePaint)
            }
        }

        // Footer caption
        val footerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1EFE7")
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, outHeight - 80f, outWidth.toFloat(), outHeight.toFloat(), footerBg)
        val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#263238")
            textSize = 23f
        }
        val safeCaption = caption.ifBlank {
            if (isBangla) "টালি খাতা প্রো • সংযুক্ত মেমো" else "Tally Khata Pro • Memo Attachment"
        }
        canvas.drawText(safeCaption.take(54), 28f, outHeight - 32f, captionPaint)

        return bitmap
    }
}

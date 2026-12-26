package com.example.ui.common

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.receipt.ReceiptAttachmentRenderer
import com.example.domain.receipt.SketchStroke
import com.example.domain.storage.AttachmentStorageManager
import com.example.domain.utils.BanglaUtils
import com.example.ui.theme.TallyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ReceiptSketchPadSection(
    isBangla: Boolean,
    initialCaption: String,
    timestamp: Long,
    isSaving: Boolean,
    onSavingChange: (Boolean) -> Unit,
    onAttachmentSelected: (uri: String, isNewFile: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = TallyTheme.colors

    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var activeStrokePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var sketchCanvasSize by remember { mutableStateOf(IntSize(640, 320)) }
    var sketchCaption by remember(initialCaption) { mutableStateOf(initialCaption) }
    val inkColors = listOf(
        MaterialTheme.colorScheme.onSurface,
        MaterialTheme.colorScheme.primary,
        colors.credit
    )
    var selectedInkIndex by remember { mutableIntStateOf(0) }
    val activeInkColor = inkColors.getOrElse(selectedInkIndex) { MaterialTheme.colorScheme.onSurface }
    val activeInkArgb = activeInkColor.toArgb()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                inkColors.forEachIndexed { idx, inkColor ->
                    val selected = idx == selectedInkIndex
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { selectedInkIndex = idx }
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape
                            )
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(inkColor)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            strokes.removeAt(strokes.lastIndex)
                        }
                    },
                    enabled = strokes.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = if (isBangla) "আগের ধাপ" else "Undo"
                    )
                }
                IconButton(
                    onClick = { strokes.clear() },
                    enabled = strokes.isNotEmpty()
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = if (isBangla) "সব মুছুন" else "Clear"
                    )
                }
            }
        }

        val canvasBgColor = MaterialTheme.colorScheme.surfaceVariant
        val guideLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(canvasBgColor)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .onSizeChanged { sketchCanvasSize = it }
                .pointerInput(activeInkArgb) {
                    detectTapGestures { tapOffset ->
                        strokes.add(
                            SketchStroke(
                                points = listOf(tapOffset.x to tapOffset.y),
                                colorArgb = activeInkArgb
                            )
                        )
                    }
                }
                .pointerInput(activeInkArgb) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            activeStrokePoints = listOf(startOffset.x to startOffset.y)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            activeStrokePoints = activeStrokePoints + (pos.x to pos.y)
                        },
                        onDragEnd = {
                            if (activeStrokePoints.isNotEmpty()) {
                                strokes.add(
                                    SketchStroke(
                                        points = activeStrokePoints,
                                        colorArgb = activeInkArgb
                                    )
                                )
                            }
                            activeStrokePoints = emptyList()
                        },
                        onDragCancel = {
                            activeStrokePoints = emptyList()
                        }
                    )
                }
                .testTag("sketch_canvas_area")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 42.dp.toPx()
                var yPos = step
                while (yPos < size.height) {
                    drawLine(
                        color = guideLineColor,
                        start = Offset(12.dp.toPx(), yPos),
                        end = Offset(size.width - 12.dp.toPx(), yPos),
                        strokeWidth = 1.dp.toPx()
                    )
                    yPos += step
                }

                fun drawStrokePoints(pts: List<Pair<Float, Float>>, color: Color, width: Float) {
                    if (pts.isEmpty()) return
                    if (pts.size == 1) {
                        val (x, y) = pts.first()
                        drawCircle(color = color, radius = width / 2f, center = Offset(x, y))
                    } else {
                        val path = Path()
                        pts.forEachIndexed { idx, (x, y) ->
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = width,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                strokes.forEach { stroke ->
                    drawStrokePoints(stroke.points, Color(stroke.colorArgb), stroke.strokeWidth)
                }
                if (activeStrokePoints.isNotEmpty()) {
                    drawStrokePoints(activeStrokePoints, activeInkColor, 6f)
                }
            }

            if (strokes.isEmpty() && activeStrokePoints.isEmpty()) {
                Text(
                    text = if (isBangla) {
                        "এখানে আঙুল দিয়ে লিখুন বা স্বাক্ষর করুন"
                    } else {
                        "Draw a note or sign here"
                    },
                    fontSize = 12.sp,
                    color = colors.mutedText,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        OutlinedTextField(
            value = sketchCaption,
            onValueChange = { sketchCaption = it.take(54) },
            label = { Text(if (isBangla) "মেমো শিরোনাম (ঐচ্ছিক)" else "Memo Caption (Optional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (isSaving) return@Button
                onSavingChange(true)
                val snapshot = strokes.toList()
                val dateStr = BanglaUtils.formatDate(timestamp, isBangla)
                scope.launch {
                    val savedUri = withContext(Dispatchers.Default) {
                        val bmp = ReceiptAttachmentRenderer.renderSketchMemoBitmap(
                            strokes = snapshot,
                            sourceWidth = sketchCanvasSize.width.toFloat(),
                            sourceHeight = sketchCanvasSize.height.toFloat(),
                            caption = sketchCaption,
                            dateText = dateStr,
                            isBangla = isBangla
                        )
                        try {
                            AttachmentStorageManager.saveBitmapToInternalStorage(context, bmp)
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                    }
                    onSavingChange(false)
                    if (savedUri != null) {
                        onAttachmentSelected(savedUri, true)
                    } else {
                        Toast.makeText(
                            context,
                            if (isBangla) "স্কেচ সংরক্ষণ করা যায়নি" else "Could not save sketch",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            enabled = !isSaving && (strokes.isNotEmpty() || sketchCaption.isNotBlank()),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_attach_sketch")
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isBangla) "স্কেচ রসিদ হিসেবে যুক্ত করুন" else "Attach Handwritten Memo",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

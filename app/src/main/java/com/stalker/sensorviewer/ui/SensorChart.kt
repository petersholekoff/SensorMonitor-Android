package com.stalker.sensorviewer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stalker.sensorviewer.data.Reading
import com.stalker.sensorviewer.data.TimeRange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun SensorChart(
    title: String,
    unit: String,
    color: Color,
    readings: List<Reading>,
    range: TimeRange,
    decimals: Int = 1,
    modifier: Modifier = Modifier
) {
    val valid = remember(readings) { readings.filter { it.value != null && it.timeMs > 0 } }
    val latest = valid.lastOrNull()
    val minVal = valid.minOfOrNull { it.value!! }
    val maxVal = valid.maxOfOrNull { it.value!! }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141821)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (latest != null) fmt(latest.value!!, decimals) + " " + unit else "—",
                    color = color,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (minVal != null && maxVal != null)
                    "min ${fmt(minVal, decimals)}  ·  max ${fmt(maxVal, decimals)} $unit  ·  ${valid.size} pts"
                else "No data for this period",
                color = Color(0xFF8A93A3),
                fontSize = 11.sp
            )
            Spacer(Modifier.height(8.dp))
            if (valid.isEmpty()) {
                Box(
                    Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF10141C), RoundedCornerShape(10.dp)),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text("No readings", color = Color(0xFF6B7280), fontSize = 13.sp)
                }
            } else {
                LineChart(
                    readings = readings,
                    color = color,
                    range = range,
                    decimals = decimals,
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
            }
        }
    }
}

@Composable
private fun LineChart(
    readings: List<Reading>,
    color: Color,
    range: TimeRange,
    decimals: Int,
    modifier: Modifier
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var inspectX by remember { mutableStateOf<Float?>(null) }

    val px = { dp: Dp -> with(density) { dp.toPx() } }
    val labelStyle = TextStyle(color = Color(0xFF7C8698), fontSize = 10.sp)
    val tipStyle = TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)

    Canvas(
        modifier = modifier
            .background(Color(0xFF10141C), RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset -> inspectX = offset.x },
                    onTap = { inspectX = null }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { inspectX = it.x },
                    onDragEnd = { inspectX = null },
                    onDragCancel = { inspectX = null }
                ) { change, _ -> inspectX = change.position.x }
            }
    ) {
        val left = px(44.dp)
        val right = px(10.dp)
        val top = px(14.dp)
        val bottom = px(26.dp)
        val w = size.width - left - right
        val h = size.height - top - bottom
        if (w <= 0 || h <= 0) return@Canvas

        val points = readings.filter { it.timeMs > 0 }
        if (points.isEmpty()) return@Canvas
        val tMin = points.first().timeMs.toDouble()
        val tMax = points.last().timeMs.toDouble()
        val tSpan = max(1.0, tMax - tMin)

        val values = points.mapNotNull { it.value }
        if (values.isEmpty()) return@Canvas
        var vMin = values.minOrNull()!!
        var vMax = values.maxOrNull()!!
        val pad = max((vMax - vMin) * 0.12, if (decimals == 0) 1.0 else 0.4)
        vMin -= pad
        vMax += pad
        val vSpan = max(0.0001, vMax - vMin)

        fun xOf(t: Long) = left + ((t - tMin) / tSpan * w).toFloat()
        fun yOf(v: Double) = top + (1 - (v - vMin) / vSpan) * h

        // horizontal grid + Y labels
        for (i in 0..4) {
            val y = top + h * i / 4f
            val v = vMax - vSpan * i / 4.0
            drawLine(
                color = Color(0xFF252B38),
                start = Offset(left, y),
                end = Offset(left + w, y),
                strokeWidth = 1f
            )
            drawText(
                textMeasurer = textMeasurer,
                text = fmt(v, if (vSpan > 40) 0 else decimals),
                style = labelStyle,
                topLeft = Offset(0f, y - 6f)
            )
        }

        // X labels
        val longRange = range.ordinal >= TimeRange.D7.ordinal
        val fmtX = SimpleDateFormat(if (longRange) "dd.MM" else "HH:mm", Locale.US)
        for (i in 0..3) {
            val frac = i / 3.0
            val x = left + (w * frac).toFloat()
            val t = (tMin + tSpan * frac).toLong()
            drawText(
                textMeasurer = textMeasurer,
                text = fmtX.format(Date(t)),
                style = labelStyle,
                topLeft = Offset(x - 18f, top + h + 7f)
            )
        }

        // segments split on nulls
        val segments = mutableListOf<List<Offset>>()
        var current = mutableListOf<Offset>()
        for (p in points) {
            if (p.value == null) {
                if (current.size >= 2) segments.add(current)
                current = mutableListOf()
            } else {
                current.add(Offset(xOf(p.timeMs), yOf(p.value!!).toFloat()))
            }
        }
        if (current.size >= 2) segments.add(current)

        val fillBrush = Brush.verticalGradient(
            colors = listOf(color.copy(alpha = 0.32f), color.copy(alpha = 0.0f)),
            startY = top,
            endY = top + h
        )

        fun smoothPath(pts: List<Offset>, closeArea: Boolean): Path {
            val path = Path()
            path.moveTo(pts[0].x, pts[0].y)
            if (pts.size == 2) {
                path.lineTo(pts[1].x, pts[1].y)
            } else {
                for (i in 1 until pts.size - 1) {
                    val midX = (pts[i].x + pts[i + 1].x) / 2f
                    val midY = (pts[i].y + pts[i + 1].y) / 2f
                    path.quadraticBezierTo(pts[i].x, pts[i].y, midX, midY)
                }
                path.lineTo(pts.last().x, pts.last().y)
            }
            if (closeArea) {
                path.lineTo(pts.last().x, top + h)
                path.lineTo(pts[0].x, top + h)
                path.close()
            }
            return path
        }

        for (seg in segments) {
            drawPath(smoothPath(seg, true), brush = fillBrush)
            drawPath(
                smoothPath(seg, false),
                color = color,
                style = Stroke(width = px(2.4.dp), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // last point marker
        val lastPt = segments.lastOrNull()?.lastOrNull()
        if (lastPt != null) {
            drawCircle(color = color.copy(alpha = 0.25f), radius = px(8.dp), center = lastPt)
            drawCircle(color = color, radius = px(4.dp), center = lastPt)
            drawCircle(color = Color.White, radius = px(2.dp), center = lastPt)
        }

        // touch inspection
        val ix = inspectX
        if (ix != null && ix >= left && ix <= left + w) {
            val t = tMin + ((ix - left) / w) * tSpan
            val nearest = points.filter { it.value != null }.minByOrNull { kotlin.math.abs(it.timeMs.toDouble() - t) }
            if (nearest != null && nearest.value != null) {
                val nx = xOf(nearest.timeMs)
                val ny = yOf(nearest.value!!).toFloat()
                drawLine(
                    color = Color(0xFF8A93A3).copy(alpha = 0.7f),
                    start = Offset(nx, top),
                    end = Offset(nx, top + h),
                    strokeWidth = 1f
                )
                drawCircle(color = Color.White, radius = px(4.dp), center = Offset(nx, ny))
                drawCircle(color = color, radius = px(2.5.dp), center = Offset(nx, ny))
                val text = fmt(nearest.value!!, decimals) + " " + (if (decimals == 0) "hPa" else "")
                val timeText = SimpleDateFormat(if (longRange) "dd.MM HH:mm" else "HH:mm", Locale.US).format(Date(nearest.timeMs))
                val layout = textMeasurer.measure(text, tipStyle)
                val boxW = max(layout.size.width.toFloat(), 72f) + px(14.dp)
                val boxH = px(42.dp)
                val bx = (nx - boxW / 2f).coerceIn(left, left + w - boxW)
                drawRoundRect(
                    color = Color(0xFF222836),
                    topLeft = Offset(bx, top + 2f),
                    size = Size(boxW, boxH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(px(6.dp))
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = text,
                    style = tipStyle,
                    topLeft = Offset(bx + px(7.dp), top + px(5.dp))
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = timeText,
                    style = labelStyle,
                    topLeft = Offset(bx + px(7.dp), top + px(23.dp))
                )
            }
        }
    }
}

private fun fmt(v: Double, decimals: Int): String = "%.${decimals}f".format(Locale.US, v)

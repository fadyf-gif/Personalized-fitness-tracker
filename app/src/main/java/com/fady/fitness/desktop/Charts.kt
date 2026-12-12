package com.fady.fitness.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

internal class ChartSeries(
    val label: String,
    val unit: String,
    val color: Color,
    /** One entry per session date; null where that session did not record this variable. */
    val values: List<Double?>,
    val formatter: ((Double) -> String)? = null
) {
    fun format(v: Double): String = formatter?.invoke(v) ?: formatNumber(v)
}

private data class AxisRange(val lo: Double, val hi: Double)

private fun axisRange(values: List<Double>): AxisRange {
    val min = values.min()
    val max = values.max()
    if (max - min < 1e-9) {
        val pad = if (max == 0.0) 1.0 else abs(max) * 0.1
        val lo = if (min >= 0.0 && min - pad < 0.0) 0.0 else min - pad
        return AxisRange(lo, max + pad)
    }
    val pad = (max - min) * 0.12
    val lo = if (min >= 0.0 && min - pad < 0.0) 0.0 else min - pad
    return AxisRange(lo, max + pad)
}

/** The plotting rectangle inside the canvas, leaving room for axis labels. */
private fun Density.plot(width: Float, height: Float, hasRight: Boolean): Rect {
    val left = 54.dp.toPx()
    val right = if (hasRight) 54.dp.toPx() else 18.dp.toPx()
    val top = 14.dp.toPx()
    val bottom = 30.dp.toPx()
    return Rect(left, top, (width - right).coerceAtLeast(left + 1f), (height - bottom).coerceAtLeast(top + 1f))
}

private fun xPositions(dates: List<Long>, rect: Rect, inset: Float): List<Float> {
    val n = dates.size
    if (n == 0) return emptyList()
    if (n == 1) return listOf(rect.center.x)
    val l = rect.left + inset
    val w = (rect.width - 2 * inset).coerceAtLeast(1f)
    val min = dates.min()
    val max = dates.max()
    return if (max > min) dates.map { l + w * ((it - min).toFloat() / (max - min).toFloat()) }
    else dates.indices.map { l + w * it / (n - 1).toFloat() }
}

@Composable
internal fun ChartLegend(left: ChartSeries, right: ChartSeries? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        listOfNotNull(left, right).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.size(9.dp).background(s.color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("${s.label} (${s.unit})", color = MutedText, fontSize = 11.sp)
            }
        }
    }
}

/**
 * Smooth line chart over session dates. One series uses the left axis; an optional second series
 * uses its own right axis. The curves animate in, and hovering shows a tooltip for the nearest session.
 */
@Composable
internal fun LineChart(
    dates: List<Long>,
    left: ChartSeries,
    right: ChartSeries? = null,
    modifier: Modifier = Modifier,
    animationKey: Any = Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey, dates.size) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
    }
    val measurer = rememberTextMeasurer()
    var hover by remember { mutableStateOf<Int?>(null) }
    val hasRight = right != null
    val spansYears = dates.isNotEmpty() &&
        formatShortDate(dates.min(), true).takeLast(2) != formatShortDate(dates.max(), true).takeLast(2)

    Canvas(
        modifier.pointerInput(dates, hasRight) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    val pos = event.changes.firstOrNull()?.position
                    if (event.type == PointerEventType.Exit || pos == null) {
                        hover = null
                    } else {
                        val rect = plot(size.width.toFloat(), size.height.toFloat(), hasRight)
                        val xs = xPositions(dates, rect, 14.dp.toPx())
                        hover = xs.indices.minByOrNull { abs(xs[it] - pos.x) }
                    }
                }
            }
        }
    ) {
        val leftValues = left.values.filterNotNull()
        if (dates.isEmpty() || leftValues.isEmpty()) return@Canvas
        val rect = plot(size.width, size.height, hasRight)
        val xs = xPositions(dates, rect, 14.dp.toPx())
        val leftRange = axisRange(leftValues)
        val rightValues = right?.values?.filterNotNull().orEmpty()
        val rightRange = if (rightValues.isNotEmpty()) axisRange(rightValues) else null
        val ticks = 4
        val grid = Color(0xFF2A3B55)

        // grid + axis labels
        for (i in 0..ticks) {
            val y = rect.bottom - rect.height * i / ticks
            drawLine(grid, Offset(rect.left, y), Offset(rect.right, y), strokeWidth = 1.dp.toPx())
            val lv = leftRange.lo + (leftRange.hi - leftRange.lo) * i / ticks
            val ll = measurer.measure(left.format(lv), TextStyle(color = left.color, fontSize = 10.sp))
            drawText(ll, topLeft = Offset(rect.left - 8.dp.toPx() - ll.size.width, y - ll.size.height / 2f))
            if (right != null && rightRange != null) {
                val rv = rightRange.lo + (rightRange.hi - rightRange.lo) * i / ticks
                val rl = measurer.measure(right.format(rv), TextStyle(color = right.color, fontSize = 10.sp))
                drawText(rl, topLeft = Offset(rect.right + 8.dp.toPx(), y - rl.size.height / 2f))
            }
        }

        // date labels
        val n = dates.size
        val maxLabels = (rect.width / 86.dp.toPx()).toInt().coerceAtLeast(1)
        val labelIndices = when {
            n <= maxLabels -> (0 until n).toList()
            maxLabels == 1 -> listOf(n - 1)
            else -> (0 until maxLabels).map { (it * (n - 1).toFloat() / (maxLabels - 1)).roundToInt() }.distinct()
        }
        labelIndices.forEach { idx ->
            val tl = measurer.measure(formatShortDate(dates[idx], spansYears), TextStyle(color = MutedText, fontSize = 10.sp))
            val x = (xs[idx] - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width)
            drawText(tl, topLeft = Offset(x, rect.bottom + 8.dp.toPx()))
        }

        fun pointsOf(series: ChartSeries, range: AxisRange): List<Pair<Offset, Int>> =
            series.values.mapIndexedNotNull { i, v ->
                if (v == null || i >= xs.size) null
                else Offset(xs[i], rect.bottom - ((v - range.lo) / (range.hi - range.lo)).toFloat() * rect.height) to i
            }

        fun drawCurve(series: ChartSeries, range: AxisRange, fill: Boolean) {
            val pts = pointsOf(series, range)
            if (pts.isEmpty()) return
            if (pts.size > 1) {
                val path = Path().apply {
                    moveTo(pts[0].first.x, pts[0].first.y)
                    for (k in 1 until pts.size) {
                        val a = pts[k - 1].first
                        val b = pts[k].first
                        val mx = (a.x + b.x) / 2f
                        cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                    }
                }
                if (fill) {
                    val area = Path().apply {
                        addPath(path)
                        lineTo(pts.last().first.x, rect.bottom)
                        lineTo(pts.first().first.x, rect.bottom)
                        close()
                    }
                    drawPath(
                        area,
                        Brush.verticalGradient(
                            listOf(series.color.copy(alpha = 0.26f), Color.Transparent),
                            startY = rect.top, endY = rect.bottom
                        )
                    )
                }
                drawPath(path, series.color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            pts.forEach { (o, i) ->
                val big = hover == i
                drawCircle(Midnight, (if (big) 8 else 6).dp.toPx(), o)
                drawCircle(series.color, (if (big) 6f else 4.5f).dp.toPx(), o)
            }
        }

        val reveal = rect.left + (rect.width + 30.dp.toPx()) * progress.value
        val drawLayers = {
            drawCurve(left, leftRange, true)
            if (right != null && rightRange != null) drawCurve(right, rightRange, false)
        }
        if (progress.value >= 0.999f) drawLayers()
        else clipRect(left = 0f, top = 0f, right = reveal, bottom = size.height) { drawLayers() }

        // tooltip
        val h = hover
        if (h != null && h in xs.indices && progress.value >= 0.999f) {
            val x = xs[h]
            drawLine(
                AccentCyan.copy(alpha = 0.5f), Offset(x, rect.top), Offset(x, rect.bottom),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
            val lines = mutableListOf(formatDate(dates[h]) to InkWhite)
            left.values.getOrNull(h)?.let { lines += "${left.label}: ${left.format(it)} ${left.unit}" to left.color }
            right?.values?.getOrNull(h)?.let { lines += "${right.label}: ${right.format(it)} ${right.unit}" to right.color }
            val layouts = lines.mapIndexed { idx, (text, color) ->
                measurer.measure(
                    text,
                    TextStyle(color = color, fontSize = 11.sp, fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium)
                )
            }
            val pad = 10.dp.toPx()
            val boxW = (layouts.maxOf { it.size.width } + 2 * pad)
            val boxH = layouts.sumOf { it.size.height } + 2 * pad
            var bx = x + 14.dp.toPx()
            if (bx + boxW > size.width) bx = x - 14.dp.toPx() - boxW
            bx = bx.coerceAtLeast(0f)
            val by = rect.top + 6.dp.toPx()
            drawRoundRect(Color(0xF00B1A3F), Offset(bx, by), Size(boxW, boxH), CornerRadius(10.dp.toPx()))
            drawRoundRect(
                AccentCyan.copy(alpha = 0.6f), Offset(bx, by), Size(boxW, boxH), CornerRadius(10.dp.toPx()),
                style = Stroke(1.dp.toPx())
            )
            var ty = by + pad
            layouts.forEach { tl ->
                drawText(tl, topLeft = Offset(bx + pad, ty))
                ty += tl.size.height
            }
        }
    }
}

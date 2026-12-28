package com.lsing.timego.ui.common

import com.lsing.timego.ui.theme.PlateYellow
import com.lsing.timego.ui.theme.PlateSteel
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.LedgerFigureHero
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.ui.theme.PlateBlue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

private val AxisDate = DateTimeFormatter.ofPattern("d MMM")

internal data class AvgLabelPlacement(
    val x: Float,
    val baselineY: Float,
    val alignLeft: Boolean,
)

/**
 * Places the dashed average line's `"avg NN"` label at the right end of the plot by default,
 * moving it to the left end (inside [plotLeft]) whenever it would overlap the latest-point value
 * tag or halo. Flips below [averageY] if placing above would clip past y = 0.
 */
internal fun resolveAvgLabelPlacement(
    plotLeft: Float,
    plotRight: Float,
    averageY: Float,
    labelWidth: Float,
    labelHeight: Float,
    labelGap: Float,
    tagLeft: Float,
    tagTop: Float,
    tagRight: Float,
    tagBottom: Float,
    haloCenterX: Float,
    haloCenterY: Float,
    haloRadius: Float,
    clearancePx: Float = 4f,
): AvgLabelPlacement {
    val aboveBaseline = averageY - labelGap
    val baselineY = if (aboveBaseline - labelHeight >= 0f) {
        aboveBaseline
    } else {
        averageY + labelGap + labelHeight
    }
    val labelTop = baselineY - labelHeight
    val labelBottom = baselineY

    val rightLeft = plotRight - labelWidth
    val rightRight = plotRight

    fun overlaps(aLeft: Float, aTop: Float, aRight: Float, aBottom: Float, bLeft: Float, bTop: Float, bRight: Float, bBottom: Float): Boolean =
        aLeft < bRight && aRight > bLeft && aTop < bBottom && aBottom > bTop

    val hitsTag = overlaps(
        rightLeft, labelTop, rightRight, labelBottom,
        tagLeft - clearancePx, tagTop - clearancePx, tagRight + clearancePx, tagBottom + clearancePx,
    )
    val hitsHalo = overlaps(
        rightLeft, labelTop, rightRight, labelBottom,
        haloCenterX - haloRadius - clearancePx,
        haloCenterY - haloRadius - clearancePx,
        haloCenterX + haloRadius + clearancePx,
        haloCenterY + haloRadius + clearancePx,
    )

    return if (hitsTag || hitsHalo) {
        AvgLabelPlacement(x = plotLeft, baselineY = baselineY, alignLeft = true)
    } else {
        AvgLabelPlacement(x = plotRight, baselineY = baselineY, alignLeft = false)
    }
}

/**
 * Plain Canvas line chart (no charting dependency). Smooth curve with a soft gradient fill, three light
 * gridlines with value labels on the left, a dashed average line, first and last dates underneath, and the
 * latest point called out with a halo and value tag. The curve draws in left to right when the data changes.
 * Shared by the Progress screen's strength curves and the body-weight curve.
 */
@Composable
fun SparklineChart(points: List<Pair<LocalDate, Double>>, modifier: Modifier = Modifier, integerValues: Boolean = false) {
    val lineColor = PlateBlue
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val tagColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val tagTextColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current
    val labelTextSizePx = with(density) { 11.sp.toPx() }
    val leftPx = with(density) { 36.dp.toPx() }
    val rightPx = with(density) { 14.dp.toPx() }
    val topPx = with(density) { 16.dp.toPx() }
    val bottomPx = with(density) { 26.dp.toPx() }

    // Reveal progress 0..1; restarts whenever the data changes.
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(points) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(durationMillis = 360, easing = LinearOutSlowInEasing))
    }

    Spacer(
        modifier = modifier.drawWithCache {
            if (points.isEmpty()) {
                return@drawWithCache onDrawBehind {}
            }
            val labelArgb = labelColor.toArgb()
            val tagTextArgb = tagTextColor.toArgb()
            val paint = android.graphics.Paint().apply {
                color = labelArgb
                textSize = labelTextSizePx
                isAntiAlias = true
            }
            if (points.size == 1) {
                val (date, value) = points.first()
                val singleLabel = "$date: %.1f".format(value)
                val center = Offset(size.width / 2f, size.height / 2f)
                val haloRadius = 14.dp.toPx()
                val dotRadius = 5.dp.toPx()
                val labelOffsetY = 24.dp.toPx()
                val haloColor = lineColor.copy(alpha = 0.22f)
                paint.textAlign = android.graphics.Paint.Align.CENTER
                return@drawWithCache onDrawBehind {
                    drawCircle(haloColor, radius = haloRadius, center = center)
                    drawCircle(lineColor, radius = dotRadius, center = center)
                    drawContext.canvas.nativeCanvas.drawText(singleLabel, center.x, center.y - labelOffsetY, paint)
                }
            }

            val maxValue = points.maxOf { it.second }
            val minValue = points.minOf { it.second }
            val average = points.map { it.second }.average()
            val range = (maxValue - minValue).coerceAtLeast(1.0)
            val plotWidth = size.width - leftPx - rightPx
            val plotHeight = size.height - topPx - bottomPx
            val plotBottom = topPx + plotHeight
            val stepX = plotWidth / (points.size - 1)
            fun xFor(index: Int) = leftPx + stepX * index
            fun yFor(value: Double) = topPx + plotHeight - ((value - minValue) / range * plotHeight).toFloat()
            val fmt = if (integerValues || range >= 10.0) "%.0f" else "%.1f"

            val gridStrokeWidth = 1.dp.toPx()
            val gridLabelGap = 8.dp.toPx()
            val gridYOffset = labelTextSizePx * 0.35f
            val gridEntries = listOf(minValue, minValue + range / 2.0, minValue + range).map { v ->
                yFor(v) to fmt.format(v)
            }

            // Smooth curve: Catmull-Rom converted to cubic segments, with control points clamped between each
            // pair of neighbours so the line never overshoots a data point.
            val curve = Path()
            points.forEachIndexed { i, (_, v) ->
                val x = xFor(i)
                val y = yFor(v)
                if (i == 0) {
                    curve.moveTo(x, y)
                } else {
                    val prevX = xFor(i - 1)
                    val prevY = yFor(points[i - 1].second)
                    val beforeY = if (i >= 2) yFor(points[i - 2].second) else prevY
                    val afterY = if (i < points.lastIndex) yFor(points[i + 1].second) else y
                    val lo = min(prevY, y)
                    val hi = max(prevY, y)
                    val c1y = (prevY + (y - beforeY) / 6f).coerceIn(lo, hi)
                    val c2y = (y - (afterY - prevY) / 6f).coerceIn(lo, hi)
                    curve.cubicTo(prevX + stepX / 3f, c1y, x - stepX / 3f, c2y, x, y)
                }
            }
            val fill = Path().apply {
                addPath(curve)
                lineTo(xFor(points.lastIndex), plotBottom)
                lineTo(xFor(0), plotBottom)
                close()
            }
            val fillBrush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f)),
                startY = topPx,
                endY = plotBottom,
            )
            val curveStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val clipPadPx = 8.dp.toPx()

            val averageY = yFor(average)
            val averageColor = labelColor.copy(alpha = 0.45f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))
            val avgLabel = "avg " + fmt.format(average)
            val avgLabelGap = 6.dp.toPx()
            val avgLabelWidth = paint.measureText(avgLabel)

            val peakIndex = points.indices.maxBy { points[it].second }
            val peakCenter = Offset(xFor(peakIndex), yFor(maxValue))
            val peakThreshold = peakIndex.toFloat() / points.lastIndex
            val peakStroke = Stroke(2.dp.toPx())
            val peakRadius = 5.dp.toPx()

            val lastValue = points.last().second
            val lastCenter = Offset(xFor(points.lastIndex), yFor(lastValue))
            val lastHaloColor = lineColor.copy(alpha = 0.25f)
            val lastHaloRadius = 12.dp.toPx()
            val lastDotRadius = 5.dp.toPx()
            val lastValueLabel = fmt.format(lastValue)
            paint.isFakeBoldText = true
            val padX = 8.dp.toPx()
            val tagWidth = paint.measureText(lastValueLabel) + padX * 2
            val tagHeight = labelTextSizePx + 10.dp.toPx()
            val tagX = (lastCenter.x - tagWidth / 2f).coerceIn(leftPx, size.width - tagWidth)
            val tagY = (lastCenter.y - 18.dp.toPx() - tagHeight).coerceAtLeast(0f)
            paint.isFakeBoldText = false

            val firstDateLabel = points.first().first.format(AxisDate)
            val lastDateLabel = points.last().first.format(AxisDate)
            val dateY = size.height - 6.dp.toPx()
            val plotRight = size.width - rightPx
            val avgPlacement = resolveAvgLabelPlacement(
                plotLeft = leftPx,
                plotRight = plotRight,
                averageY = averageY,
                labelWidth = avgLabelWidth,
                labelHeight = labelTextSizePx,
                labelGap = avgLabelGap,
                tagLeft = tagX,
                tagTop = tagY,
                tagRight = tagX + tagWidth,
                tagBottom = tagY + tagHeight,
                haloCenterX = lastCenter.x,
                haloCenterY = lastCenter.y,
                haloRadius = lastHaloRadius,
                clearancePx = 4.dp.toPx(),
            )

            onDrawBehind {
                val revealValue = reveal.value

                // Gridlines and axis labels at min, mid and max.
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                gridEntries.forEach { (y, label) ->
                    drawLine(gridColor, Offset(leftPx, y), Offset(plotRight, y), strokeWidth = gridStrokeWidth)
                    drawContext.canvas.nativeCanvas.drawText(label, leftPx - gridLabelGap, y + gridYOffset, paint)
                }

                clipRect(left = 0f, top = 0f, right = leftPx + plotWidth * revealValue + clipPadPx, bottom = size.height) {
                    drawPath(fill, fillBrush)
                    drawPath(curve, lineColor, style = curveStroke)
                }

                // Dashed average line with a small tag positioned clear of the latest-point callout.
                drawLine(
                    averageColor,
                    Offset(leftPx, averageY),
                    Offset(plotRight, averageY),
                    strokeWidth = gridStrokeWidth,
                    pathEffect = dashEffect,
                )
                paint.textAlign = if (avgPlacement.alignLeft) {
                    android.graphics.Paint.Align.LEFT
                } else {
                    android.graphics.Paint.Align.RIGHT
                }
                drawContext.canvas.nativeCanvas.drawText(avgLabel, avgPlacement.x, avgPlacement.baselineY, paint)

                // Peak: a hollow marker (no label; the axis carries the scale).
                if (peakIndex != points.lastIndex && revealValue > peakThreshold) {
                    drawCircle(lineColor, radius = peakRadius, center = peakCenter, style = peakStroke)
                }

                // Latest point: halo, solid dot, and a value tag above it, ramping smoothly in over the tail of the sweep.
                val tagAlpha = ((revealValue - 0.82f) / 0.18f).coerceIn(0f, 1f)
                if (tagAlpha > 0f) {
                    drawCircle(lastHaloColor.copy(alpha = lastHaloColor.alpha * tagAlpha), radius = lastHaloRadius, center = lastCenter)
                    drawCircle(lineColor.copy(alpha = lineColor.alpha * tagAlpha), radius = lastDotRadius, center = lastCenter)
                    paint.color = tagTextColor.copy(alpha = tagTextColor.alpha * tagAlpha).toArgb()
                    paint.isFakeBoldText = true
                    paint.textAlign = android.graphics.Paint.Align.CENTER
                    drawRoundRect(
                        tagColor.copy(alpha = tagColor.alpha * tagAlpha),
                        Offset(tagX, tagY),
                        Size(tagWidth, tagHeight),
                        CornerRadius(tagHeight / 2f),
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        lastValueLabel,
                        tagX + tagWidth / 2f,
                        tagY + tagHeight / 2f + gridYOffset,
                        paint,
                    )
                    paint.isFakeBoldText = false
                    paint.color = labelArgb
                }

                // First and last dates.
                paint.textAlign = android.graphics.Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(firstDateLabel, leftPx, dateY, paint)
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(lastDateLabel, plotRight, dateY, paint)
            }
        },
    )
}

/**
 * Headline for a line chart panel: the latest value large in the tabular mono face, with a chip showing the
 * change since the first point. [higherIsBetter] colours the chip (green up, amber down); null is neutral, for
 * metrics like body weight where neither direction is "good".
 */
@Composable
fun ChartSummary(
    points: List<Pair<LocalDate, Double>>,
    unit: String,
    modifier: Modifier = Modifier,
    higherIsBetter: Boolean? = true,
    integerValues: Boolean = false,
) {
    if (points.isEmpty()) return
    val fmt = if (integerValues) "%.0f" else "%.1f"
    val latest = points.last().second
    val delta = latest - points.first().second
    val flat = kotlin.math.abs(delta) < 0.05
    val chipColor = when {
        higherIsBetter == null || flat -> PlateSteel
        (delta > 0) == higherIsBetter -> PlateGreen
        else -> PlateYellow
    }
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            fmt.format(latest) + " $unit",
            style = LedgerFigureHero.copy(fontSize = 26.sp, lineHeight = 30.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (points.size > 1) {
            Surface(shape = CircleShape, color = chipColor.copy(alpha = 0.16f), modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    (if (flat) "no change" else (if (delta > 0) "+" else "-") + fmt.format(kotlin.math.abs(delta))) +
                        " since " + points.first().first.format(AxisDate),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

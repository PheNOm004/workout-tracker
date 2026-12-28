package com.lsing.timego.ui.common

import com.lsing.timego.ui.theme.TimeGoMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.ui.theme.Hairline
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Lifted and adapted from HeatP's SummaryScreen.kt -- self-contained, no ViewModel
 *  coupling, takes only a plain [ratios] map, so it serves TimeGo's consistency heatmap unchanged.
 *  Renders either "Last 18 weeks" (fills screen width, no scroll) or the full current calendar
 *  year (horizontally scrollable, auto-scrolled to today). Week columns are Monday-start.
 *  Transitions use the shared spring motion vocabulary.
 *  [lightColor]/[darkColor] color the completion lerp. A date absent from [ratios] (no session
 *  logged / before the app existed) renders the same neutral gray as a real 0% ratio.
 *  [onDateClick], when non-null, makes every past/today dot tappable (future dates never are,
 *  there's nothing to show) -- lets a caller show that day's detailed workout history. */
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.sp

@Composable
fun HeatmapGrid(ratios: Map<LocalDate, Float>, lightColor: Color, darkColor: Color, onDateClick: ((LocalDate) -> Unit)? = null) {
    var showFullYear by remember { mutableStateOf(false) }
    // The year grid stays composed until its scroll-back finishes, so leaving it also glides.
    var yearMounted by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val displayLocale = Locale.forLanguageTag(
        LocalConfiguration.current.locales.toLanguageTags().substringBefore(','),
    )
    val currentWeekMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val yearStartMonday = LocalDate.of(today.year, 1, 1).let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
    val weeksInYear = ((LocalDate.of(today.year, 12, 31).toEpochDay() - yearStartMonday.toEpochDay()) / 7 + 1).toInt()
    val todayWeekIndex = ((currentWeekMonday.toEpochDay() - yearStartMonday.toEpochDay()) / 7).toInt()
    val scrollState = rememberScrollState()
    val glide = TimeGoMotion.contentEnter
    val sizeGlide = TimeGoMotion.expandEnter
    val spacing = 3.dp

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (showFullYear) "${today.year} (scrollable)" else "Last 18 weeks",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showFullYear = !showFullYear }) {
                Text(if (showFullYear) "Last 18 weeks" else "${today.year} (scrollable)", style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val availableWidthPx = constraints.maxWidth
            val density = LocalDensity.current
            val spacingPx = with(density) { spacing.roundToPx() }
            val dotPx = (availableWidthPx - spacingPx * 17) / 18
            val dotSize = with(density) { dotPx.toDp() }
            val stepPx = dotPx + spacingPx

            val todayLeftPx = todayWeekIndex * stepPx
            // Entry/exit: today's column flush to the right edge — exactly where it sits in the 18-week view,
            // so the layout swap is seamless. Rest: today's column centred.
            val edgeOffset = (todayLeftPx - (availableWidthPx - stepPx)).coerceAtLeast(0)
            val centeredOffset = (todayLeftPx - availableWidthPx / 2 + stepPx / 2).coerceAtLeast(0)

            LaunchedEffect(showFullYear) {
                if (showFullYear) {
                    scrollState.scrollTo(edgeOffset)
                    yearMounted = true
                    snapshotFlow { scrollState.maxValue }.first { it < Int.MAX_VALUE }
                    scrollState.scrollTo(edgeOffset)
                    scrollState.animateScrollTo(centeredOffset, animationSpec = glide)
                } else if (yearMounted) {
                    scrollState.animateScrollTo(edgeOffset, animationSpec = glide)
                    yearMounted = false
                }
            }

            if (yearMounted) {
                Column(modifier = Modifier.horizontalScroll(scrollState)) {
                    HeatmapDotsCanvas(
                        startMonday = yearStartMonday,
                        weeksCount = weeksInYear,
                        today = today,
                        ratios = ratios,
                        lightColor = lightColor,
                        darkColor = darkColor,
                        dotSize = dotSize,
                        spacing = spacing,
                        onDateClick = onDateClick,
                    )
                    AnimatedVisibility(
                        visible = showFullYear,
                        enter = fadeIn(TimeGoMotion.fadeEnter) + expandVertically(sizeGlide),
                        exit = fadeOut(TimeGoMotion.fadeExit) + shrinkVertically(sizeGlide),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                for (week in 0 until weeksInYear) {
                                    val weekStart = yearStartMonday.plusWeeks(week.toLong())
                                    val isMonthStart = week == 0 || weekStart.month != yearStartMonday.plusWeeks((week - 1).toLong()).month
                                    Box(modifier = Modifier.width(dotSize)) {
                                        if (isMonthStart) {
                                            Text(
                                                weekStart.month.getDisplayName(TextStyle.SHORT, displayLocale),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.wrapContentWidth(unbounded = true, align = Alignment.Start),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HeatmapDotsCanvas(
                        startMonday = currentWeekMonday.minusWeeks(17),
                        weeksCount = 18,
                        today = today,
                        ratios = ratios,
                        lightColor = lightColor,
                        darkColor = darkColor,
                        dotSize = dotSize,
                        spacing = spacing,
                        onDateClick = onDateClick,
                    )
                }
            }
        }
    }
}

/** Single-Canvas heatmap grid: draws all [weeksCount] x 7 day dots without composing hundreds of
 *  individual Box/border/clip/clickable nodes, while preserving exact dot sizing and tap hit-testing.
 *
 *  Every dot shares the same geometry, and a shared hairline stroke anchors the true edge regardless
 *  of fill brightness so high-ratio dots don't suffer from the irradiation illusion. */
@Composable
private fun HeatmapDotsCanvas(
    startMonday: LocalDate,
    weeksCount: Int,
    today: LocalDate,
    ratios: Map<LocalDate, Float>,
    lightColor: Color,
    darkColor: Color,
    dotSize: Dp,
    spacing: Dp,
    onDateClick: ((LocalDate) -> Unit)? = null,
) {
    val neutralColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f)
    val hairlineColor = Hairline
    val totalWidth = dotSize * weeksCount + spacing * (weeksCount - 1)
    val totalHeight = dotSize * 7 + spacing * 6
    val density = LocalDensity.current
    val dotPx = with(density) { dotSize.toPx() }
    val spacingPx = with(density) { spacing.toPx() }
    val stepPx = dotPx + spacingPx
    val edgeWidthPx = with(density) { 0.75.dp.toPx() }
    val edgeStroke = remember(edgeWidthPx) { Stroke(width = edgeWidthPx) }

    val tapModifier = if (onDateClick != null) {
        Modifier.pointerInput(startMonday, weeksCount, today, dotPx, spacingPx, onDateClick) {
            detectTapGestures { offset ->
                val week = (offset.x / stepPx).toInt()
                val day = (offset.y / stepPx).toInt()
                if (week !in 0 until weeksCount || day !in 0 until 7) return@detectTapGestures
                val localX = offset.x - week * stepPx
                val localY = offset.y - day * stepPx
                if (localX > dotPx || localY > dotPx) return@detectTapGestures
                val date = startMonday.plusWeeks(week.toLong()).plusDays(day.toLong())
                if (!date.isAfter(today)) {
                    onDateClick(date)
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = Modifier
            .size(width = totalWidth, height = totalHeight)
            .semantics {
                contentDescription = "Training consistency heatmap. Tap a day to view workout details."
            }
            .then(tapModifier),
    ) {
        val radius = dotPx / 2f
        val strokeRadius = (radius - edgeWidthPx / 2f).coerceAtLeast(0f)
        for (week in 0 until weeksCount) {
            val weekStart = startMonday.plusWeeks(week.toLong())
            val cx = week * stepPx + radius
            for (dayOffset in 0 until 7) {
                val date = weekStart.plusDays(dayOffset.toLong())
                val cy = dayOffset * stepPx + radius
                val ratio = ratios[date]
                val fillColor = if (date.isAfter(today) || ratio == null || ratio <= 0f) {
                    neutralColor
                } else {
                    lerp(darkColor, lightColor, ratio.coerceIn(0f, 1f))
                }
                val center = Offset(cx, cy)
                drawCircle(color = fillColor, radius = radius, center = center)
                drawCircle(color = hairlineColor, radius = strokeRadius, center = center, style = edgeStroke)
            }
        }
    }
}

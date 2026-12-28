package com.lsing.timego.ui.log

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.domain.RestTimerState
import com.lsing.timego.domain.formatRestClock
import com.lsing.timego.domain.remainingSeconds
import com.lsing.timego.ui.common.frosted
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.LedgerFigureEmphasis
import com.lsing.timego.ui.theme.LocalTimeGoPalette
import com.lsing.timego.ui.theme.OnPlateGreen
import com.lsing.timego.ui.theme.PlateBlue
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.PlateRed
import com.lsing.timego.ui.theme.PlateYellow
import com.lsing.timego.ui.theme.TimeGoMotion
import kotlinx.coroutines.delay

internal val RestBarShape = G2RoundedCornerShape(28.dp)

internal const val EFFORT_CONFIRM_HOLD_MILLIS = 600L

/**
 * Presentation state for the "How many reps were left?" prompt.
 *
 * The ViewModel clears its prompt set ID as soon as a tile is tapped so the rating is written
 * immediately; this state holds the prompt open for [EFFORT_CONFIRM_HOLD_MILLIS] with the tapped
 * tile selected, then hides it while keeping [displaySelectedRpe] intact during the collapse.
 */
internal data class EffortPromptPresentation(
    val activeSetId: Long? = null,
    val confirmingSetId: Long? = null,
    val confirmedRpe: Int? = null,
    val displaySelectedRpe: Int? = null,
    val confirmingInRestBar: Boolean = false,
) {
    val isConfirming: Boolean get() = confirmingSetId != null && confirmedRpe != null

    fun isVisibleForRestBar(hasRestTimer: Boolean): Boolean =
        hasRestTimer && (activeSetId != null || (isConfirming && confirmingInRestBar))

    fun isVisibleForStandalone(hasRestTimer: Boolean, onLogTab: Boolean): Boolean =
        !hasRestTimer && onLogTab && (activeSetId != null || (isConfirming && !confirmingInRestBar))

    fun onPromptSourceChanged(promptSetId: Long?, hasRestTimer: Boolean): EffortPromptPresentation {
        if (promptSetId != null) {
            return if (promptSetId == activeSetId) this else EffortPromptPresentation(activeSetId = promptSetId)
        }
        if (isConfirming) {
            return if (confirmingInRestBar != hasRestTimer) {
                copy(activeSetId = null, confirmingSetId = null, confirmedRpe = null)
            } else {
                copy(activeSetId = null)
            }
        }
        return if (activeSetId == null) this else copy(activeSetId = null)
    }

    fun onRateTapped(rpe: Int, inRestBar: Boolean): Pair<EffortPromptPresentation, Boolean> {
        val setId = activeSetId
        if (isConfirming || setId == null) return this to false
        return EffortPromptPresentation(
            activeSetId = null,
            confirmingSetId = setId,
            confirmedRpe = rpe,
            displaySelectedRpe = rpe,
            confirmingInRestBar = inRestBar,
        ) to true
    }

    fun onConfirmHoldFinished(forSetId: Long): EffortPromptPresentation =
        if (confirmingSetId == forSetId) copy(confirmingSetId = null, confirmedRpe = null) else this

    fun onSkipTapped(): EffortPromptPresentation =
        copy(activeSetId = null, confirmingSetId = null, confirmedRpe = null)
}

/** Whole seconds left, negative once over. Emits only when the second changes, so readers recompose once per
 *  second rather than on every poll tick. */
@Composable
private fun rememberRestRemaining(state: RestTimerState): State<Int> =
    produceState(state.remainingSeconds(System.currentTimeMillis()), state) {
        while (true) {
            value = state.remainingSeconds(System.currentTimeMillis())
            delay(250)
        }
    }

/** The countdown ring with the clock inside: drains as rest elapses, fills amber once over. */
@Composable
private fun RestRing(remaining: Int, totalSeconds: Int, size: Dp, fontSize: Int, modifier: Modifier = Modifier, strokeWidth: Dp = size / 11.6f) {
    val over = remaining <= 0
    val remainingFraction by animateFloatAsState(
        targetValue = (remaining.toFloat() / totalSeconds).coerceIn(0f, 1f),
        animationSpec = TimeGoMotion.settle,
        label = "restRemaining",
    )
    val ringColor by animateColorAsState(
        targetValue = if (over) PlateYellow else PlateBlue,
        animationSpec = TimeGoMotion.colorFade,
        label = "restRingColor",
    )
    val clockColor by animateColorAsState(
        targetValue = if (over) PlateYellow else MaterialTheme.colorScheme.onSurface,
        animationSpec = TimeGoMotion.colorFade,
        label = "restClockColor",
    )
    var wasOver by remember { mutableStateOf(over) }
    val settleScale = remember { Animatable(1f) }
    LaunchedEffect(over) {
        if (over && !wasOver) {
            settleScale.animateTo(1.06f, tween(durationMillis = 90, easing = LinearOutSlowInEasing))
            settleScale.animateTo(1f, TimeGoMotion.settle)
        }
        wasOver = over
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = settleScale.value
                scaleY = settleScale.value
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = stroke)
            drawArc(ringColor, -90f, if (over) 360f else 360f * remainingFraction, false, Offset(inset, inset), arcSize, style = stroke)
        }
        Text(
            formatRestClock(remaining),
            style = LedgerFigureEmphasis.copy(fontSize = fontSize.sp),
            color = clockColor,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Floating rest timer, docked above the bottom bar so it sits under the thumb and overlays the list
 * instead of pushing it. Collapsed it is a ring with the countdown, a label and Skip; tapping the bar
 * expands a second row with large -15s / +15s buttons. Past zero the ring fills amber and it reads
 * "Rest over", counting the overrun, which doubles as time-since-last-set.
 *
 * [onMinimize], when set, adds a button that shrinks the bar back to the [RestTimerChip].
 */
@Composable
fun RestTimerBar(
    state: RestTimerState,
    onAdjust: (deltaSeconds: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onMinimize: (() -> Unit)? = null,
    /** When set, the bar asks how many reps were left and reports the matching RPE (10, 9, 8, or 7). */
    onRateEffort: ((rpe: Int) -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .frosted(RestBarShape),
    ) {
        RestTimerBarContent(
            state = state,
            onAdjust = onAdjust,
            onDismiss = onDismiss,
            onMinimize = onMinimize,
            showEffortPrompt = onRateEffort != null,
            onRateEffort = onRateEffort,
        )
    }
}

@Composable
internal fun RestTimerBarContent(
    state: RestTimerState,
    onAdjust: (deltaSeconds: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onMinimize: (() -> Unit)? = null,
    showEffortPrompt: Boolean = false,
    selectedEffortRpe: Int? = null,
    onRateEffort: ((rpe: Int) -> Unit)? = null,
) {
    val remaining by rememberRestRemaining(state)
    val over = remaining <= 0
    var expanded by rememberSaveable { mutableStateOf(false) }
    val toggleSource = remember { MutableInteractionSource() }
    val clock = formatRestClock(remaining)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .tactilePress(toggleSource, pressedScale = 0.985f)
            .clickable(
                interactionSource = toggleSource,
                indication = null,
                onClickLabel = if (expanded) "Hide time adjustments" else "Adjust rest time",
            ) { expanded = !expanded }
            .padding(12.dp)
            .semantics { contentDescription = if (over) "Rest over, $clock" else "Resting, $clock left" },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RestRing(
                remaining, state.totalSeconds, size = 58.dp, fontSize = 14,
                modifier = if (onMinimize != null) {
                    Modifier.clip(CircleShape).clickable(onClickLabel = "Minimise rest timer", onClick = onMinimize)
                } else {
                    Modifier
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(if (over) "Rest over" else "Rest", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (over) "Hit your next set" else if (expanded) "Tap to collapse" else "Tap to adjust",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onMinimize != null) {
                IconButton(onClick = onMinimize) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Minimise rest timer")
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.height(44.dp)) { Text(if (over) "Done" else "Skip") }
        }
        AnimatedVisibility(
            visible = showEffortPrompt,
            enter = expandVertically(TimeGoMotion.expandEnter) + fadeIn(TimeGoMotion.fadeEnter),
            exit = shrinkVertically(TimeGoMotion.expandExit) + fadeOut(TimeGoMotion.fadeExit),
            label = "repsLeftPromptVisibility",
        ) {
            RepsLeftPrompt(
                onRate = { rpe -> onRateEffort?.invoke(rpe) },
                selectedRpe = selectedEffortRpe,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(TimeGoMotion.expandEnter) + fadeIn(TimeGoMotion.fadeEnter),
            exit = shrinkVertically(TimeGoMotion.expandExit) + fadeOut(TimeGoMotion.fadeExit),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = { onAdjust(-15) }, modifier = Modifier.weight(1f).height(44.dp)) { Text("-15s") }
                FilledTonalButton(onClick = { onAdjust(15) }, modifier = Modifier.weight(1f).height(44.dp)) { Text("+15s") }
            }
        }
    }
}

private data class RepsLeftOption(
    val label: String,
    val rpe: Int,
    val mark: androidx.compose.ui.graphics.Color,
    val fill: androidx.compose.ui.graphics.Color,
    val onFill: androidx.compose.ui.graphics.Color,
)

/** "How many reps were left?" as four big buttons; each carries a small effort-coloured mark. One tap records the RPE. */
@Composable
internal fun RepsLeftPrompt(
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedRpe: Int? = null,
) {
    val palette = LocalTimeGoPalette.current
    val onRedFill = MaterialTheme.colorScheme.onPrimary
    val oneLeftColor = lerp(PlateRed, PlateYellow, 0.5f)
    val repsLeftOptions = listOf(
        RepsLeftOption("0", 10, PlateRed, PlateRed, onRedFill),
        RepsLeftOption("1", 9, oneLeftColor, oneLeftColor, onRedFill),
        RepsLeftOption("2", 8, PlateYellow, palette.yellowFill, palette.onYellow),
        RepsLeftOption("3+", 7, PlateGreen, PlateGreen, OnPlateGreen),
    )
    val interactive = selectedRpe == null
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("How many reps were left?", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repsLeftOptions.forEach { option ->
                val isSelected = selectedRpe == option.rpe
                val isDimmed = selectedRpe != null && !isSelected
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) option.fill else MaterialTheme.colorScheme.surfaceContainerHigh,
                    animationSpec = TimeGoMotion.colorFade,
                    label = "repsTileBg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) option.onFill else MaterialTheme.colorScheme.onSurface,
                    animationSpec = TimeGoMotion.colorFade,
                    label = "repsTileText",
                )
                val markColor by animateColorAsState(
                    targetValue = if (isSelected) option.onFill.copy(alpha = 0.65f) else option.mark,
                    animationSpec = TimeGoMotion.colorFade,
                    label = "repsTileMark",
                )
                val tileAlpha by animateFloatAsState(
                    targetValue = if (isDimmed) 0.35f else 1f,
                    animationSpec = TimeGoMotion.fadeEnter,
                    label = "repsTileAlpha",
                )
                val settleScale = remember { Animatable(1f) }
                LaunchedEffect(isSelected) {
                    if (isSelected) {
                        settleScale.animateTo(1.05f, tween(durationMillis = 80, easing = LinearOutSlowInEasing))
                        settleScale.animateTo(1f, TimeGoMotion.settle)
                    } else {
                        settleScale.snapTo(1f)
                    }
                }
                val source = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .graphicsLayer {
                            scaleX = settleScale.value
                            scaleY = settleScale.value
                            alpha = tileAlpha
                        }
                        .then(if (interactive) Modifier.tactilePress(source, pressedScale = 0.95f) else Modifier)
                        .clip(MaterialTheme.shapes.small)
                        .background(bgColor)
                        .clickable(
                            interactionSource = source,
                            indication = null,
                            onClickLabel = "${option.label} reps left, RPE ${option.rpe}",
                        ) { if (interactive) onRate(option.rpe) }
                        .semantics { selected = isSelected },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(option.label, style = LedgerFigureEmphasis.copy(fontSize = 20.sp), color = textColor)
                    Box(modifier = Modifier.padding(top = 4.dp).size(width = 16.dp, height = 3.dp).clip(CircleShape).background(markColor))
                }
            }
        }
    }
}

/** The rest timer shrunk to a frosted circle (ring + clock) for when you are away from the Log tab. Tap to expand. */
@Composable
fun RestTimerChip(state: RestTimerState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(72.dp)
            .padding(8.dp)
            .frosted(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        RestTimerChipContent(state = state, onClick = onClick)
    }
}

@Composable
internal fun RestTimerChipContent(state: RestTimerState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val remaining by rememberRestRemaining(state)
    val source = remember { MutableInteractionSource() }
    val clock = formatRestClock(remaining)
    Box(
        modifier = modifier
            .size(56.dp)
            .tactilePress(source, pressedScale = 0.92f)
            .clickable(interactionSource = source, indication = null, onClickLabel = "Show rest timer", onClick = onClick)
            .semantics { contentDescription = if (remaining <= 0) "Rest over, $clock" else "Resting, $clock left" },
        contentAlignment = Alignment.Center,
    ) {
        RestRing(remaining, state.totalSeconds, size = 50.dp, fontSize = 11, strokeWidth = 3.dp)
    }
}

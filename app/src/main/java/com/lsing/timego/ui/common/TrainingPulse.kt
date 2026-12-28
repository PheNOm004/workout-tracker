package com.lsing.timego.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.TimeGoMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PulseCardShape = G2RoundedCornerShape(24.dp)

/** An inset active-exercise edge pill that briefly expands alongside a PlateGreen rim pulse when a set is saved. */
@Composable
fun TrainingPulse(
    active: Boolean,
    modifier: Modifier = Modifier,
    pulseId: Long = 0L,
    content: @Composable () -> Unit,
) {
    var isBursting by remember { mutableStateOf(false) }
    val saveRimAlpha = remember { Animatable(0f) }
    LaunchedEffect(pulseId) {
        if (pulseId > 0L) {
            launch {
                saveRimAlpha.snapTo(0.75f)
                saveRimAlpha.animateTo(0f, tween(durationMillis = 320, easing = LinearOutSlowInEasing))
            }
            isBursting = true
            delay(240)
            isBursting = false
        }
    }
    val pulseWidthState = animateDpAsState(
        targetValue = if (isBursting) 6.dp else if (active) 3.dp else 0.dp,
        animationSpec = TimeGoMotion.pulseWidth,
        label = "training pulse width",
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val saveColor = PlateGreen

    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val rimAlpha = saveRimAlpha.value
            if (rimAlpha > 0f) {
                val outline = PulseCardShape.createOutline(size, layoutDirection, this)
                if (outline is Outline.Generic) {
                    drawPath(
                        path = outline.path,
                        color = saveColor.copy(alpha = rimAlpha),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
            val barWidthPx = pulseWidthState.value.toPx()
            if (barWidthPx > 0f) {
                val verticalInsetPx = 14.dp.toPx()
                val leftInsetPx = 4.dp.toPx()
                val barHeight = (size.height - verticalInsetPx * 2f).coerceAtLeast(0f)
                if (barHeight > 0f) {
                    val radius = barWidthPx / 2f
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(leftInsetPx, verticalInsetPx),
                        size = Size(barWidthPx, barHeight),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                }
            }
        },
    ) {
        content()
    }
}

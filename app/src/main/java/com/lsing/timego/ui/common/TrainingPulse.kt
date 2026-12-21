package com.lsing.timego.ui.common

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.lsing.timego.ui.theme.TimeGoMotion
import kotlinx.coroutines.delay

/** A quiet coral edge that marks the active exercise and briefly expands with a soft celebratory glow when a set is saved. */
@Composable
fun TrainingPulse(
    active: Boolean,
    modifier: Modifier = Modifier,
    pulseId: Long = 0L,
    content: @Composable () -> Unit,
) {
    var isBursting by remember { mutableStateOf(false) }
    LaunchedEffect(pulseId) {
        if (pulseId > 0L) {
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
    val glowAlphaState = animateFloatAsState(
        targetValue = if (isBursting) 0.14f else 0f,
        animationSpec = TimeGoMotion.fadeEnter,
        label = "training pulse glow",
    )
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val glowAlpha = glowAlphaState.value
            if (glowAlpha > 0f) {
                drawRect(color = primaryColor.copy(alpha = glowAlpha))
            }
            val barWidthPx = pulseWidthState.value.toPx()
            if (barWidthPx > 0f) {
                drawRect(color = primaryColor, size = Size(barWidthPx, size.height))
            }
        },
    ) {
        content()
    }
}

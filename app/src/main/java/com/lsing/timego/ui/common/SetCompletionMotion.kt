package com.lsing.timego.ui.common

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

internal const val TWIN_COMET_DURATION_MS = 840
internal const val GLOW_PHASE_END = 0.42f
internal const val GLOW_ONLY_DURATION_MS = 355
internal const val PHASE3_START = 0.64f
internal const val DOT_FILL_PROGRESS = PHASE3_START + 0.44f * (1f - PHASE3_START)

// G2 continuous-curvature constants matching G2RoundedCornerShape in ui/theme/Shapes.kt.
private const val G2_P = 1.528665f
private const val G2_C1 = 1.088493f
private const val G2_C2 = 0.868407f
private const val G2_E1X = 0.669935f
private const val G2_E1Y = 0.065496f
private const val G2_M1X = 0.372824f
private const val G2_M1Y = 0.169060f

internal fun positiveMod(value: Float, modulus: Float): Float {
    if (modulus <= 0f) return 0f
    return ((value % modulus) + modulus) % modulus
}

internal fun easeOutCubic(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    val inv = 1f - c
    return 1f - inv * inv * inv
}

internal fun easeInOutCubic(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return if (c < 0.5f) {
        4f * c * c * c
    } else {
        val k = -2f * c + 2f
        1f - (k * k * k) * 0.5f
    }
}

/** Damped settle curve matching TimeGoMotion.settle (1 -> ~1.22 -> ~0.96 -> 1). */
internal fun dotSettleScale(t: Float): Float {
    if (t <= 0f || t >= 1f) return 1f
    return 1f + 0.36f * exp(-5.4f * t) * sin(PI.toFloat() * 2.15f * t)
}

/** Phase 1 full-border glow alpha for Variant 2 (0..0.42). */
internal fun twinCometGlowAlpha(p: Float): Float {
    if (p < 0f || p > GLOW_PHASE_END) return 0f
    val up = easeOutCubic((p / 0.16f).coerceIn(0f, 1f))
    val down = if (p > 0.19f) 1f - easeOutCubic(((p - 0.19f) / 0.23f).coerceIn(0f, 1f)) else 1f
    return up * down
}

internal data class CometArc(
    val headS: Float,
    val tailDelta: Float,
    val alpha: Float,
)

internal inline fun withTwinCometArcs(
    p: Float,
    totalLen: Float,
    originS: Float,
    exitS: Float,
    minTailPx: Float,
    onArcs: (
        headA: Float,
        tailDeltaA: Float,
        alphaA: Float,
        headB: Float,
        tailDeltaB: Float,
        alphaB: Float,
    ) -> Unit,
) {
    if (totalLen <= 0f || p < 0.17f || p > 0.77f) return
    val cwDist = positiveMod(exitS - originS, totalLen)
    val ccwDist = totalLen - cwDist
    if (p <= 0.67f) {
        val u = ((p - 0.17f) / (0.67f - 0.17f)).coerceIn(0f, 1f)
        val e = easeInOutCubic(u)
        val appear = (u / 0.14f).coerceIn(0f, 1f)
        val pulse = 0.55f + 0.45f * sin(u * PI.toFloat())

        val headA = positiveMod(originS + e * cwDist, totalLen)
        val lenA = minOf(e * cwDist + minTailPx, totalLen * 0.13f) * pulse

        val headB = positiveMod(originS - e * ccwDist, totalLen)
        val lenB = minOf(e * ccwDist + minTailPx, totalLen * 0.18f) * pulse

        onArcs(headA, -lenA, appear, headB, +lenB, appear)
    } else {
        val c = ((p - 0.67f) / 0.10f).coerceIn(0f, 1f)
        val fade = 1f - easeOutCubic(c)
        onArcs(exitS, -(totalLen * 0.07f) * fade, fade, exitS, +(totalLen * 0.10f) * fade, fade)
    }
}

internal fun twinCometArcs(
    p: Float,
    totalLen: Float,
    originS: Float,
    exitS: Float,
    minTailPx: Float,
): Pair<CometArc, CometArc>? {
    var result: Pair<CometArc, CometArc>? = null
    withTwinCometArcs(p, totalLen, originS, exitS, minTailPx) { headA, tailA, alphaA, headB, tailB, alphaB ->
        result = CometArc(headA, tailA, alphaA) to CometArc(headB, tailB, alphaB)
    }
    return result
}

internal data class Phase3State(
    val headT: Float,
    val tailT: Float,
    val streakAlpha: Float,
    val dotFilled: Boolean,
    val dotScale: Float,
    val ringT: Float,
    val ringAlpha: Float,
)

internal inline fun withTwinCometPhase3(
    p: Float,
    onPhase3: (
        headT: Float,
        tailT: Float,
        streakAlpha: Float,
        dotFilled: Boolean,
        dotScale: Float,
        ringT: Float,
        ringAlpha: Float,
    ) -> Unit,
) {
    if (p < PHASE3_START || p > 1f) return
    val v = ((p - PHASE3_START) / (1f - PHASE3_START)).coerceIn(0f, 1f)
    val slideT = (v / 0.52f).coerceIn(0f, 1f)
    val headT = 1f - (1f - slideT).pow(2.2f)
    val tailRaw = ((slideT - 0.18f) / 0.82f).coerceIn(0f, 1f)
    val tailT = tailRaw * tailRaw
    val streakAlpha = if (v < 0.58f) 1f - ((v - 0.42f) / 0.16f).coerceIn(0f, 1f) else 0f

    val dotFilled = v >= 0.44f
    val settleT = if (dotFilled) ((v - 0.44f) / 0.56f).coerceIn(0f, 1f) else 0f
    val dotScale = if (dotFilled) dotSettleScale(settleT) else 1f
    val ringT = if (dotFilled) easeOutCubic((settleT / 0.72f).coerceIn(0f, 1f)) else 0f
    val ringAlpha = if (dotFilled) 0.58f * (1f - ringT) else 0f

    onPhase3(headT, tailT, streakAlpha, dotFilled, dotScale, ringT, ringAlpha)
}

internal fun twinCometPhase3(p: Float): Phase3State? {
    var result: Phase3State? = null
    withTwinCometPhase3(p) { headT, tailT, streakAlpha, dotFilled, dotScale, ringT, ringAlpha ->
        result = Phase3State(headT, tailT, streakAlpha, dotFilled, dotScale, ringT, ringAlpha)
    }
    return result
}

/**
 * Splits a potentially wrapping arc `[headS, headS + signedDelta]` along a closed perimeter of
 * length [totalLen] into 1 or 2 monotonic `[start, stop]` intervals inside `[0f, totalLen]`.
 */
internal inline fun forEachArcSegment(
    totalLen: Float,
    headS: Float,
    signedDelta: Float,
    onSegment: (start: Float, stop: Float) -> Unit,
) {
    if (totalLen <= 0f || abs(signedDelta) < 0.5f) return
    val clamped = signedDelta.coerceIn(-totalLen, totalLen)
    val s0 = positiveMod(headS, totalLen)
    if (clamped > 0f) {
        val rawEnd = s0 + clamped
        if (rawEnd <= totalLen) {
            onSegment(s0, rawEnd)
        } else {
            if (s0 < totalLen) onSegment(s0, totalLen)
            val wrapEnd = rawEnd - totalLen
            if (wrapEnd > 0f) onSegment(0f, wrapEnd)
        }
    } else {
        val rawStart = s0 + clamped
        if (rawStart >= 0f) {
            onSegment(rawStart, s0)
        } else {
            val wrapStart = rawStart + totalLen
            if (wrapStart < totalLen) onSegment(wrapStart, totalLen)
            if (s0 > 0f) onSegment(0f, s0)
        }
    }
}

internal fun arcSegmentRanges(
    totalLen: Float,
    headS: Float,
    signedDelta: Float,
): List<Pair<Float, Float>> {
    val ranges = ArrayList<Pair<Float, Float>>(2)
    forEachArcSegment(totalLen, headS, signedDelta) { start, stop ->
        ranges.add(start to stop)
    }
    return ranges
}

/** Finds the arc-length distance `s` on a closed perimeter closest to `(targetX, targetY)`. */
internal inline fun findNearestPerimeterS(
    totalLen: Float,
    targetX: Float,
    targetY: Float,
    positionAt: (Float) -> Offset,
): Float {
    if (totalLen <= 0f) return 0f
    val coarseSteps = 140
    var bestS = 0f
    var bestD2 = Float.POSITIVE_INFINITY
    for (i in 0 until coarseSteps) {
        val s = (i.toFloat() / coarseSteps) * totalLen
        val pt = positionAt(s)
        val dx = pt.x - targetX
        val dy = pt.y - targetY
        val d2 = dx * dx + dy * dy
        if (d2 < bestD2) {
            bestD2 = d2
            bestS = s
        }
    }
    var step = totalLen / coarseSteps
    repeat(6) {
        val sPrev = positiveMod(bestS - step, totalLen)
        val sNext = positiveMod(bestS + step, totalLen)
        val pPrev = positionAt(sPrev)
        val pNext = positionAt(sNext)
        val dPrev = (pPrev.x - targetX) * (pPrev.x - targetX) + (pPrev.y - targetY) * (pPrev.y - targetY)
        val dNext = (pNext.x - targetX) * (pNext.x - targetX) + (pNext.y - targetY) * (pNext.y - targetY)
        if (dPrev < bestD2) {
            bestD2 = dPrev
            bestS = sPrev
        } else if (dNext < bestD2) {
            bestD2 = dNext
            bestS = sNext
        }
        step *= 0.5f
    }
    return bestS
}

/** Populates [outPath] with the exact G2 continuous-curvature rounded rectangle inset by [insetPx]. */
internal fun buildInsetG2Path(
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    insetPx: Float,
    outPath: Path,
) {
    outPath.rewind()
    val iw = (width - insetPx * 2f).coerceAtLeast(0f)
    val ih = (height - insetPx * 2f).coerceAtLeast(0f)
    if (iw <= 0f || ih <= 0f) return
    val maxR = minOf(iw * 0.5f, ih * 0.5f) / G2_P
    val r = (cornerRadiusPx - insetPx * 0.5f).coerceIn(0f, maxR)
    val x0 = insetPx
    val y0 = insetPx

    outPath.moveTo(x0 + r * G2_P, y0)
    outPath.lineTo(x0 + iw - r * G2_P, y0)
    if (r > 0f) {
        outPath.cubicTo(
            x0 + iw - r * G2_C1, y0,
            x0 + iw - r * G2_C2, y0,
            x0 + iw - r * G2_E1X, y0 + r * G2_E1Y,
        )
        outPath.cubicTo(
            x0 + iw - r * G2_M1X, y0 + r * G2_M1Y,
            x0 + iw - r * G2_M1Y, y0 + r * G2_M1X,
            x0 + iw - r * G2_E1Y, y0 + r * G2_E1X,
        )
        outPath.cubicTo(
            x0 + iw, y0 + r * G2_C2,
            x0 + iw, y0 + r * G2_C1,
            x0 + iw, y0 + r * G2_P,
        )
    }

    outPath.lineTo(x0 + iw, y0 + ih - r * G2_P)
    if (r > 0f) {
        outPath.cubicTo(
            x0 + iw, y0 + ih - r * G2_C1,
            x0 + iw, y0 + ih - r * G2_C2,
            x0 + iw - r * G2_E1Y, y0 + ih - r * G2_E1X,
        )
        outPath.cubicTo(
            x0 + iw - r * G2_M1Y, y0 + ih - r * G2_M1X,
            x0 + iw - r * G2_M1X, y0 + ih - r * G2_M1Y,
            x0 + iw - r * G2_E1X, y0 + ih - r * G2_E1Y,
        )
        outPath.cubicTo(
            x0 + iw - r * G2_C2, y0 + ih,
            x0 + iw - r * G2_C1, y0 + ih,
            x0 + iw - r * G2_P, y0 + ih,
        )
    }

    outPath.lineTo(x0 + r * G2_P, y0 + ih)
    if (r > 0f) {
        outPath.cubicTo(
            x0 + r * G2_C1, y0 + ih,
            x0 + r * G2_C2, y0 + ih,
            x0 + r * G2_E1X, y0 + ih - r * G2_E1Y,
        )
        outPath.cubicTo(
            x0 + r * G2_M1X, y0 + ih - r * G2_M1Y,
            x0 + r * G2_M1Y, y0 + ih - r * G2_M1X,
            x0 + r * G2_E1Y, y0 + ih - r * G2_E1X,
        )
        outPath.cubicTo(
            x0, y0 + ih - r * G2_C2,
            x0, y0 + ih - r * G2_C1,
            x0, y0 + ih - r * G2_P,
        )
    }

    outPath.lineTo(x0, y0 + r * G2_P)
    if (r > 0f) {
        outPath.cubicTo(
            x0, y0 + r * G2_C1,
            x0, y0 + r * G2_C2,
            x0 + r * G2_E1Y, y0 + r * G2_E1X,
        )
        outPath.cubicTo(
            x0 + r * G2_M1Y, y0 + r * G2_M1X,
            x0 + r * G2_M1X, y0 + r * G2_M1Y,
            x0 + r * G2_E1X, y0 + r * G2_E1Y,
        )
        outPath.cubicTo(
            x0 + r * G2_C2, y0,
            x0 + r * G2_C1, y0,
            x0 + r * G2_P, y0,
        )
    }
    outPath.close()
}

internal fun areSystemAnimationsEnabled(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f
} catch (_: Exception) {
    true
}

/**
 * Per-card controller for the Variant 2 Twin Comets set-completion animation.
 *
 * Only [animatingDotIndex] is observed during composition (and it changes only at run start/end).
 * [progress] is read exclusively inside `drawWithCache` / `graphicsLayer`, keeping every animation
 * frame strictly in the draw phase with zero per-frame recomposition or heap allocation.
 */
@Stable
class SetCompletionAnimationController {
    internal val progress = Animatable(1f)
    internal var animatingDotIndex by mutableStateOf<Int?>(null)
        private set
    internal var isGlowOnly: Boolean = false
        private set

    private var runJob: Job? = null
    private var cardCoords: LayoutCoordinates? = null
    private val dotCoords = HashMap<Int, LayoutCoordinates>()

    fun updateCardCoordinates(coordinates: LayoutCoordinates) {
        cardCoords = coordinates
    }

    fun registerDot(index: Int, coordinates: LayoutCoordinates) {
        dotCoords[index] = coordinates
    }

    fun trigger(
        targetDotIndex: Int?,
        animationsEnabled: Boolean,
        scope: CoroutineScope,
    ) {
        runJob?.cancel()
        runJob = null
        if (!animationsEnabled) {
            animatingDotIndex = null
            isGlowOnly = false
            scope.launch { progress.snapTo(1f) }
            return
        }
        val glowOnly = targetDotIndex == null
        isGlowOnly = glowOnly
        animatingDotIndex = if (glowOnly) null else targetDotIndex
        runJob = scope.launch {
            try {
                progress.snapTo(0f)
                if (glowOnly) {
                    progress.animateTo(
                        targetValue = GLOW_PHASE_END,
                        animationSpec = tween(durationMillis = GLOW_ONLY_DURATION_MS, easing = LinearEasing),
                    )
                    progress.snapTo(1f)
                } else {
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = TWIN_COMET_DURATION_MS, easing = LinearEasing),
                    )
                }
            } finally {
                if (runJob === coroutineContext[Job]) {
                    animatingDotIndex = null
                    isGlowOnly = false
                    if (progress.value < 1f) {
                        withContext(NonCancellable) {
                            progress.snapTo(1f)
                        }
                    }
                }
            }
        }
    }

    fun cancelAndSnap(scope: CoroutineScope) {
        runJob?.cancel()
        runJob = null
        animatingDotIndex = null
        isGlowOnly = false
        if (progress.value < 1f) {
            scope.launch { progress.snapTo(1f) }
        }
    }

    /** Called strictly inside `graphicsLayer` (draw phase) on the single animating dot. */
    fun isDotFilled(index: Int): Boolean {
        if (animatingDotIndex != index) return true
        return progress.value >= DOT_FILL_PROGRESS
    }

    /** Called strictly inside `graphicsLayer` (draw phase) on the single animating dot. */
    fun dotScaleFor(index: Int): Float {
        if (animatingDotIndex != index) return 1f
        var scale = 1f
        withTwinCometPhase3(progress.value) { _, _, _, _, dotScale, _, _ ->
            scale = dotScale
        }
        return scale
    }

    internal inline fun withResolvedDotTarget(
        onTarget: (centerX: Float, centerY: Float, radiusPx: Float) -> Unit,
    ) {
        val index = animatingDotIndex ?: return
        val root = cardCoords?.takeIf { it.isAttached } ?: return
        val dot = dotCoords[index]?.takeIf { it.isAttached } ?: return
        val dotSize = dot.size
        if (dotSize.width <= 0 || dotSize.height <= 0) return
        val center = root.localPositionOf(dot, Offset(dotSize.width * 0.5f, dotSize.height * 0.5f))
        val rootSize = root.size
        if (center.x < 0f || center.y < 0f || center.x > rootSize.width || center.y > rootSize.height) return
        onTarget(center.x, center.y, dotSize.width * 0.5f)
    }
}

val LocalSetCompletionController = staticCompositionLocalOf<SetCompletionAnimationController?> { null }

/**
 * Draws the Variant 2 Twin Comets set-completion overlay strictly in the draw phase, caching
 * the exact G2 [Path], [PathMeasure], reusable segment [Path], and [Stroke] instances per card size.
 */
fun Modifier.setCompletionOverlay(
    controller: SetCompletionAnimationController,
    cornerRadius: Dp,
    accentColor: Color,
    dotColor: Color,
    isDark: Boolean,
): Modifier = drawWithCache {
    val insetPx = 0.75.dp.toPx()
    val borderPath = Path()
    buildInsetG2Path(
        width = size.width,
        height = size.height,
        cornerRadiusPx = cornerRadius.toPx(),
        insetPx = insetPx,
        outPath = borderPath,
    )
    val pathMeasure = PathMeasure()
    pathMeasure.setPath(borderPath, forceClosed = true)
    val totalLen = pathMeasure.length
    val segmentPath = Path()

    val glowStroke = Stroke(width = 2.2.dp.toPx())
    val glowHaloStroke = Stroke(width = 5.dp.toPx())
    val cometHaloStroke = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
    val cometTailStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    val cometBodyStroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
    val cometHeadStroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
    val ringStroke = Stroke(width = 1.5.dp.toPx())

    val minTailPx = 10.dp.toPx()
    val slideHaloWidthPx = 5.dp.toPx()
    val slideStreakWidthPx = 2.4.dp.toPx()
    val beadStartRadiusPx = 2.7.dp.toPx()
    val beadEndRadiusPx = 1.8.dp.toPx()
    val ringExpandPx = 7.dp.toPx()

    val haloMax = if (isDark) 0.24f else 0.16f
    val headCoreColor = lerp(accentColor, Color.White, if (isDark) 0.45f else 0.25f)

    val originS = if (totalLen > 0f) {
        findNearestPerimeterS(
            totalLen = totalLen,
            targetX = size.width * 0.5f,
            targetY = (size.height - insetPx).coerceAtLeast(0f),
            positionAt = { s -> pathMeasure.getPosition(s) },
        )
    } else {
        0f
    }

    // Memoize the nearest perimeter exit point per dot center so we never re-scan per frame.
    var cachedTargetX = Float.NaN
    var cachedTargetY = Float.NaN
    var cachedExitS = 0f
    var cachedExitPos = Offset.Zero

    fun DrawScope.drawCometLayers(
        headS: Float,
        tailDelta: Float,
        alpha: Float,
    ) {
        if (alpha <= 0.01f || abs(tailDelta) < 1f) return
        drawWrappedArc(pathMeasure, totalLen, headS, tailDelta, segmentPath, accentColor.copy(alpha = alpha * 0.42f), cometTailStroke)
        drawWrappedArc(pathMeasure, totalLen, headS, tailDelta * 0.48f, segmentPath, accentColor.copy(alpha = alpha * haloMax), cometHaloStroke)
        drawWrappedArc(pathMeasure, totalLen, headS, tailDelta * 0.56f, segmentPath, accentColor.copy(alpha = alpha * 0.88f), cometBodyStroke)
        drawWrappedArc(pathMeasure, totalLen, headS, tailDelta * 0.22f, segmentPath, headCoreColor.copy(alpha = alpha), cometHeadStroke)
    }

    onDrawWithContent {
        drawContent()
        val p = controller.progress.value
        if (p >= 1f || totalLen <= 0f) return@onDrawWithContent

        // Phase 1: Full G2 border glow + concentric halo (zero drop shadows).
        val glowAlpha = twinCometGlowAlpha(p)
        if (glowAlpha > 0.005f) {
            drawPath(
                path = borderPath,
                color = accentColor.copy(alpha = glowAlpha * haloMax * 0.9f),
                style = glowHaloStroke,
            )
            drawPath(
                path = borderPath,
                color = accentColor.copy(alpha = glowAlpha * 0.92f),
                style = glowStroke,
            )
        }

        if (controller.isGlowOnly) return@onDrawWithContent

        controller.withResolvedDotTarget { dotX, dotY, dotRadiusPx ->
            if (dotX != cachedTargetX || dotY != cachedTargetY) {
                cachedTargetX = dotX
                cachedTargetY = dotY
                cachedExitS = findNearestPerimeterS(
                    totalLen = totalLen,
                    targetX = dotX,
                    targetY = dotY,
                    positionAt = { s -> pathMeasure.getPosition(s) },
                )
                cachedExitPos = pathMeasure.getPosition(cachedExitS)
            }

            // Phase 2: Twin comets split from Log set button and converge at cachedExitS.
            withTwinCometArcs(p, totalLen, originS, cachedExitS, minTailPx) { headA, tailA, alphaA, headB, tailB, alphaB ->
                drawCometLayers(headA, tailA, alphaA)
                drawCometLayers(headB, tailB, alphaB)
            }

            // Phase 3: Merge off edge -> slide into target set dot -> expanding green settle ring.
            withTwinCometPhase3(p) { headT, tailT, streakAlpha, dotFilled, _, ringT, ringAlpha ->
                if (streakAlpha > 0.01f) {
                    val hx = cachedExitPos.x + (dotX - cachedExitPos.x) * headT
                    val hy = cachedExitPos.y + (dotY - cachedExitPos.y) * headT
                    val tx = cachedExitPos.x + (dotX - cachedExitPos.x) * tailT
                    val ty = cachedExitPos.y + (dotY - cachedExitPos.y) * tailT
                    val tailOffset = Offset(tx, ty)
                    val headOffset = Offset(hx, hy)

                    drawLine(
                        color = accentColor.copy(alpha = streakAlpha * haloMax),
                        start = tailOffset,
                        end = headOffset,
                        strokeWidth = slideHaloWidthPx,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = accentColor.copy(alpha = streakAlpha),
                        start = tailOffset,
                        end = headOffset,
                        strokeWidth = slideStreakWidthPx,
                        cap = StrokeCap.Round,
                    )
                    val beadRadius = beadStartRadiusPx + (beadEndRadiusPx - beadStartRadiusPx) * headT
                    drawCircle(
                        color = headCoreColor.copy(alpha = streakAlpha),
                        radius = beadRadius,
                        center = headOffset,
                    )
                }
                if (dotFilled && ringAlpha > 0.01f) {
                    val ringRadius = dotRadiusPx + ringExpandPx * ringT
                    drawCircle(
                        color = dotColor.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = Offset(dotX, dotY),
                        style = ringStroke,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWrappedArc(
    pathMeasure: PathMeasure,
    totalLen: Float,
    headS: Float,
    signedDelta: Float,
    reusablePath: Path,
    color: Color,
    stroke: Stroke,
) {
    forEachArcSegment(totalLen, headS, signedDelta) { start, stop ->
        reusablePath.rewind()
        if (pathMeasure.getSegment(start, stop, reusablePath, startWithMoveTo = true)) {
            drawPath(path = reusablePath, color = color, style = stroke)
        }
    }
}

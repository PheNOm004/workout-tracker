package com.lsing.timego.ui.common

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs

/** Computes a top-left offset for the muscle-summary popup so it anchors near [tapPosition],
 *  stays inside [containerBounds] when space allows, and never overlaps any rect in [keepOutRects]
 *  (such as the floating Training/Body pill selector or the bottom dock). */
internal fun computeMusclePopupOffset(
    tapPosition: IntOffset,
    popupSize: IntSize,
    containerBounds: IntRect,
    keepOutRects: List<IntRect> = emptyList(),
    anchorGapPx: Int = 0,
    edgePaddingPx: Int = 0,
): IntOffset {
    val activeKeepOuts = keepOutRects.filter { !it.isEmpty }
    val innerLeft = containerBounds.left + edgePaddingPx
    val innerRight = containerBounds.right - edgePaddingPx
    val innerTop = containerBounds.top + edgePaddingPx
    val innerBottom = containerBounds.bottom - edgePaddingPx

    val minX = if (innerRight - innerLeft >= popupSize.width) innerLeft else containerBounds.left
    val maxX = if (innerRight - innerLeft >= popupSize.width) {
        innerRight - popupSize.width
    } else {
        (containerBounds.right - popupSize.width).coerceAtLeast(containerBounds.left)
    }
    val minY = if (innerBottom - innerTop >= popupSize.height) innerTop else containerBounds.top
    val maxY = if (innerBottom - innerTop >= popupSize.height) {
        innerBottom - popupSize.height
    } else {
        (containerBounds.bottom - popupSize.height).coerceAtLeast(containerBounds.top)
    }

    fun rectAt(x: Int, y: Int): IntRect =
        IntRect(left = x, top = y, right = x + popupSize.width, bottom = y + popupSize.height)

    fun isClear(x: Int, y: Int): Boolean {
        val rect = rectAt(x, y)
        return activeKeepOuts.none { rect.overlaps(it) }
    }

    val preferredX = (tapPosition.x - popupSize.width / 2).coerceIn(minX, maxX)
    val aboveY = tapPosition.y - anchorGapPx - popupSize.height
    val belowY = tapPosition.y + anchorGapPx

    if (aboveY in minY..maxY && isClear(preferredX, aboveY)) {
        return IntOffset(preferredX, aboveY)
    }
    if (belowY in minY..maxY && isClear(preferredX, belowY)) {
        return IntOffset(preferredX, belowY)
    }

    val candidateYs = linkedSetOf(
        aboveY.coerceIn(minY, maxY),
        belowY.coerceIn(minY, maxY),
        minY,
        maxY,
    )
    for (keepOut in activeKeepOuts) {
        candidateYs += (keepOut.top - edgePaddingPx - popupSize.height)
        candidateYs += (keepOut.top - popupSize.height)
        candidateYs += (keepOut.bottom + edgePaddingPx)
        candidateYs += keepOut.bottom
    }
    val bestVertical = candidateYs
        .filter { y -> y in minY..maxY && isClear(preferredX, y) }
        .minByOrNull { y -> abs((y + popupSize.height / 2) - tapPosition.y) }
    if (bestVertical != null) {
        return IntOffset(preferredX, bestVertical)
    }

    val candidateXs = linkedSetOf(preferredX, minX, maxX)
    for (keepOut in activeKeepOuts) {
        candidateXs += (keepOut.left - edgePaddingPx - popupSize.width)
        candidateXs += (keepOut.right + edgePaddingPx)
    }
    var bestShifted: IntOffset? = null
    var bestDist = Int.MAX_VALUE
    for (x in candidateXs) {
        if (x !in minX..maxX) continue
        for (y in candidateYs) {
            if (y !in minY..maxY || !isClear(x, y)) continue
            val dist = abs((x + popupSize.width / 2) - tapPosition.x) +
                abs((y + popupSize.height / 2) - tapPosition.y)
            if (dist < bestDist) {
                bestDist = dist
                bestShifted = IntOffset(x, y)
            }
        }
    }
    if (bestShifted != null) {
        return bestShifted
    }

    val blockingTop = activeKeepOuts
        .filter { keepOut -> rectAt(preferredX, minY).overlaps(keepOut) || keepOut.top <= innerBottom }
        .minOfOrNull { it.top }
    if (blockingTop != null) {
        val liftedY = (blockingTop - edgePaddingPx - popupSize.height).coerceAtLeast(0)
        if (isClear(preferredX, liftedY)) {
            return IntOffset(preferredX, liftedY)
        }
        val flushY = (blockingTop - popupSize.height).coerceAtLeast(0)
        return IntOffset(preferredX, flushY)
    }

    return IntOffset(preferredX, aboveY.coerceIn(minY, maxY))
}

package com.lsing.timego.ui.common

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusclePopupPlacementTest {
    private val container = IntRect(left = 40, top = 200, right = 1040, bottom = 1400)
    private val popupSize = IntSize(width = 480, height = 180)
    private val gap = 24
    private val padding = 16

    private fun IntOffset.toRect(size: IntSize): IntRect =
        IntRect(left = x, top = y, right = x + size.width, bottom = y + size.height)

    private fun assertInside(rect: IntRect, bounds: IntRect, pad: Int = 0) {
        assertTrue("left ${rect.left} < ${bounds.left + pad}", rect.left >= bounds.left + pad)
        assertTrue("top ${rect.top} < ${bounds.top + pad}", rect.top >= bounds.top + pad)
        assertTrue("right ${rect.right} > ${bounds.right - pad}", rect.right <= bounds.right - pad)
        assertTrue("bottom ${rect.bottom} > ${bounds.bottom - pad}", rect.bottom <= bounds.bottom - pad)
    }

    @Test
    fun `anchors above tap and centers horizontally when diagram has room`() {
        val tap = IntOffset(x = 540, y = 700)
        val offset = computeMusclePopupOffset(
            tapPosition = tap,
            popupSize = popupSize,
            containerBounds = container,
            anchorGapPx = gap,
            edgePaddingPx = padding,
        )
        val rect = offset.toRect(popupSize)

        assertInside(rect, container, padding)
        assertEquals(540 - popupSize.width / 2, offset.x)
        assertEquals(700 - gap - popupSize.height, offset.y)
    }

    @Test
    fun `flips below tap when tapping traps near top of diagram`() {
        val tap = IntOffset(x = 760, y = 260)
        val offset = computeMusclePopupOffset(
            tapPosition = tap,
            popupSize = popupSize,
            containerBounds = container,
            anchorGapPx = gap,
            edgePaddingPx = padding,
        )
        val rect = offset.toRect(popupSize)

        assertInside(rect, container, padding)
        assertEquals(260 + gap, offset.y)
    }

    @Test
    fun `clamps horizontally inside left and right diagram bounds`() {
        val leftTap = IntOffset(x = 80, y = 700)
        val rightTap = IntOffset(x = 1000, y = 700)

        val leftRect = computeMusclePopupOffset(leftTap, popupSize, container, anchorGapPx = gap, edgePaddingPx = padding).toRect(popupSize)
        val rightRect = computeMusclePopupOffset(rightTap, popupSize, container, anchorGapPx = gap, edgePaddingPx = padding).toRect(popupSize)

        assertInside(leftRect, container, padding)
        assertEquals(container.left + padding, leftRect.left)
        assertInside(rightRect, container, padding)
        assertEquals(container.right - padding, rightRect.right)
    }

    @Test
    fun `never overlaps Training-Body pill selector when tapping Traps near scrolled pill`() {
        val scrolledContainer = IntRect(left = 40, top = 1100, right = 1040, bottom = 2200)
        val pillKeepOut = IntRect(left = 300, top = 1780, right = 780, bottom = 1920)
        val dockKeepOut = IntRect(left = 0, top = 1940, right = 1080, bottom = 2200)
        val tap = IntOffset(x = 540, y = 1750)

        val rect = computeMusclePopupOffset(
            tapPosition = tap,
            popupSize = popupSize,
            containerBounds = scrolledContainer,
            keepOutRects = listOf(pillKeepOut, dockKeepOut),
            anchorGapPx = gap,
            edgePaddingPx = padding,
        ).toRect(popupSize)

        assertInside(rect, scrolledContainer, padding)
        assertFalse("must not overlap pill: $rect vs $pillKeepOut", rect.overlaps(pillKeepOut))
        assertFalse("must not overlap dock: $rect vs $dockKeepOut", rect.overlaps(dockKeepOut))
    }

    @Test
    fun `never sits under floating bottom dock when tapping Chest near bottom of viewport`() {
        val scrolledContainer = IntRect(left = 40, top = 1500, right = 1040, bottom = 2300)
        val pillKeepOut = IntRect(left = 300, top = 1880, right = 780, bottom = 2010)
        val dockKeepOut = IntRect(left = 0, top = 2030, right = 1080, bottom = 2300)
        val tap = IntOffset(x = 420, y = 1960)

        val rect = computeMusclePopupOffset(
            tapPosition = tap,
            popupSize = popupSize,
            containerBounds = scrolledContainer,
            keepOutRects = listOf(pillKeepOut, dockKeepOut),
            anchorGapPx = gap,
            edgePaddingPx = padding,
        ).toRect(popupSize)

        assertInside(rect, scrolledContainer, padding)
        assertFalse("must not overlap pill: $rect vs $pillKeepOut", rect.overlaps(pillKeepOut))
        assertFalse("must not overlap dock: $rect vs $dockKeepOut", rect.overlaps(dockKeepOut))
        assertTrue("popup bottom ${rect.bottom} must clear pill top ${pillKeepOut.top}", rect.bottom <= pillKeepOut.top)
    }

    @Test
    fun `lifts above keep-outs when diagram free area above pill is shorter than popup`() {
        val veryLowContainer = IntRect(left = 40, top = 1760, right = 1040, bottom = 2300)
        val pillKeepOut = IntRect(left = 300, top = 1860, right = 780, bottom = 1990)
        val dockKeepOut = IntRect(left = 0, top = 2010, right = 1080, bottom = 2300)
        val tap = IntOffset(x = 540, y = 1820)

        val rect = computeMusclePopupOffset(
            tapPosition = tap,
            popupSize = popupSize,
            containerBounds = veryLowContainer,
            keepOutRects = listOf(pillKeepOut, dockKeepOut),
            anchorGapPx = gap,
            edgePaddingPx = padding,
        ).toRect(popupSize)

        assertFalse("must not overlap pill: $rect vs $pillKeepOut", rect.overlaps(pillKeepOut))
        assertFalse("must not overlap dock: $rect vs $dockKeepOut", rect.overlaps(dockKeepOut))
        assertTrue("must stay on screen: top=${rect.top}", rect.top >= 0)
    }
}

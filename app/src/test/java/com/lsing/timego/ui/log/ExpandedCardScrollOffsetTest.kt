package com.lsing.timego.ui.log

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpandedCardScrollOffsetTest {

    @Test
    fun shortCardIsCenteredInUsableViewport() {
        val offset = centeredCardTopOffsetPx(
            viewportTopPx = 0,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 600,
            minTopGapPx = 24,
        )
        // Usable height = 1800; (1800 - 600) / 2 = 600.
        assertEquals(600, offset)
    }

    @Test
    fun shortCardShiftsUpWhenRestBarIsPresent() {
        val withoutRestBar = centeredCardTopOffsetPx(
            viewportTopPx = 0,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 600,
            minTopGapPx = 24,
        )
        val withRestBar = centeredCardTopOffsetPx(
            viewportTopPx = 0,
            viewportEndPx = 2000,
            bottomOcclusionPx = 440,
            itemHeightPx = 600,
            minTopGapPx = 24,
        )
        // Usable height = 1560; (1560 - 600) / 2 = 480.
        assertEquals(480, withRestBar)
        assertEquals(withoutRestBar - 120, withRestBar)
    }

    @Test
    fun tallCardAnchorsHeaderAtTopGap() {
        val offset = centeredCardTopOffsetPx(
            viewportTopPx = 0,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 1900,
            minTopGapPx = 24,
        )
        assertEquals(24, offset)
    }

    @Test
    fun nearlyFullHeightCardRespectsMinTopGap() {
        val offset = centeredCardTopOffsetPx(
            viewportTopPx = 0,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 1780,
            minTopGapPx = 24,
        )
        // Raw centered offset would be 10 < 24, so clamp to minTopGapPx.
        assertEquals(24, offset)
    }

    @Test
    fun respectsNonZeroViewportTopAndHandlesNonPositiveHeight() {
        val centered = centeredCardTopOffsetPx(
            viewportTopPx = 100,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 600,
            minTopGapPx = 24,
        )
        // Usable height = 1700; 100 + (1700 - 600) / 2 = 650.
        assertEquals(650, centered)

        val unknownHeight = centeredCardTopOffsetPx(
            viewportTopPx = 100,
            viewportEndPx = 2000,
            bottomOcclusionPx = 200,
            itemHeightPx = 0,
            minTopGapPx = 24,
        )
        assertEquals(124, unknownHeight)
    }
}

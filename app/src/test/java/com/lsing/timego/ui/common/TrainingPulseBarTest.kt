package com.lsing.timego.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingPulseBarTest {

    @Test
    fun expandedCardBarStaysStrictlyInStraightEdgePastG2Corners() {
        val bounds = activeEdgeBarBounds(
            cardHeightPx = 300f,
            straightInsetPx = 38f,
            minBarHeightPx = 24f,
            minFallbackInsetPx = 12f,
        )
        assertNotNull(bounds)
        val (top, height) = bounds!!
        assertEquals(38f, top, 0.01f)
        assertEquals(224f, height, 0.01f)
        // Both ends clear of 24 * 1.528665 = 36.69
        assertTrue(top > 36.69f)
        assertTrue(300f - (top + height) > 36.69f)
    }

    @Test
    fun shortCardGetsCenteredSensibleBar() {
        val bounds = activeEdgeBarBounds(
            cardHeightPx = 88f,
            straightInsetPx = 38f,
            minBarHeightPx = 24f,
            minFallbackInsetPx = 12f,
        )
        assertNotNull(bounds)
        val (top, height) = bounds!!
        assertEquals(24f, height, 0.01f)
        assertEquals(32f, top, 0.01f)
    }

    @Test
    fun veryShortCardShrinksGracefullyAndTinyCardReturnsNull() {
        val veryShort = activeEdgeBarBounds(
            cardHeightPx = 40f,
            straightInsetPx = 38f,
            minBarHeightPx = 24f,
            minFallbackInsetPx = 12f,
        )
        assertNotNull(veryShort)
        assertEquals(12f, veryShort!!.first, 0.01f)
        assertEquals(16f, veryShort.second, 0.01f)

        assertNull(
            activeEdgeBarBounds(
                cardHeightPx = 20f,
                straightInsetPx = 38f,
                minBarHeightPx = 24f,
                minFallbackInsetPx = 12f,
            ),
        )
    }
}

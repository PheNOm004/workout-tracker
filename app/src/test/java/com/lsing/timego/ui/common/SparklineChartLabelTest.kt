package com.lsing.timego.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SparklineChartLabelTest {

    @Test
    fun `keeps avg label right-aligned when latest tag is far above average`() {
        val placement = resolveAvgLabelPlacement(
            plotLeft = 100f,
            plotRight = 900f,
            averageY = 250f,
            labelWidth = 110f,
            labelHeight = 28f,
            labelGap = 12f,
            tagLeft = 820f,
            tagTop = 40f,
            tagRight = 910f,
            tagBottom = 90f,
            haloCenterX = 900f,
            haloCenterY = 120f,
            haloRadius = 24f,
            clearancePx = 8f,
        )

        assertFalse(placement.alignLeft)
        assertEquals(900f, placement.x, 0.01f)
        assertEquals(238f, placement.baselineY, 0.01f)
    }

    @Test
    fun `moves avg label to left edge when latest value tag overlaps average line`() {
        // Reproduces Lats chart: latest point near average so tag sits right over "avg 71"
        val placement = resolveAvgLabelPlacement(
            plotLeft = 100f,
            plotRight = 900f,
            averageY = 200f,
            labelWidth = 110f,
            labelHeight = 28f,
            labelGap = 12f,
            tagLeft = 830f,
            tagTop = 140f,
            tagRight = 910f,
            tagBottom = 190f,
            haloCenterX = 900f,
            haloCenterY = 205f,
            haloRadius = 24f,
            clearancePx = 8f,
        )

        assertTrue(placement.alignLeft)
        assertEquals(100f, placement.x, 0.01f)
        assertEquals(188f, placement.baselineY, 0.01f)
    }

    @Test
    fun `moves avg label to left edge when latest point halo overlaps average label`() {
        val placement = resolveAvgLabelPlacement(
            plotLeft = 100f,
            plotRight = 900f,
            averageY = 220f,
            labelWidth = 110f,
            labelHeight = 28f,
            labelGap = 12f,
            tagLeft = 830f,
            tagTop = 90f,
            tagRight = 910f,
            tagBottom = 140f,
            haloCenterX = 900f,
            haloCenterY = 195f,
            haloRadius = 24f,
            clearancePx = 8f,
        )

        assertTrue(placement.alignLeft)
        assertEquals(100f, placement.x, 0.01f)
    }

    @Test
    fun `flips avg label below line when average is near top of chart`() {
        val placement = resolveAvgLabelPlacement(
            plotLeft = 100f,
            plotRight = 900f,
            averageY = 20f,
            labelWidth = 110f,
            labelHeight = 28f,
            labelGap = 12f,
            tagLeft = 830f,
            tagTop = 200f,
            tagRight = 910f,
            tagBottom = 250f,
            haloCenterX = 900f,
            haloCenterY = 280f,
            haloRadius = 24f,
            clearancePx = 8f,
        )

        assertFalse(placement.alignLeft)
        assertEquals(60f, placement.baselineY, 0.01f)
    }
}

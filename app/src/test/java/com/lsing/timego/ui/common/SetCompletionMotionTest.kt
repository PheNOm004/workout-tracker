package com.lsing.timego.ui.common

import androidx.compose.ui.geometry.Offset
import com.lsing.timego.ui.theme.DarkPalette
import com.lsing.timego.ui.theme.LightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetCompletionMotionTest {

    @Test
    fun themeTokenUsesGreenInDarkAndBlueInLight() {
        assertEquals(DarkPalette.green, DarkPalette.setCompletionAccent)
        assertEquals(LightPalette.blue, LightPalette.setCompletionAccent)
    }

    @Test
    fun positiveModWrapsNegativeAndOverflowValues() {
        assertEquals(0f, positiveMod(0f, 100f), 1e-4f)
        assertEquals(85f, positiveMod(-15f, 100f), 1e-4f)
        assertEquals(25f, positiveMod(125f, 100f), 1e-4f)
        assertEquals(0f, positiveMod(10f, 0f), 1e-4f)
    }

    @Test
    fun dotSettleScaleOvershootsAndReturnsToUnity() {
        assertEquals(1f, dotSettleScale(0f), 1e-4f)
        assertEquals(1f, dotSettleScale(1f), 1e-4f)
        assertEquals(1f, dotSettleScale(-0.2f), 1e-4f)
        assertEquals(1f, dotSettleScale(1.2f), 1e-4f)
        val peak = (1..20).maxOf { dotSettleScale(it / 20f) }
        assertTrue("Expected settle scale overshoot > 1.05, got $peak", peak > 1.05f)
        assertTrue("Expected settle scale < 1.36, got $peak", peak < 1.36f)
    }

    @Test
    fun glowAlphaRampsUpPeaksAndFadesOutByEndOfPhase1() {
        assertEquals(0f, twinCometGlowAlpha(0f), 1e-4f)
        assertEquals(1f, twinCometGlowAlpha(0.16f), 1e-4f)
        assertEquals(1f, twinCometGlowAlpha(0.19f), 1e-4f)
        val midFade = twinCometGlowAlpha(0.30f)
        assertTrue("Expected mid-fade in (0, 1), got $midFade", midFade in 0.05f..0.95f)
        assertEquals(0f, twinCometGlowAlpha(GLOW_PHASE_END), 1e-4f)
        assertEquals(0f, twinCometGlowAlpha(0.60f), 1e-4f)
    }

    @Test
    fun twinCometArcsSplitFromOriginAndConvergeAtExit() {
        val totalLen = 1000f
        val originS = 500f
        val exitS = 850f

        assertNull(twinCometArcs(0.10f, totalLen, originS, exitS, minTailPx = 10f))
        assertNull(twinCometArcs(0.80f, totalLen, originS, exitS, minTailPx = 10f))

        val mid = twinCometArcs(0.42f, totalLen, originS, exitS, minTailPx = 10f)
        assertNotNull(mid)
        val (aMid, bMid) = mid!!
        assertTrue("Comet A should trail clockwise (negative delta)", aMid.tailDelta < 0f)
        assertTrue("Comet B should trail counter-clockwise (positive delta)", bMid.tailDelta > 0f)
        assertEquals(1f, aMid.alpha, 1e-4f)
        assertEquals(1f, bMid.alpha, 1e-4f)

        val converge = twinCometArcs(0.67f, totalLen, originS, exitS, minTailPx = 10f)
        assertNotNull(converge)
        assertEquals(exitS, converge!!.first.headS, 0.5f)
        assertEquals(exitS, converge.second.headS, 0.5f)

        val endCollapse = twinCometArcs(0.77f, totalLen, originS, exitS, minTailPx = 10f)
        assertNotNull(endCollapse)
        assertEquals(0f, endCollapse!!.first.alpha, 1e-4f)
        assertEquals(0f, endCollapse.second.alpha, 1e-4f)
        assertEquals(0f, endCollapse.first.tailDelta, 1e-4f)
        assertEquals(0f, endCollapse.second.tailDelta, 1e-4f)
    }

    @Test
    fun phase3SlidesFillsDotAtThresholdAndSettles() {
        assertNull(twinCometPhase3(0.60f))

        val start = twinCometPhase3(PHASE3_START)!!
        assertEquals(0f, start.headT, 1e-4f)
        assertEquals(1f, start.streakAlpha, 1e-4f)
        assertFalse(start.dotFilled)
        assertEquals(1f, start.dotScale, 1e-4f)
        assertEquals(0f, start.ringAlpha, 1e-4f)

        val justBeforeFill = twinCometPhase3(DOT_FILL_PROGRESS - 0.01f)!!
        assertFalse(justBeforeFill.dotFilled)

        val atFill = twinCometPhase3(DOT_FILL_PROGRESS + 0.02f)!!
        assertTrue(atFill.dotFilled)
        assertTrue("Expected positive ring alpha after fill", atFill.ringAlpha > 0f)

        val done = twinCometPhase3(1f)!!
        assertTrue(done.dotFilled)
        assertEquals(0f, done.streakAlpha, 1e-4f)
        assertEquals(1f, done.dotScale, 1e-4f)
        assertEquals(0f, done.ringAlpha, 1e-4f)
    }

    @Test
    fun arcSegmentRangesHandlesWrappingAcrossSeamInBothDirections() {
        val noWrapPos = arcSegmentRanges(totalLen = 100f, headS = 20f, signedDelta = 15f)
        assertEquals(listOf(20f to 35f), noWrapPos)

        val noWrapNeg = arcSegmentRanges(totalLen = 100f, headS = 50f, signedDelta = -20f)
        assertEquals(listOf(30f to 50f), noWrapNeg)

        val wrapPos = arcSegmentRanges(totalLen = 100f, headS = 90f, signedDelta = 25f)
        assertEquals(listOf(90f to 100f, 0f to 15f), wrapPos)

        val wrapNeg = arcSegmentRanges(totalLen = 100f, headS = 10f, signedDelta = -25f)
        assertEquals(listOf(85f to 100f, 0f to 10f), wrapNeg)

        assertTrue(arcSegmentRanges(totalLen = 100f, headS = 10f, signedDelta = 0.2f).isEmpty())
    }

    @Test
    fun findNearestPerimeterSLocatesClosestEdgePointOnRectangle() {
        // Synthetic 100x200 rectangle perimeter (totalLen = 600):
        // [0..100]: top (0->100, y=0)
        // [100..300]: right (x=100, 0->200)
        // [300..400]: bottom (100->0, y=200)
        // [400..600]: left (x=0, 200->0)
        val totalLen = 600f
        fun rectPos(s: Float): Offset {
            val d = positiveMod(s, totalLen)
            return when {
                d <= 100f -> Offset(d, 0f)
                d <= 300f -> Offset(100f, d - 100f)
                d <= 400f -> Offset(100f - (d - 300f), 200f)
                else -> Offset(0f, 200f - (d - 400f))
            }
        }

        // Bottom-center Log set button origin: (50, 199) -> s = 350
        val originS = findNearestPerimeterS(totalLen, 50f, 199f, ::rectPos)
        assertEquals(350f, originS, 0.5f)

        // Left-side set dot near top-left: (18, 45) -> closest edge is left edge at (0, 45) -> s = 555
        val dotExitS = findNearestPerimeterS(totalLen, 18f, 45f, ::rectPos)
        assertEquals(555f, dotExitS, 0.5f)
    }
}

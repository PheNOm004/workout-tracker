package com.lsing.timego.ui.log

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lsing.timego.ui.common.SessionDisplayRegion
import com.lsing.timego.ui.common.regionColorForPalette
import com.lsing.timego.ui.theme.DarkPalette
import com.lsing.timego.ui.theme.DarkScheme
import com.lsing.timego.ui.theme.LightPalette
import com.lsing.timego.ui.theme.LightScheme
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class QuickAddColorContrastTest {

    private val allRegions = SessionDisplayRegion.entries.map { it.label } + listOf("Cardio", "Other")

    private fun wcagContrast(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `dark theme tinted card fills and muscle pills meet WCAG AA 4_5 to 1`() {
        for (region in allRegions) {
            val accent = regionColorForPalette(region, DarkPalette)
            val cardFill = quickAddCardFill(DarkPalette.card, accent)
            val pillFill = quickAddMusclePillFill(DarkPalette.card, accent)

            val onSurfaceRatio = wcagContrast(DarkScheme.onSurface, cardFill)
            assertTrue(
                "Dark $region onSurface on cardFill contrast was $onSurfaceRatio (< 4.5)",
                onSurfaceRatio >= 4.5,
            )

            val captionRatio = wcagContrast(DarkScheme.onSurfaceVariant, cardFill)
            assertTrue(
                "Dark $region onSurfaceVariant on cardFill contrast was $captionRatio (< 4.5)",
                captionRatio >= 4.5,
            )

            val coachTargetRatio = wcagContrast(DarkPalette.blue, cardFill)
            assertTrue(
                "Dark $region PlateBlue on cardFill contrast was $coachTargetRatio (< 4.5)",
                coachTargetRatio >= 4.5,
            )

            val pillTextRatio = wcagContrast(DarkScheme.onSurface, pillFill)
            assertTrue(
                "Dark $region onSurface on musclePillFill contrast was $pillTextRatio (< 4.5)",
                pillTextRatio >= 4.5,
            )

            val pillMetaRatio = wcagContrast(DarkScheme.onSurfaceVariant, pillFill)
            assertTrue(
                "Dark $region onSurfaceVariant on musclePillFill contrast was $pillMetaRatio (< 4.5)",
                pillMetaRatio >= 4.5,
            )
        }
    }

    @Test
    fun `light theme tinted card fills and muscle pills meet WCAG AA 4_5 to 1`() {
        for (region in allRegions) {
            val accent = regionColorForPalette(region, LightPalette)
            val cardFill = quickAddCardFill(LightPalette.card, accent)
            val pillFill = quickAddMusclePillFill(LightPalette.card, accent)

            val onSurfaceRatio = wcagContrast(LightScheme.onSurface, cardFill)
            assertTrue(
                "Light $region onSurface on cardFill contrast was $onSurfaceRatio (< 4.5)",
                onSurfaceRatio >= 4.5,
            )

            val captionRatio = wcagContrast(LightScheme.onSurfaceVariant, cardFill)
            assertTrue(
                "Light $region onSurfaceVariant on cardFill contrast was $captionRatio (< 4.5)",
                captionRatio >= 4.5,
            )

            val coachTargetRatio = wcagContrast(LightPalette.blue, cardFill)
            assertTrue(
                "Light $region PlateBlue on cardFill contrast was $coachTargetRatio (< 4.5)",
                coachTargetRatio >= 4.5,
            )

            val pillTextRatio = wcagContrast(LightScheme.onSurface, pillFill)
            assertTrue(
                "Light $region onSurface on musclePillFill contrast was $pillTextRatio (< 4.5)",
                pillTextRatio >= 4.5,
            )

            val pillMetaRatio = wcagContrast(LightScheme.onSurfaceVariant, pillFill)
            assertTrue(
                "Light $region onSurfaceVariant on musclePillFill contrast was $pillMetaRatio (< 4.5)",
                pillMetaRatio >= 4.5,
            )
        }
    }
}

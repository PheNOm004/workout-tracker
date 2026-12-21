package com.lsing.timego.ui.common

import androidx.compose.ui.graphics.toArgb
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.domain.WidgetPlateRegion
import com.lsing.timego.domain.plateRegionForMuscleGroup
import com.lsing.timego.ui.theme.DarkPalette
import com.lsing.timego.ui.theme.LightPalette
import com.lsing.timego.widget.WidgetBitmapRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RegionColorsTest {
    @Test
    fun `plateColorInt matches DarkPalette and LightPalette for all six regions`() {
        val expectedDark = mapOf(
            WidgetPlateRegion.CHEST to DarkPalette.chest.toArgb(),
            WidgetPlateRegion.BACK to DarkPalette.blue.toArgb(),
            WidgetPlateRegion.SHOULDERS to DarkPalette.yellow.toArgb(),
            WidgetPlateRegion.LEGS to DarkPalette.green.toArgb(),
            WidgetPlateRegion.ARMS to DarkPalette.arms.toArgb(),
            WidgetPlateRegion.CORE to DarkPalette.steel.toArgb(),
        )
        val expectedLight = mapOf(
            WidgetPlateRegion.CHEST to LightPalette.chest.toArgb(),
            WidgetPlateRegion.BACK to LightPalette.blue.toArgb(),
            WidgetPlateRegion.SHOULDERS to LightPalette.yellow.toArgb(),
            WidgetPlateRegion.LEGS to LightPalette.green.toArgb(),
            WidgetPlateRegion.ARMS to LightPalette.arms.toArgb(),
            WidgetPlateRegion.CORE to LightPalette.steel.toArgb(),
        )

        for ((region, expected) in expectedDark) {
            assertEquals("Dark $region", expected, WidgetBitmapRenderer.plateColorInt(region, darkTheme = true))
        }
        for ((region, expected) in expectedLight) {
            assertEquals("Light $region", expected, WidgetBitmapRenderer.plateColorInt(region, darkTheme = false))
        }
    }

    @Test
    fun `plateRegionForMuscleGroup matches sessionDisplayRegion for every anatomical muscle`() {
        for (group in MuscleGroup.entries) {
            if (group == MuscleGroup.FULL_BODY) continue
            for (hasBack in listOf(false, true)) {
                val expectedLabel = sessionDisplayRegion(group.name, hasBack)?.label ?: "Core"
                val actualLabel = plateRegionForMuscleGroup(group.name, hasBack).label
                assertEquals("${group.name} (hasBack=$hasBack)", expectedLabel, actualLabel)
            }
        }
    }

    @Test
    fun `muscleGroupColorArgb applies sub-group shading across all multi-muscle regions`() {
        for (dark in listOf(true, false)) {
            assertNotEquals(
                "UPPER_BACK vs LATS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.LATS.name, dark),
                muscleGroupColorArgb(MuscleGroup.UPPER_BACK.name, dark),
            )
            assertNotEquals(
                "LOWER_BACK vs LATS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.LATS.name, dark),
                muscleGroupColorArgb(MuscleGroup.LOWER_BACK.name, dark),
            )
            assertNotEquals(
                "HAMSTRINGS vs QUADS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.QUADS.name, dark),
                muscleGroupColorArgb(MuscleGroup.HAMSTRINGS.name, dark),
            )
            assertNotEquals(
                "GLUTES vs QUADS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.QUADS.name, dark),
                muscleGroupColorArgb(MuscleGroup.GLUTES.name, dark),
            )
            assertNotEquals(
                "CALVES vs QUADS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.QUADS.name, dark),
                muscleGroupColorArgb(MuscleGroup.CALVES.name, dark),
            )
            assertNotEquals(
                "OBLIQUES vs ABS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.ABS.name, dark),
                muscleGroupColorArgb(MuscleGroup.OBLIQUES.name, dark),
            )
            assertNotEquals(
                "TRICEPS vs BICEPS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.BICEPS.name, dark),
                muscleGroupColorArgb(MuscleGroup.TRICEPS.name, dark),
            )
            assertNotEquals(
                "FOREARMS vs BICEPS (dark=$dark)",
                muscleGroupColorArgb(MuscleGroup.BICEPS.name, dark),
                muscleGroupColorArgb(MuscleGroup.FOREARMS.name, dark),
            )
            assertEquals(
                "REAR_DELTS defaults to SHOULDERS hue (dark=$dark)",
                plateRegionForMuscleGroup(MuscleGroup.REAR_DELTS.name, hasBackMuscles = false),
                WidgetPlateRegion.SHOULDERS,
            )
        }
    }
}

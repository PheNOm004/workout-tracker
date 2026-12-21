package com.lsing.timego.ui.common

import com.lsing.timego.data.MuscleGroup
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.lsing.timego.ui.theme.DarkPalette
import com.lsing.timego.ui.theme.DarkScheme
import com.lsing.timego.ui.theme.LightPalette
import com.lsing.timego.ui.theme.LightScheme
import com.lsing.timego.ui.theme.LocalTimeGoPalette
import com.lsing.timego.ui.theme.TimeGoPalette

/** Pure region plate colour lookup backed by [TimeGoPalette]: chest violet, back blue, shoulders
 *  yellow, legs green, arms white, core and cardio steel. Shared by Compose UI and home-screen widgets. */
fun regionColorForPalette(label: String, palette: TimeGoPalette): Color = when (label) {
    SessionDisplayRegion.CHEST.label -> palette.chest
    SessionDisplayRegion.BACK.label -> palette.blue
    SessionDisplayRegion.SHOULDERS.label -> palette.yellow
    SessionDisplayRegion.LEGS.label -> palette.green
    SessionDisplayRegion.ARMS.label -> palette.arms
    else -> palette.steel
}

/** ARGB plate colour for non-Compose surfaces (home-screen widgets) matching [regionColor]. */
fun regionColorArgb(label: String, darkTheme: Boolean): Int =
    regionColorForPalette(label, if (darkTheme) DarkPalette else LightPalette).toArgb()

/** The plate colour that identifies a body region everywhere it appears: chest violet, back blue, shoulders
 *  yellow, legs green, arms white, core and anything else steel. */
@Composable
fun regionColor(label: String): Color = regionColorForPalette(label, LocalTimeGoPalette.current)

/** Lightness step of a muscle within its region colour: sub-groups share the region's hue and differ in shade
 *  (lats vs upper back, biceps vs triceps vs forearms). Positive lightens, negative darkens; for arms (a neutral)
 *  the step fades toward the background instead. */
private val SUBGROUP_SHADE = mapOf(
    MuscleGroup.CHEST.name to 0f,
    MuscleGroup.LATS.name to 0f, MuscleGroup.UPPER_BACK.name to 0.3f, MuscleGroup.TRAPS.name to -0.25f, MuscleGroup.LOWER_BACK.name to -0.45f,
    MuscleGroup.FRONT_DELTS.name to 0f, MuscleGroup.SIDE_DELTS.name to 0.3f, MuscleGroup.REAR_DELTS.name to -0.3f,
    MuscleGroup.BICEPS.name to 0f, MuscleGroup.TRICEPS.name to -0.3f, MuscleGroup.FOREARMS.name to -0.55f,
    MuscleGroup.QUADS.name to 0f, MuscleGroup.HAMSTRINGS.name to 0.3f, MuscleGroup.GLUTES.name to -0.3f,
    MuscleGroup.ADDUCTORS.name to 0.5f, MuscleGroup.CALVES.name to -0.5f,
    MuscleGroup.ABS.name to 0f, MuscleGroup.OBLIQUES.name to -0.35f,
)

/** Pure sub-group shaded region colour, shared by Compose body diagrams and home-screen widgets. */
fun muscleGroupColorForPalette(
    group: String,
    palette: TimeGoPalette,
    surface: Color,
    hasBackMuscles: Boolean = false,
): Color {
    val region = sessionDisplayRegion(group, hasBackMuscles) ?: return palette.steel
    val base = regionColorForPalette(region.label, palette)
    val shade = SUBGROUP_SHADE[group] ?: 0f
    return when {
        shade == 0f -> base
        region == SessionDisplayRegion.ARMS -> lerp(base, surface, -shade)
        shade > 0f -> lerp(base, Color.White, shade)
        else -> lerp(base, Color.Black, -shade)
    }
}

/** ARGB sub-group shaded colour for non-Compose surfaces (home-screen widgets) matching [muscleGroupColor]. */
fun muscleGroupColorArgb(group: String, darkTheme: Boolean, hasBackMuscles: Boolean = false): Int {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val surface = if (darkTheme) DarkScheme.surface else LightScheme.surface
    return muscleGroupColorForPalette(group, palette, surface, hasBackMuscles).toArgb()
}

/** The region colour of [group], shaded by its sub-group so neighbouring muscles stay distinguishable. */
@Composable
fun muscleGroupColor(group: String, hasBackMuscles: Boolean = false): Color =
    muscleGroupColorForPalette(group, LocalTimeGoPalette.current, MaterialTheme.colorScheme.surface, hasBackMuscles)

/** The distinct body regions a set of muscle groups touches, in the usual chest-to-core order. */
fun regionLabelsFor(groups: Collection<String>): List<String> {
    val hasBack = groups.any {
        it == MuscleGroup.LATS.name || it == MuscleGroup.UPPER_BACK.name || it == MuscleGroup.LOWER_BACK.name || it == MuscleGroup.TRAPS.name
    }
    return groups.mapNotNull { sessionDisplayRegion(it, hasBack) }.distinct().sortedBy { it.ordinal }.map { it.label }
}

/** A region name with its plate-colour dot. */
@Composable
fun RegionChip(label: String, modifier: Modifier = Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(regionColor(label)))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegionChipRow(labels: List<String>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEach { RegionChip(it) }
    }
}

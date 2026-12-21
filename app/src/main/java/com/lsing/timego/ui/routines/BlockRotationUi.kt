package com.lsing.timego.ui.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.Routine
import com.lsing.timego.data.guidance.ExerciseGuidance
import com.lsing.timego.domain.accessoryExerciseIds
import com.lsing.timego.domain.alternativesFor
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.TimeGoBottomSheet
import com.lsing.timego.ui.log.RoutineSwapSheet
import com.lsing.timego.ui.theme.Spacing

/** The countdown to the next accessory rotation, with a way in. Quiet until the block is due. */
@Composable
internal fun BlockCard(countdown: String, due: Boolean, onRotate: () -> Unit) {
    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Small), hero = false) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.Medium, end = Spacing.ExtraSmall, top = Spacing.ExtraSmall, bottom = Spacing.ExtraSmall),
        ) {
            Text(
                countdown,
                style = MaterialTheme.typography.titleSmall,
                color = if (due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRotate) { Text(if (due) "Rotate now" else "Rotate early") }
        }
    }
}

/** End-of-block rotation: lists each routine's accessories (everything after its first two lifts) and opens the same
 *  alternatives sheet for any of them. Each pick is saved to the routine straight away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RotationSheet(
    routines: List<Routine>,
    routineExercisesById: Map<Long, List<Exercise>>,
    exercises: List<Exercise>,
    guidanceByKey: Map<String, ExerciseGuidance>,
    onReplace: (routineId: Long, fromId: Long, toId: Long) -> Unit,
    onStartNewBlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    var target by rememberSaveable { mutableStateOf<Pair<Long, Long>?>(null) }
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    target?.let { (routineId, exerciseId) ->
        val original = exercisesById[exerciseId]
        if (original != null) {
            val inRoutine = routineExercisesById[routineId].orEmpty().map { it.id }.toSet()
            RoutineSwapSheet(
                original = original,
                alternatives = alternativesFor(original, exercises).filter { it.id !in inRoutine },
                guidanceByKey = guidanceByKey,
                footnote = "Replaces it in this routine from now on. Your logged history stays.",
                onPick = { alternative ->
                    onReplace(routineId, exerciseId, alternative.id)
                    target = null
                },
                onDismiss = { target = null },
            )
        }
    }
    TimeGoBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = Spacing.Large).padding(bottom = Spacing.Large).verticalScroll(rememberScrollState())) {
            Text("Rotate accessories", style = MaterialTheme.typography.titleMedium)
            Text(
                "Main lifts, the first two in each routine, stay fixed. Tap an accessory to see its swap options.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = Spacing.Small),
            )
            val withAccessories = routines.mapNotNull { routine ->
                val ordered = routineExercisesById[routine.id].orEmpty()
                val accessoryIds = accessoryExerciseIds(ordered.map { it.id }).toSet()
                ordered.filter { it.id in accessoryIds }.takeIf { it.isNotEmpty() }?.let { routine to it }
            }
            if (withAccessories.isEmpty()) {
                Text("None of your routines has accessories yet.", style = MaterialTheme.typography.bodyMedium)
            }
            withAccessories.forEach { (routine, accessories) ->
                Text(routine.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Spacing.Small))
                accessories.forEach { exercise ->
                    val hasOptions = alternativesFor(exercise, exercises).isNotEmpty()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = hasOptions) { target = routine.id to exercise.id }
                            .padding(vertical = Spacing.Small),
                    ) {
                        Text(exercise.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (hasOptions) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap ${exercise.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            Button(
                onClick = {
                    onStartNewBlock()
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.Medium),
            ) { Text("Start new block") }
        }
    }
}

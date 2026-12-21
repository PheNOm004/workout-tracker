package com.lsing.timego.ui.routines

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lsing.timego.data.Exercise
import com.lsing.timego.ui.common.ExerciseSections
import com.lsing.timego.ui.common.LocalTimeGoDialogDismiss
import com.lsing.timego.ui.common.TimeGoDialog
import com.lsing.timego.ui.theme.Spacing
import java.time.DayOfWeek

/** Starting values when editing an existing routine; [nameEditable] is false for preinstalled routines,
 *  whose name is their seed key. */
data class RoutineFormInitial(
    val name: String,
    val exerciseIds: List<Long>,
    val days: Set<String>,
    val nameEditable: Boolean,
    val notes: Map<Long, String> = emptyMap(),
)

/** Dedicated hardware-plated dialog for creating a routine with Gauge Panel styling,
 *  scroll-to-fit layout, and symmetric EaseInOut enter/exit animations. */
@Composable
fun RoutineFormDialog(
    exercises: List<Exercise>,
    onDismiss: () -> Unit,
    onCreate: (name: String, exerciseIds: List<Long>, daysOfWeek: List<String>, notes: Map<Long, String>) -> Unit,
    initial: RoutineFormInitial? = null,
    guidanceByKey: Map<String, com.lsing.timego.data.guidance.ExerciseGuidance> = emptyMap(),
    onSwapped: (List<Pair<Long, Long>>) -> Unit = {},
    programOthers: List<List<Exercise>> = emptyList(),
    profile: com.lsing.timego.profile.TrainingProfile? = null,
) {
    var routineName by remember { mutableStateOf(initial?.name.orEmpty()) }
    val selectedExerciseIds = remember { mutableStateOf(initial?.exerciseIds.orEmpty()) }
    val selectedDays = remember { mutableStateOf(initial?.days.orEmpty()) }
    val notes = remember { mutableStateOf(initial?.notes.orEmpty()) }
    var swapTargetId by remember { mutableStateOf<Long?>(null) }
    var swapRecords by remember { mutableStateOf(listOf<Pair<Long, Long>>()) }
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    swapTargetId?.let { exercisesById[it] }?.let { target ->
        val working = selectedExerciseIds.value.mapNotNull { exercisesById[it] }
        val alternatives = com.lsing.timego.domain.smartAlternativesFor(target, exercises, programOthers + listOf(working), emptySet(), profile)
            .filter { it.id !in selectedExerciseIds.value }
        com.lsing.timego.ui.log.RoutineSwapSheet(
            original = target,
            alternatives = alternatives,
            guidanceByKey = guidanceByKey,
            footnote = "Replaces it in this routine when you save. Your logged history stays.",
            onPick = { alternative ->
                val (ids, newNotes) = com.lsing.timego.domain.replaceInRoutine(selectedExerciseIds.value, notes.value, target.id, alternative.id)
                selectedExerciseIds.value = ids
                notes.value = newNotes
                swapRecords = swapRecords + (target.id to alternative.id)
                swapTargetId = null
            },
            onDismiss = { swapTargetId = null },
        )
    }

    TimeGoDialog(
        onDismissRequest = onDismiss,
        eyebrow = "ROUTINES",
        title = if (initial == null) "New Routine" else "Edit Routine",
        dismissButton = {
            val dismiss = LocalTimeGoDialogDismiss.current
            TextButton(onClick = dismiss) { Text("Cancel") }
        },
        confirmButton = {
            val dismiss = LocalTimeGoDialogDismiss.current
            Button(
                onClick = {
                    if (routineName.isNotBlank() && selectedExerciseIds.value.isNotEmpty()) {
                        onSwapped(swapRecords.filter { (_, toId) -> toId in selectedExerciseIds.value })
                        onCreate(routineName, selectedExerciseIds.value.toList(), selectedDays.value.toList(), notes.value.filterKeys { it in selectedExerciseIds.value })
                        dismiss()
                    }
                },
                enabled = routineName.isNotBlank() && selectedExerciseIds.value.isNotEmpty(),
            ) {
                Text(if (initial == null) "Create routine" else "Save changes")
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = routineName,
                onValueChange = { routineName = it },
                label = { Text("Routine name") },
                enabled = initial?.nameEditable ?: true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.Large, bottom = Spacing.ExtraSmall),
            ) {
                Text(
                    "Schedule (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                )
                if (selectedDays.value.isNotEmpty()) {
                    TextButton(
                        onClick = { selectedDays.value = emptySet() },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    ) {
                        Text("Reset to Flexible", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                text = if (selectedDays.value.isEmpty()) {
                    "Flexible · Available any day without a fixed weekly schedule."
                } else {
                    "Scheduled for ${selectedDays.value.size} day${if (selectedDays.value.size > 1) "s" else ""}. You can still start it anytime."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.Small),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                val isFlexible = selectedDays.value.isEmpty()
                FilterChip(
                    selected = isFlexible,
                    onClick = { selectedDays.value = emptySet() },
                    label = { Text("Flexible (Any day)") },
                    leadingIcon = if (isFlexible) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                DayOfWeek.entries.forEach { day ->
                    val checked = day.name in selectedDays.value
                    FilterChip(
                        selected = checked,
                        onClick = {
                            selectedDays.value = if (checked) {
                                selectedDays.value - day.name
                            } else {
                                selectedDays.value + day.name
                            }
                        },
                        label = { Text(day.name.take(3).lowercase().replaceFirstChar(Char::uppercase)) },
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
            }
            Text(
                "Exercises",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Spacing.Large, bottom = Spacing.ExtraSmall),
            )
            Text(
                "Tick exercises, drag the handle to set the order, tap the pencil to add a note",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
            )
            if (selectedExerciseIds.value.isNotEmpty()) {
                val namesById = remember(exercises) { exercises.associate { it.id to it.name } }
                if (selectedExerciseIds.value.any { id -> exercisesById[id]?.let { com.lsing.timego.domain.alternativesFor(it, exercises).isNotEmpty() } == true }) {
                    Text(
                        "Tap the swap icon to replace an exercise with a similar one. Nothing is saved until you save the routine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                    )
                }
                RoutineExerciseOrder(
                    ids = selectedExerciseIds.value,
                    nameOf = { namesById[it].orEmpty() },
                    onReorder = { selectedExerciseIds.value = it },
                    notes = notes.value,
                    onNoteChange = { id, text -> notes.value = notes.value + (id to text.take(140)) },
                    onSwap = { swapTargetId = it },
                    swappableIds = selectedExerciseIds.value.filter { id ->
                        exercisesById[id]?.let { com.lsing.timego.domain.alternativesFor(it, exercises).isNotEmpty() } == true
                    }.toSet(),
                )
                Spacer(Modifier.height(Spacing.Small))
            }
            ExerciseSections(exercises = exercises) { exercise ->
                val checked = exercise.id in selectedExerciseIds.value
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    // The whole row ticks the exercise, not just the small box.
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Checkbox) { isChecked ->
                        selectedExerciseIds.value = if (isChecked) selectedExerciseIds.value + exercise.id else selectedExerciseIds.value - exercise.id
                    },
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                    )
                    Text(
                        exercise.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = Spacing.ExtraSmall),
                    )
                }
            }
        }
    }
}

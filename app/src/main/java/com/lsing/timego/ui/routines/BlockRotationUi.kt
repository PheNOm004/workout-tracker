package com.lsing.timego.ui.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.Routine
import com.lsing.timego.data.guidance.ExerciseGuidance
import com.lsing.timego.domain.RotationSwap
import com.lsing.timego.domain.accessoryExerciseIds
import com.lsing.timego.domain.alternativesFor
import com.lsing.timego.domain.smartAlternativesFor
import com.lsing.timego.domain.decodeRotation
import com.lsing.timego.domain.encodeRotation
import com.lsing.timego.domain.prescriptionLabel
import com.lsing.timego.domain.stageSwap
import com.lsing.timego.domain.stagedTargets
import com.lsing.timego.domain.unstageSwap
import com.lsing.timego.ui.common.ExpandChevron
import com.lsing.timego.ui.common.LocalTimeGoDialogDismiss
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.TimeGoBottomSheet
import com.lsing.timego.ui.common.TimeGoDialog
import com.lsing.timego.ui.log.RoutineSwapSheet
import com.lsing.timego.ui.theme.Spacing

/** The training-block card: the countdown up front, and on tap what a block is, what rotating changes, how the reminder
 *  works, the block length, and the actions. Nothing on it changes your routines by itself: "Review swaps" only opens a
 *  list, and restarting the countdown or restoring accessories asks first. */
@Composable
internal fun BlockCard(
    countdown: String,
    due: Boolean,
    lengthWeeks: Int,
    canRestore: Boolean,
    onSetLengthWeeks: (Int) -> Unit,
    onReview: () -> Unit,
    onRestore: () -> Unit,
    onRestartCountdown: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var confirmRestart by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    if (confirmRestart) {
        ConfirmDialog(
            title = "Restart the countdown?",
            message = "The block starts again today and lasts $lengthWeeks weeks. Your routines are not changed.",
            confirmLabel = "Restart countdown",
            onConfirm = onRestartCountdown,
            onDismiss = { confirmRestart = false },
        )
    }
    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore previous accessories?",
            message = "This puts the accessories from before your last rotation back into those routines. Your logged history is not affected.",
            confirmLabel = "Restore",
            onConfirm = onRestore,
            onDismiss = { confirmRestore = false },
        )
    }
    SurfaceCard(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Small), hero = false) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(Spacing.Medium),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(countdown, style = MaterialTheme.typography.titleSmall, color = if (due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (due) "Your block is up. Review your accessories." else "Tap to see how training blocks work",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpandChevron(expanded)
            }
            if (due && !expanded) {
                TextButton(onClick = onReview, modifier = Modifier.padding(horizontal = Spacing.ExtraSmall)) { Text("Review swaps") }
            }
            if (expanded) {
                Column(modifier = Modifier.padding(start = Spacing.Medium, end = Spacing.Medium, bottom = Spacing.Medium), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                    BlockExplainer("What is a block?", "A block is a stretch of $lengthWeeks weeks where your routines stay the same, so you can see real progress before changing anything.")
                    BlockExplainer(
                        "What rotating does",
                        "When a block ends you can swap your accessories for similar moves to keep training fresh. The first two exercises in each routine are main lifts and never change. Everything after them is an accessory. Your logged history is kept, and a swapped-in exercise starts its own history.",
                    )
                    BlockExplainer(
                        "Countdown and reminder",
                        "The countdown shows the days left in this block. On its last day at 9am you get one reminder (it needs notification permission). Nothing changes by itself, you choose what to swap.",
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Block length", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onSetLengthWeeks((lengthWeeks - 1).coerceAtLeast(6)) }) { Icon(Icons.Filled.Remove, contentDescription = "Shorten block") }
                        Text("$lengthWeeks weeks", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { onSetLengthWeeks((lengthWeeks + 1).coerceAtMost(8)) }) { Icon(Icons.Filled.Add, contentDescription = "Lengthen block") }
                    }
                    Button(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text("Review swaps") }
                    Text(
                        "Opens a list of your accessories. Nothing changes until you apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (canRestore) {
                        TextButton(onClick = { confirmRestore = true }) { Text("Restore previous accessories") }
                    }
                    TextButton(onClick = { confirmRestart = true }) { Text("Restart countdown") }
                }
            }
        }
    }
}

@Composable
private fun BlockExplainer(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    TimeGoDialog(
        onDismissRequest = onDismiss,
        eyebrow = "TRAINING BLOCK",
        title = title,
        dismissButton = {
            val dismiss = LocalTimeGoDialogDismiss.current
            TextButton(onClick = dismiss) { Text("Cancel") }
        },
        confirmButton = {
            val dismiss = LocalTimeGoDialogDismiss.current
            Button(onClick = {
                dismiss()
                onConfirm()
            }) { Text(confirmLabel) }
        },
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** End-of-block rotation. Picking an alternative only stages it here; nothing is saved to a routine until "Apply". Closing the
 *  sheet discards everything staged. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RotationSheet(
    routines: List<Routine>,
    routineExercisesById: Map<Long, List<Exercise>>,
    exercises: List<Exercise>,
    guidanceByKey: Map<String, ExerciseGuidance>,
    lengthWeeks: Int,
    profile: com.lsing.timego.profile.TrainingProfile,
    prescriptionFor: (Routine, Exercise) -> com.lsing.timego.data.Prescription?,
    replacementPrescriptionFor: (Routine, Exercise, Exercise) -> com.lsing.timego.data.Prescription?,
    onApply: (List<RotationSwap>) -> Unit,
    onStartNewBlock: () -> Unit,
    onDismiss: () -> Unit,
) {
    var stagedEncoded by rememberSaveable { mutableStateOf(listOf<String>()) }
    var target by rememberSaveable { mutableStateOf<Pair<Long, Long>?>(null) }
    var confirmApply by rememberSaveable { mutableStateOf(false) }
    var offerNewBlock by rememberSaveable { mutableStateOf(false) }
    val staged = decodeRotation(stagedEncoded.toSet())
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }

    target?.let { (routineId, exerciseId) ->
        val original = exercisesById[exerciseId]
        if (original != null) {
            val inRoutine = routineExercisesById[routineId].orEmpty().map { it.id }.toSet()
            RoutineSwapSheet(
                original = original,
                alternatives = run {
                    // The program as it will be once the other staged choices apply; this exercise's own pending choice is set aside.
                    val others = staged.filterNot { it.routineId == routineId && it.fromId == exerciseId }
                    val scope = routines.map { routine ->
                        routineExercisesById[routine.id].orEmpty().map { exercise ->
                            others.firstOrNull { it.routineId == routine.id && it.fromId == exercise.id }?.let { exercisesById[it.toId] } ?: exercise
                        }
                    }
                    smartAlternativesFor(original, exercises, scope, stagedTargets(others, routineId), profile).filter { it.id !in inRoutine }
                },
                guidanceByKey = guidanceByKey,
                footnote = "Added to your list. Nothing is saved until you apply.",
                onPick = { alternative ->
                    stagedEncoded = encodeRotation(stageSwap(staged, RotationSwap(routineId, exerciseId, alternative.id))).toList()
                    target = null
                },
                onDismiss = { target = null },
            )
        }
    }
    if (confirmApply) {
        ConfirmDialog(
            title = "Apply ${staged.size} ${if (staged.size == 1) "swap" else "swaps"}?",
            message = "These accessories are replaced in your routines. Your logged history stays, and you can restore the previous accessories from the block card.",
            confirmLabel = "Apply",
            onConfirm = {
                onApply(staged)
                offerNewBlock = true
            },
            onDismiss = { confirmApply = false },
        )
    }
    if (offerNewBlock) {
        TimeGoDialog(
            onDismissRequest = onDismiss,
            eyebrow = "TRAINING BLOCK",
            title = "Start a new block?",
            dismissButton = { TextButton(onClick = onDismiss) { Text("Not yet") } },
            confirmButton = {
                Button(onClick = {
                    onStartNewBlock()
                    onDismiss()
                }) { Text("Start $lengthWeeks-week block") }
            },
        ) {
            Text(
                "Your swaps are saved. Starting a block restarts the countdown today. You can also do this later from the block card.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    TimeGoBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = Spacing.Large).padding(bottom = Spacing.Large).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Review accessory swaps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (staged.isNotEmpty()) {
                    Text(
                        "${staged.size} ready",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                "Tap an accessory to pick a replacement. Nothing is saved until you press Apply, and closing this list discards your choices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = Spacing.Small),
            )
            val withAccessories = routines.mapNotNull { routine ->
                val ordered = routineExercisesById[routine.id].orEmpty()
                val accessoryIds = accessoryExerciseIds(ordered.map { it.id }).toSet()
                val accessories = ordered.filter { it.id in accessoryIds }.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                Triple(routine, ordered.filter { it.id !in accessoryIds }, accessories)
            }
            if (withAccessories.isEmpty()) {
                Text("None of your routines has accessories yet.", style = MaterialTheme.typography.bodyMedium)
            }
            withAccessories.forEachIndexed { index, (routine, mainLifts, accessories) ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(top = Spacing.Medium), color = MaterialTheme.colorScheme.outlineVariant)
                Text(routine.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.Medium))
                if (mainLifts.isNotEmpty()) {
                    Text(
                        "Fixed: ${mainLifts.joinToString(" \u00b7 ") { it.name }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                    )
                }
                accessories.forEach { exercise ->
                    val choice = staged.firstOrNull { it.routineId == routine.id && it.fromId == exercise.id }
                    val hasOptions = alternativesFor(exercise, exercises).isNotEmpty()
                    val prescription = prescriptionFor(routine, exercise)?.let(::prescriptionLabel)
                    if (choice != null) {
                        StagedSwapRow(
                            from = exercise.name,
                            to = exercisesById[choice.toId]?.name.orEmpty(),
                            before = prescription,
                            after = exercisesById[choice.toId]?.let { replacementPrescriptionFor(routine, exercise, it) }?.let(::prescriptionLabel),
                            onUndo = { stagedEncoded = encodeRotation(unstageSwap(staged, routine.id, exercise.id)).toList() },
                            onChange = { target = routine.id to exercise.id },
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = hasOptions) { target = routine.id to exercise.id }
                                .padding(vertical = Spacing.Small),
                        ) {
                            Text(
                                exercise.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (hasOptions) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            prescription?.let {
                                Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = Spacing.Small))
                            }
                            if (hasOptions) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Choose a replacement for ${exercise.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { confirmApply = true },
                enabled = staged.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.Medium),
            ) { Text(if (staged.isEmpty()) "Choose swaps to apply" else "Apply ${staged.size} ${if (staged.size == 1) "swap" else "swaps"}") }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Close without changes") }
        }
    }
}

/** A swap chosen but not yet applied: tinted so it stands out, the old exercise struck through, the new one in bold, and the
 *  sets and reps it will keep. */
@Composable
private fun StagedSwapRow(from: String, to: String, before: String?, after: String?, onUndo: () -> Unit, onChange: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.ExtraSmall)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clickable(onClick = onChange)
            .padding(start = Spacing.Medium, top = Spacing.Small, bottom = Spacing.Small, end = Spacing.ExtraSmall),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(from, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textDecoration = TextDecoration.LineThrough)
            Text(to, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            val sets = when {
                after == null -> null
                after == before -> "Keeps $after"
                before == null -> "Sets and reps: $after"
                else -> "Sets and reps change from $before to $after"
            }
            sets?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        TextButton(onClick = onUndo) { Text("Undo") }
    }
}

package com.lsing.timego.ui.log

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lsing.timego.data.Exercise
import com.lsing.timego.domain.ReferenceSet
import com.lsing.timego.ui.common.TimeGoBottomSheet
import com.lsing.timego.ui.theme.Spacing

/** Opens the swap sheet for the exercise with this name; null outside the active-session list. */
internal val LocalSwapExercise = compositionLocalOf<((String) -> Unit)?> { null }

/** Names of exercises that currently have alternatives to offer, so the header only shows a swap icon where it does something. */
/** Landing-page line such as "Accessory swap in 12 days"; null when no block exists. */
internal val LocalBlockCountdown = compositionLocalOf<String?> { null }

internal val LocalSwappableNames = compositionLocalOf<Set<String>> { emptySet() }

/** One alternative: how it differs from the main exercise, and its own last set when it has one. */
internal data class AlternativeRow(val exercise: Exercise, val difference: String?, val ownLast: ReferenceSet?)

/** "Last 100 kg x 8", plus the exercise it came from when it is borrowed from another one. */
internal fun referenceLine(reference: ReferenceSet?): String? {
    val set = reference?.set ?: return null
    if (set.reps <= 0) return null
    val kg = "%.1f".format(set.weightKg).trimEnd('0').trimEnd('.')
    val base = "Last $kg kg \u00d7 ${set.reps}"
    return reference.from?.let { "$base on ${it.name}" } ?: base
}

/** Bottom sheet listing the curated alternatives of [original]. Picking one swaps it for this session only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwapExerciseSheet(
    original: Exercise,
    mainMuscles: String?,
    mainLast: ReferenceSet?,
    alternatives: List<AlternativeRow>,
    footnote: String = "For this workout only. Change a program from its settings.",
    onPick: (Exercise) -> Unit,
    onDismiss: () -> Unit,
) {
    TimeGoBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = Spacing.Large).padding(bottom = Spacing.Large)) {
            Text("Swap ${original.name}", style = MaterialTheme.typography.titleMedium)
            // What the main exercise trains and your last set on it are shown once here, not repeated on every row.
            mainMuscles?.let {
                Text("Trains ${it.replaceFirstChar { c -> c.lowercase() }}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
            }
            referenceLine(mainLast)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                footnote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.ExtraSmall, bottom = Spacing.Small),
            )
            alternatives.forEach { row ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(row.exercise) }
                        .padding(vertical = Spacing.Small),
                ) {
                    Text(row.exercise.name, style = MaterialTheme.typography.titleSmall)
                    row.difference?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    referenceLine(row.ownLast)?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

/** The alternatives sheet for the routine editor and the block rotation: no last set, just how each option differs. */
@Composable
internal fun RoutineSwapSheet(
    original: Exercise,
    alternatives: List<Exercise>,
    guidanceByKey: Map<String, com.lsing.timego.data.guidance.ExerciseGuidance>,
    footnote: String,
    onPick: (Exercise) -> Unit,
    onDismiss: () -> Unit,
) {
    val originalGuidance = guidanceByKey[com.lsing.timego.domain.baseCatalogueKey(original)]
    SwapExerciseSheet(
        original = original,
        mainMuscles = musclesLabel(originalGuidance, original, count = 3),
        mainLast = null,
        alternatives = alternatives.map { alternative ->
            AlternativeRow(
                exercise = alternative,
                difference = com.lsing.timego.domain.differenceNote(original, originalGuidance, alternative, guidanceByKey[com.lsing.timego.domain.baseCatalogueKey(alternative)]),
                ownLast = null,
            )
        },
        footnote = footnote,
        onPick = onPick,
        onDismiss = onDismiss,
    )
}

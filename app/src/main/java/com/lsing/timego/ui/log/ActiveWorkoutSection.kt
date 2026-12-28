package com.lsing.timego.ui.log

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.SetLog
import com.lsing.timego.domain.formatCalisthenicsWeight
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.categoryVisual
import com.lsing.timego.ui.common.exerciseDisplayRegion
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.LedgerFigureEmphasis
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.theme.PlateGreen
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.theme.TimeGoMotion

private val ActiveRowShape = G2RoundedCornerShape(16.dp)

/**
 * Pinned Active Workout Section that displays the list of exercises and completed sets
 * logged in the current active session.
 */
@Composable
fun ActiveWorkoutSection(
    activeSetsByExercise: Map<Long, List<SetLog>>,
    exercisesById: Map<Long, Exercise>,
    selectedExerciseId: Long?,
    onSelectExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = activeSetsByExercise.isNotEmpty(),
        enter = androidx.compose.animation.expandVertically(TimeGoMotion.expandEnter) + androidx.compose.animation.fadeIn(TimeGoMotion.fadeEnter),
        exit = androidx.compose.animation.shrinkVertically(TimeGoMotion.expandExit) + androidx.compose.animation.fadeOut(TimeGoMotion.fadeExit),
    ) {
        val totalSets = activeSetsByExercise.values.sumOf { it.size }
        val allSetIds = remember(activeSetsByExercise) {
            activeSetsByExercise.values.flatten().mapTo(HashSet()) { it.id }
        }
        var knownSetIds by remember { mutableStateOf<Set<Long>>(allSetIds) }
        var latestNewSetId by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(allSetIds) {
            val newlyAdded = allSetIds - knownSetIds
            if (newlyAdded.isNotEmpty()) {
                latestNewSetId = newlyAdded.maxOrNull()
            }
            knownSetIds = allSetIds
        }

        SurfaceCard(
            hero = true,
            modifier = modifier.fillMaxWidth().padding(bottom = Spacing.Medium),
        ) {
            Column(modifier = Modifier.padding(Spacing.Medium), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Current Session",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                AnimatedContent(
                    targetState = totalSets,
                    transitionSpec = {
                        val enter = slideInVertically(TimeGoMotion.navigationInOffset) { height -> height / 2 } + fadeIn(TimeGoMotion.fadeEnter)
                        val exit = slideOutVertically(TimeGoMotion.navigationOutOffset) { height -> -height / 2 } + fadeOut(TimeGoMotion.fadeExit)
                        enter togetherWith exit
                    },
                    label = "totalSetsCounter",
                ) { count ->
                    Text(
                        text = "$count set${if (count == 1) "" else "s"} logged",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            activeSetsByExercise.forEach { (exerciseId, sets) ->
                val exercise = exercisesById[exerciseId] ?: return@forEach
                val visual = categoryVisual(exercise.category)
                val selected = exerciseId == selectedExerciseId
                val rowColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow,
                    animationSpec = TimeGoMotion.colorFade,
                    label = "activeExerciseRowColor",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ActiveRowShape)
                        .background(rowColor)
                        .clickable { onSelectExercise(exerciseId) }
                        .padding(horizontal = Spacing.Medium, vertical = Spacing.Medium),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.ExtraSmall),
                    ) {
                        Icon(
                            visual.icon,
                            contentDescription = null,
                            tint = visual.accent,
                            modifier = Modifier.size(18.dp).padding(end = 4.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val shownName = LocalDisplayNames.current[exercise.name] ?: exercise.name
                            val qualifier = LocalVariantQualifiers.current[exercise.name]
                            val region = exerciseDisplayRegion(exercise)
                            val subtitle = if (qualifier != null) "$region \u00b7 $qualifier" else region
                            Text(
                                text = shownName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AnimatedContent(
                            targetState = sets.size,
                            transitionSpec = {
                                val enter = slideInVertically(TimeGoMotion.navigationInOffset) { height -> height / 2 } + fadeIn(TimeGoMotion.fadeEnter)
                                val exit = slideOutVertically(TimeGoMotion.navigationOutOffset) { height -> -height / 2 } + fadeOut(TimeGoMotion.fadeExit)
                                enter togetherWith exit
                            },
                            label = "exerciseSetCount",
                        ) { count ->
                            Text(
                                text = "$count set${if (count == 1) "" else "s"}",
                                style = LedgerFigureValue.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Completed sets chips / badges
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        sets.forEachIndexed { index, set ->
                            val isNewlyLogged = set.id !in knownSetIds || set.id == latestNewSetId
                            CompletedSetBadge(
                                index = index + 1,
                                set = set,
                                exercise = exercise,
                                animateIn = isNewlyLogged,
                            )
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun CompletedSetBadge(
    index: Int,
    set: SetLog,
    exercise: Exercise,
    animateIn: Boolean,
) {
    val badgeScale = remember(set.id) { Animatable(if (animateIn) 0.4f else 1f) }
    LaunchedEffect(set.id) {
        if (badgeScale.value < 1f) {
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val setText = when (exercise.loggingType) {
        LoggingType.HOLD.name -> {
            "${set.holdSeconds ?: 0}s"
        }
        LoggingType.DURATION_DISTANCE.name -> {
            val mins = set.durationMinutes?.let { "%.1fm".format(it) } ?: "--"
            val dist = set.distanceKm?.let { " (${"%.1f".format(it)}km)" } ?: ""
            "$mins$dist"
        }
        else -> {
            val weightStr = if (exercise.category == com.lsing.timego.data.ExerciseCategory.CALISTHENICS.name && set.addedWeightKg != null) {
                formatCalisthenicsWeight(set.addedWeightKg)
            } else {
                "${set.weightKg}kg"
            }
            val rpeStr = set.rpe?.let { " @$it" } ?: ""
            "$weightStr x ${set.reps}$rpeStr"
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .graphicsLayer {
                scaleX = badgeScale.value
                scaleY = badgeScale.value
            }
            .clip(CircleShape)
            .background(
                if (set.isWarmup) MaterialTheme.colorScheme.surfaceVariant
                else MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (set.isWarmup) MaterialTheme.colorScheme.outline else PlateGreen),
        ) {
            if (set.isWarmup) {
                Text(
                    "W",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.surface,
                )
            } else {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Text(
            text = " $index: $setText",
            style = LedgerFigureEmphasis.copy(fontSize = 12.sp),
            color = if (set.isWarmup) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

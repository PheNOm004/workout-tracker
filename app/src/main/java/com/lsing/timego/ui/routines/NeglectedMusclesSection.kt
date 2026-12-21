package com.lsing.timego.ui.routines

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.domain.MuscleTrainingRhythm
import com.lsing.timego.ui.common.SurfaceCard
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.common.regionColor
import com.lsing.timego.ui.common.sessionDisplayRegion
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.Hairline
import com.lsing.timego.ui.theme.LedgerFigureValue
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.theme.TimeGoMotion
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TOTAL_MUSCLE_GROUPS = MuscleGroup.entries.count { it != MuscleGroup.FULL_BODY }
private val LAST_TRAINED_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

@Composable
fun NeglectedMusclesSection(
    groups: List<MuscleTrainingRhythm>,
    modifier: Modifier = Modifier,
) {
    var expandedGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val displayed = groups.take(6)

    Column(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "NOT TRAINED IN A WHILE",
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${groups.size} of $TOTAL_MUSCLE_GROUPS muscle groups",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Longest gap first. Each box is a week, brighter for more sets. The tick marks your last session.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(Spacing.Medium))

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                displayed.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(thickness = 1.dp, color = Hairline)
                    }
                    NeglectedMuscleRow(
                        item = item,
                        isExpanded = expandedGroup == item.muscleGroup,
                        onToggle = {
                            expandedGroup = if (expandedGroup == item.muscleGroup) null else item.muscleGroup
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "12 weeks ago",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "this week",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (groups.size > 6) {
            Text(
                text = "Showing the six longest-neglected groups.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun NeglectedMuscleRow(
    item: MuscleTrainingRhythm,
    isExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val regionLabel = sessionDisplayRegion(item.muscleGroup, hasBackMuscles = false)?.label ?: "Core"
    val plateColor = regionColor(regionLabel)
    val lastSessionWeekIndex = item.daysSince
        ?.takeIf { it in 0 until item.weeklySetCounts.size * 7 }
        ?.let { item.weeklySetCounts.size - 1 - (it / 7) }
        ?: -1
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = TimeGoMotion.rotate,
        label = "neglectedChevron",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.width(88.dp)) {
                Text(
                    text = formatEnumLabel(item.muscleGroup),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(plateColor),
                    )
                    Text(
                        text = regionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                item.weeklySetCounts.forEachIndexed { weekIndex, setCount ->
                    val boxColor = when {
                        setCount <= 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                        setCount == 1 -> plateColor.copy(alpha = 0.5f)
                        else -> plateColor
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(24.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(boxColor),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (weekIndex == lastSessionWeekIndex) plateColor else Color.Transparent),
                        )
                    }
                }
            }

            Text(
                text = item.daysSince?.let { "$it d" } ?: "Never",
                style = LedgerFigureValue.copy(fontSize = 13.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 44.dp),
            )

            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation),
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(TimeGoMotion.expandEnter) + fadeIn(TimeGoMotion.fadeEnter),
            exit = shrinkVertically(TimeGoMotion.expandExit) + fadeOut(TimeGoMotion.fadeExit),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val lastDate = item.lastTrainedDate
                if (lastDate != null) {
                    Text(
                        text = "Last trained ${lastDate.format(LAST_TRAINED_DATE_FORMATTER)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.lastExerciseName != null) {
                        val setWord = if (item.lastExerciseSetCount == 1) "set" else "sets"
                        Text(
                            text = "${item.lastExerciseName}, ${item.lastExerciseSetCount} $setWord",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                } else {
                    Text(
                        text = "Never trained",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

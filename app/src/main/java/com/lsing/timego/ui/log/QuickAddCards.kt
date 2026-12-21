package com.lsing.timego.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.domain.MuscleTrainingRhythm
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.common.regionColor
import com.lsing.timego.ui.common.sessionDisplayRegion
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.theme.CardFill
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.Hairline
import com.lsing.timego.ui.theme.LedgerMonoFamily
import com.lsing.timego.ui.theme.PlateBlue
import com.lsing.timego.ui.theme.Spacing

private val QuickAddCardWidth = 196.dp
private val QuickAddCardShape = G2RoundedCornerShape(14.dp)

internal fun quickAddCardFill(surface: Color, regionAccent: Color): Color =
    lerp(surface, regionAccent, 0.085f)

internal fun quickAddCardBorder(hairline: Color, regionAccent: Color): Color =
    lerp(hairline, regionAccent, 0.30f)

internal fun quickAddMusclePillFill(surface: Color, regionAccent: Color): Color =
    lerp(surface, regionAccent, 0.18f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddCardsSection(
    state: QuickAddUiState,
    onAddExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.cards.isEmpty() && state.neglectedMuscles.isEmpty()) return

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.Small, bottom = Spacing.Medium),
    ) {
        if (state.cards.isNotEmpty()) {
            val eyebrow = if (state.contextEyebrow.isNotBlank()) {
                "QUICK ADD  \u00b7  ${state.contextEyebrow}"
            } else {
                "QUICK ADD"
            }
            Text(
                text = eyebrow,
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = Spacing.Small),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val bleedPx = Spacing.Large.roundToPx()
                        val expandedMaxWidth = if (constraints.hasBoundedWidth) {
                            constraints.maxWidth + bleedPx * 2
                        } else {
                            constraints.maxWidth
                        }
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = 0, maxWidth = expandedMaxWidth),
                        )
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.placeRelative(x = -bleedPx, y = 0)
                        }
                    }
                    .horizontalScroll(scrollState)
                    .height(IntrinsicSize.Max)
                    .padding(horizontal = Spacing.Large),
            ) {
                state.cards.forEach { card ->
                    key(card.exercise.id) {
                        QuickAddLastTimeCard(
                            card = card,
                            onAdd = { onAddExercise(card.exercise.id) },
                            modifier = Modifier.fillMaxHeight(),
                        )
                    }
                }
            }
        }

        if (state.neglectedMuscles.isNotEmpty()) {
            if (state.cards.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Spacing.Small))
            }
            MostNeglectedMusclesRow(muscles = state.neglectedMuscles)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MostNeglectedMusclesRow(
    muscles: List<MuscleTrainingRhythm>,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = "MOST NEGLECTED",
            style = EyebrowStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            muscles.forEach { item ->
                key(item.muscleGroup) {
                    NeglectedMusclePill(item = item)
                }
            }
        }
    }
}

@Composable
private fun NeglectedMusclePill(
    item: MuscleTrainingRhythm,
) {
    val regionLabel = sessionDisplayRegion(item.muscleGroup, hasBackMuscles = false)?.label ?: "Core"
    val accent = regionColor(regionLabel)
    val pillFill = quickAddCardFill(CardFill, accent)
    val pillBorder = quickAddCardBorder(Hairline, accent)
    val daysLabel = item.daysSince?.let { "$it d" } ?: "Never"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(pillFill, CircleShape)
            .border(1.dp, pillBorder, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Text(
            text = formatEnumLabel(item.muscleGroup),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = daysLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = LedgerMonoFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuickAddLastTimeCard(
    card: QuickAddCardModel,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = regionColor(card.regionLabel)
    val cardFill = quickAddCardFill(CardFill, accent)
    val cardBorder = quickAddCardBorder(Hairline, accent)
    val musclePillFill = quickAddMusclePillFill(CardFill, accent)

    Column(
        modifier = modifier
            .width(QuickAddCardWidth)
            .clip(QuickAddCardShape)
            .background(cardFill, QuickAddCardShape)
            .border(1.dp, cardBorder, QuickAddCardShape)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(musclePillFill, CircleShape)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Text(
                text = card.primaryMuscleLabel ?: card.regionLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = card.displayName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (card.lastTimeText != null || card.targetText != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                card.lastTimeText?.let { last ->
                    LedgerPairRow(
                        label = "Last time",
                        value = last,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
                card.targetText?.let { target ->
                    LedgerPairRow(
                        label = "Target",
                        value = target,
                        valueColor = if (card.targetIsCoach) {
                            PlateBlue
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Spacer(modifier = Modifier.weight(1f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = card.reasonText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            val addInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .tactilePress(addInteraction, pressedScale = 0.95f)
                    .semantics { contentDescription = "Add ${card.displayName}" }
                    .clickable(
                        interactionSource = addInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onAdd,
                    ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerPairRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = LedgerMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

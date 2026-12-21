package com.lsing.timego.ui.log

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lsing.timego.ui.common.regionColor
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

@Immutable
@JvmInline
private value class QuickAddCardList(val items: List<QuickAddCardModel>)

@Immutable
private data class QuickAddCardColors(
    val accent: Color,
    val fill: Color,
    val border: Color,
    val pillFill: Color,
)

@Immutable
private data class QuickAddCardTextStyles(
    val pillLabel: TextStyle,
    val pillMeta: TextStyle,
    val title: TextStyle,
    val reason: TextStyle,
    val addButton: TextStyle,
    val pairLabel: TextStyle,
    val pairValue: TextStyle,
)

@Composable
private fun rememberQuickAddCardTextStyles(): QuickAddCardTextStyles {
    val labelSmall = MaterialTheme.typography.labelSmall
    val labelMedium = MaterialTheme.typography.labelMedium
    val titleSmall = MaterialTheme.typography.titleSmall
    return remember(labelSmall, labelMedium, titleSmall) {
        QuickAddCardTextStyles(
            pillLabel = labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            pillMeta = labelSmall.copy(
                fontFamily = LedgerMonoFamily,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            title = titleSmall.copy(fontWeight = FontWeight.Bold),
            reason = labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            addButton = labelMedium.copy(fontWeight = FontWeight.SemiBold),
            pairLabel = labelSmall.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            pairValue = labelMedium.copy(
                fontFamily = LedgerMonoFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
            ),
        )
    }
}

private fun Modifier.bleedHorizontal(bleed: Dp): Modifier = layout { measurable, constraints ->
    val bleedPx = bleed.roundToPx()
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

internal fun quickAddCardFill(surface: Color, regionAccent: Color): Color =
    lerp(surface, regionAccent, 0.085f)

internal fun quickAddCardBorder(hairline: Color, regionAccent: Color): Color =
    lerp(hairline, regionAccent, 0.30f)

internal fun quickAddMusclePillFill(surface: Color, regionAccent: Color): Color =
    lerp(surface, regionAccent, 0.18f)

@Composable
fun QuickAddCardsSection(
    state: QuickAddUiState,
    onAddExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
    quickAddScrollState: ScrollState = rememberScrollState(),
    neglectedScrollState: ScrollState = rememberScrollState(),
) {
    if (state.cards.isEmpty() && state.neglectedCards.isEmpty()) return

    val textStyles = rememberQuickAddCardTextStyles()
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

            QuickAddCardRow(
                cards = QuickAddCardList(state.cards),
                scrollState = quickAddScrollState,
                textStyles = textStyles,
                onAddExercise = onAddExercise,
            )
        }

        if (state.neglectedCards.isNotEmpty()) {
            if (state.cards.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Spacing.Medium))
            }
            Text(
                text = "MOST NEGLECTED",
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = Spacing.Small),
            )
            QuickAddCardRow(
                cards = QuickAddCardList(state.neglectedCards),
                scrollState = neglectedScrollState,
                textStyles = textStyles,
                onAddExercise = onAddExercise,
            )
        }
    }
}

@Composable
private fun QuickAddCardRow(
    cards: QuickAddCardList,
    scrollState: ScrollState,
    textStyles: QuickAddCardTextStyles,
    onAddExercise: (Long) -> Unit,
) {
    // Bounded to at most 6 Quick Add / 3 Neglected cards; Row + IntrinsicSize.Max equalizes card
    // heights without SubcomposeLayout's intrinsic-measurement restriction on LazyRow.
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .bleedHorizontal(Spacing.Large)
            .horizontalScroll(scrollState)
            .height(IntrinsicSize.Max)
            .padding(horizontal = Spacing.Large),
    ) {
        cards.items.forEach { card ->
            key(card.exercise.id) {
                val onAdd = remember(card.exercise.id, onAddExercise) {
                    { onAddExercise(card.exercise.id) }
                }
                QuickAddLastTimeCard(
                    card = card,
                    textStyles = textStyles,
                    onAdd = onAdd,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun QuickAddLastTimeCard(
    card: QuickAddCardModel,
    textStyles: QuickAddCardTextStyles,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = CardFill
    val hairline = Hairline
    val accent = regionColor(card.regionLabel)
    val colors = remember(surface, hairline, accent) {
        QuickAddCardColors(
            accent = accent,
            fill = quickAddCardFill(surface, accent),
            border = quickAddCardBorder(hairline, accent),
            pillFill = quickAddMusclePillFill(surface, accent),
        )
    }

    Column(
        modifier = modifier
            .width(QuickAddCardWidth)
            .clip(QuickAddCardShape)
            .background(colors.fill, QuickAddCardShape)
            .border(1.dp, colors.border, QuickAddCardShape)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.pillFill, CircleShape)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            )
            Text(
                text = card.primaryMuscleLabel ?: card.regionLabel,
                style = textStyles.pillLabel,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            card.pillMetaText?.let { meta ->
                Text(
                    text = meta,
                    style = textStyles.pillMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = card.displayName,
            style = textStyles.title,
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
                        labelStyle = textStyles.pairLabel,
                        valueStyle = textStyles.pairValue,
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
                        labelStyle = textStyles.pairLabel,
                        valueStyle = textStyles.pairValue,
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
                style = textStyles.reason,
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
                        style = textStyles.addButton,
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
    labelStyle: TextStyle,
    valueStyle: TextStyle,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = valueStyle,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

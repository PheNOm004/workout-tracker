package com.lsing.timego.ui.log

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.lsing.timego.ui.common.regionColor
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.theme.CardFill
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.G2RoundedCornerShape
import com.lsing.timego.ui.theme.Hairline
import com.lsing.timego.ui.theme.LedgerMonoFamily
import com.lsing.timego.ui.theme.LocalTimeGoDark
import com.lsing.timego.ui.theme.PlateBlue
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.theme.TimeGoMotion

private val QuickAddCardWidth = 188.dp
private val QuickAddCardHeight = 224.dp
private val QuickAddCardShape = G2RoundedCornerShape(16.dp)
private val QuickAddLedgerShape = G2RoundedCornerShape(12.dp)

@Composable
fun QuickAddCardsSection(
    state: QuickAddUiState,
    onAddExercise: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.cards.isEmpty()) return

    val listState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Start,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.Small, bottom = Spacing.Medium),
    ) {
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

        // Bleed past the parent LazyColumn's horizontal screen edge so cards scroll edge-to-edge
        // while the first card still aligns flush with screen content via contentPadding.
        LazyRow(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(horizontal = Spacing.Large),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.layout { measurable, constraints ->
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
            },
        ) {
            items(
                items = state.cards,
                key = { it.exercise.id },
            ) { card ->
                QuickAddLastTimeCard(
                    card = card,
                    onAdd = { onAddExercise(card.exercise.id) },
                    modifier = Modifier.animateItem(
                        placementSpec = TimeGoMotion.navigationInOffset,
                    ),
                )
            }
        }
    }
}

@Composable
private fun QuickAddLastTimeCard(
    card: QuickAddCardModel,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalTimeGoDark.current
    val accent = regionColor(card.regionLabel)
    val cardFill = lerp(CardFill, accent, if (isDark) 0.055f else 0.045f)
    val cardBorder = lerp(Hairline, accent, if (isDark) 0.22f else 0.18f)
    val ledgerFill = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .width(QuickAddCardWidth)
            .height(QuickAddCardHeight)
            .clip(QuickAddCardShape)
            .background(cardFill, QuickAddCardShape)
            .border(1.dp, cardBorder, QuickAddCardShape)
            .padding(Spacing.Medium),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top: region plate colour dot + exercise name (up to 2 lines, never clipped).
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = card.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(Spacing.Small))

            // Middle: mono ledger pair for Last time and Today's target (or plan range).
            if (card.lastTimeText != null || card.todayTargetText != null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(QuickAddLedgerShape)
                        .background(ledgerFill, QuickAddLedgerShape)
                        .border(1.dp, Hairline, QuickAddLedgerShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    card.lastTimeText?.let { last ->
                        LedgerPairRow(
                            label = "Last time",
                            value = last,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    card.todayTargetText?.let { target ->
                        LedgerPairRow(
                            label = "Today",
                            value = target,
                            valueColor = if (card.todayTargetIsCoach) {
                                PlateBlue
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Concise truthful reason from the ranking engine's strongest signal.
            Text(
                text = card.reasonText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.weight(1f))

            // Bottom: sole red action element on the card, 48dp minimum touch target.
            val addInteraction = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .tactilePress(addInteraction, pressedScale = 0.96f)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .semantics { contentDescription = "Add ${card.displayName}" }
                    .clickable(
                        interactionSource = addInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onAdd,
                    ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Add",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

package com.lsing.timego.ui.log

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.lsing.timego.domain.EquipmentChoice
import com.lsing.timego.ui.common.tactilePress
import com.lsing.timego.ui.theme.EyebrowStyle
import com.lsing.timego.ui.theme.Hairline
import com.lsing.timego.ui.theme.LocalTimeGoDark
import com.lsing.timego.ui.theme.PlateBlue
import com.lsing.timego.ui.theme.Spacing
import com.lsing.timego.ui.theme.TimeGoMotion
import kotlin.math.ln

/** Exercise row name to its shared user-facing headline from [com.lsing.timego.domain.VariantIndex.displayName]. */
internal val LocalDisplayNames = compositionLocalOf<Map<String, String>> { emptyMap() }

/** Exercise row name to its short equipment/grip qualifier from [com.lsing.timego.domain.VariantIndex.qualifierOf]. */
internal val LocalVariantQualifiers = compositionLocalOf<Map<String, String>> { emptyMap() }

/** Which inline variant picker tray is currently open inside an expanded exercise card. */
internal enum class VariantPicker { NONE, EQUIPMENT, GRIP }

/** Minimising while a variant picker is open closes only the picker; only when no picker is open
 *  does toggling the header collapse the exercise card. */
internal fun dismissPickerOrCollapseCard(activePicker: VariantPicker): Pair<VariantPicker, Boolean> =
    if (activePicker != VariantPicker.NONE) VariantPicker.NONE to false else VariantPicker.NONE to true

/** Compact inline pills under the exercise title ("Barbell ▾", "Neutral grip ▾"). Each pill opens its own
 *  wrapping tray independently and softens the other pill while open so ownership is unmistakable. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VariantPillBar(
    selectedEquipment: String?,
    selectedGrip: String?,
    activePicker: VariantPicker,
    onTogglePicker: (VariantPicker) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        selectedEquipment?.let { label ->
            val isActive = activePicker == VariantPicker.EQUIPMENT
            val isDimmed = activePicker != VariantPicker.NONE && !isActive
            VariantTogglePill(
                text = label,
                expanded = isActive,
                dimmed = isDimmed,
                contentDescription = if (isActive) "Hide equipment options" else "Change equipment",
                onClick = { onTogglePicker(if (isActive) VariantPicker.NONE else VariantPicker.EQUIPMENT) },
            )
        }
        selectedGrip?.let { label ->
            val isActive = activePicker == VariantPicker.GRIP
            val isDimmed = activePicker != VariantPicker.NONE && !isActive
            VariantTogglePill(
                text = "$label grip",
                expanded = isActive,
                dimmed = isDimmed,
                contentDescription = if (isActive) "Hide grip options" else "Change grip",
                onClick = { onTogglePicker(if (isActive) VariantPicker.NONE else VariantPicker.GRIP) },
            )
        }
    }
}

@Composable
private fun VariantTogglePill(
    text: String,
    expanded: Boolean,
    dimmed: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = TimeGoMotion.rotate,
        label = "variantPillChevron",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            expanded -> PlateBlue.copy(alpha = 0.22f)
            dimmed -> Color.Transparent
            else -> PlateBlue.copy(alpha = 0.14f)
        },
        animationSpec = TimeGoMotion.colorFade,
        label = "variantPillBg",
    )
    val edgeColor by animateColorAsState(
        targetValue = when {
            expanded -> PlateBlue.copy(alpha = 0.65f)
            dimmed -> MaterialTheme.colorScheme.outlineVariant
            else -> PlateBlue.copy(alpha = 0.45f)
        },
        animationSpec = TimeGoMotion.colorFade,
        label = "variantPillEdge",
    )
    val contentColor by animateColorAsState(
        targetValue = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else PlateBlue,
        animationSpec = TimeGoMotion.colorFade,
        label = "variantPillContent",
    )
    val pillShape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .tactilePress(pressedScale = 0.96f)
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, edgeColor, pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
        Icon(
            Icons.Filled.KeyboardArrowDown,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(14.dp).graphicsLayer { rotationZ = rotation },
        )
    }
}

/** Log-scaled usage familiarity (0..1) so occasional variations stay visibly distinct from unused ones. */
private fun variantFamiliarity(count: Int, maxCount: Int): Float {
    if (maxCount <= 0 || count <= 0) return 0f
    return (ln(1.0 + count) / ln(1.0 + maxCount)).toFloat().coerceIn(0f, 1f)
}

/** 3-stop Plate Colours frequency ramp (slate -> green -> gold), avoiding red/blue action and selection roles.
 *  Every stop meets >= 5.2:1 contrast against surfaceContainerLow in both dark and light themes. */
private fun familiarityLabelColor(familiarity: Float, isDark: Boolean): Color {
    val t = familiarity.coerceIn(0f, 1f)
    val low = if (isDark) Color(0xFF8A8E97) else Color(0xFF63676F)
    val mid = if (isDark) Color(0xFF5AD495) else Color(0xFF0B7443)
    val high = if (isDark) Color(0xFFF8CC2F) else Color(0xFF915B00)
    return if (t <= 0.5f) {
        lerp(low, mid, t * 2f)
    } else {
        lerp(mid, high, (t - 0.5f) * 2f)
    }
}

/** Inset wrapping picker tray shown below the card divider when an Equipment or Grip pill is tapped.
 *  Options wrap across lines via [FlowRow] so long names like "Smith machine" never clip horizontally.
 *  Selection is indicated strictly by border/check while label color always reflects usage frequency. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VariantPickerTray(
    eyebrow: String,
    choices: List<EquipmentChoice>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    usageCounts: Map<Long, Int> = emptyMap(),
    onDismiss: (() -> Unit)? = null,
) {
    val trayShape = RoundedCornerShape(12.dp)
    val chipShape = RoundedCornerShape(10.dp)
    val isDark = LocalTimeGoDark.current
    val maxCount = choices.maxOfOrNull { choice -> choice.memberIds.sumOf { usageCounts[it] ?: 0 } } ?: 0
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(trayShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, Hairline, trayShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onDismiss != null) Modifier.clickable(onClick = onDismiss) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(eyebrow, style = EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onDismiss != null) {
                Icon(
                    Icons.Filled.KeyboardArrowUp,
                    contentDescription = "Hide ${eyebrow.lowercase()} options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            choices.forEach { choice ->
                val isSelected = choice.label == selected
                val count = choice.memberIds.sumOf { usageCounts[it] ?: 0 }
                val familiarity = variantFamiliarity(count, maxCount)
                val borderWidth = if (isSelected) 1.5.dp else 1.dp
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) PlateBlue else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    animationSpec = TimeGoMotion.colorFade,
                    label = "trayChipBorder",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (maxCount == 0) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        familiarityLabelColor(familiarity, isDark)
                    },
                    animationSpec = TimeGoMotion.colorFade,
                    label = "trayChipLabel",
                )
                Row(
                    modifier = Modifier
                        .tactilePress(pressedScale = 0.95f)
                        .clip(chipShape)
                        .border(borderWidth, borderColor, chipShape)
                        .clickable { onSelect(choice.label) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = PlateBlue,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(choice.label, style = MaterialTheme.typography.labelMedium, color = labelColor)
                }
            }
        }
    }
}

/** The equipment this exercise was done on: pick it before logging so history, targets and progress stay like with like. */
@Composable
internal fun EquipmentChips(choices: List<EquipmentChoice>, selected: String?, onSelect: (String) -> Unit, caption: String? = null) {
    val chipShape = RoundedCornerShape(10.dp)
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        caption?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        choices.forEach { choice ->
            val isSelected = choice.label == selected
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) PlateBlue.copy(alpha = 0.16f) else Color.Transparent,
                animationSpec = TimeGoMotion.colorFade,
                label = "chipContainer",
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) PlateBlue.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outlineVariant,
                animationSpec = TimeGoMotion.colorFade,
                label = "chipBorder",
            )
            val labelColor by animateColorAsState(
                targetValue = if (isSelected) PlateBlue else MaterialTheme.colorScheme.onSurface,
                animationSpec = TimeGoMotion.colorFade,
                label = "chipLabel",
            )
            Row(
                modifier = Modifier
                    .tactilePress(pressedScale = 0.95f)
                    .clip(chipShape)
                    .background(containerColor)
                    .border(1.dp, borderColor, chipShape)
                    .clickable { if (!isSelected) onSelect(choice.label) }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(choice.label, style = MaterialTheme.typography.labelMedium, color = labelColor)
            }
        }
    }
}

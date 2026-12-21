package com.lsing.timego.ui.log

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.lsing.timego.domain.EquipmentChoice
import com.lsing.timego.ui.theme.Spacing

/** Row name to the one name shown for its equipment family ("Dumbbell Bench Press" shows as "Bench Press"). */
internal val LocalDisplayNames = compositionLocalOf<Map<String, String>> { emptyMap() }

/** The equipment this exercise was done on: pick it before logging so history, targets and progress stay like with like. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EquipmentChips(choices: List<EquipmentChoice>, selected: String?, onSelect: (String) -> Unit, caption: String? = null) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        caption?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        choices.forEach { choice ->
            FilterChip(
                selected = choice.label == selected,
                onClick = { if (choice.label != selected) onSelect(choice.label) },
                label = { Text(choice.label, style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

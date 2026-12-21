package com.lsing.timego.ui.log

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lsing.timego.data.Prescription
import com.lsing.timego.ui.common.LocalTimeGoDialogDismiss
import com.lsing.timego.ui.common.TimeGoDialog
import com.lsing.timego.ui.theme.Spacing

/** A quiet "Why these numbers?" link under an exercise's sets and reps; opens the reasons behind them. Shows nothing for
 *  hand-set programs, which carry no reasons. */
@Composable
internal fun PrescriptionWhyLink(exerciseName: String, prescription: Prescription?) {
    if (prescription == null || prescription.reasons.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Text(
        "Why these numbers?",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable { open = true }.padding(vertical = 4.dp),
    )
    if (open) {
        TimeGoDialog(
            onDismissRequest = { open = false },
            eyebrow = exerciseName.uppercase(),
            title = "Where ${prescription.sets} x ${prescription.repMin}-${prescription.repMax} comes from",
            confirmButton = {
                val dismiss = LocalTimeGoDialogDismiss.current
                Button(onClick = dismiss) { Text("Got it") }
            },
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                prescription.reasons.forEach { reason ->
                    Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                prescription.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

package com.lsing.timego.domain

import kotlin.math.round

data class WarmupStep(
    val weightKg: Double,
    val reps: Int,
    val percentLabel: String,
)

fun generateWarmupSets(
    workingWeightKg: Double,
    stepKg: Double = DEFAULT_WEIGHT_INCREMENT_KG,
    barWeightKg: Double? = null,
): List<WarmupStep> {
    if (!workingWeightKg.isFinite() || workingWeightKg <= 0.0) return emptyList()
    if (barWeightKg != null && workingWeightKg <= barWeightKg) return emptyList()

    val quantum = if (stepKg > 0.0) stepKg else DEFAULT_WEIGHT_INCREMENT_KG
    val ramp = if (workingWeightKg >= 40.0 || (barWeightKg != null && workingWeightKg >= barWeightKg + 20.0)) {
        listOf(Triple(0.50, 8, "50%"), Triple(0.70, 5, "70%"), Triple(0.85, 2, "85%"))
    } else {
        listOf(Triple(0.50, 8, "50%"), Triple(0.75, 4, "75%"))
    }

    val seenWeights = mutableSetOf<Double>()
    val result = mutableListOf<WarmupStep>()
    for ((pct, reps, label) in ramp) {
        var rounded = round((workingWeightKg * pct) / quantum) * quantum
        if (barWeightKg != null) {
            rounded = rounded.coerceAtLeast(barWeightKg)
        }
        if (rounded > 0.0 && rounded < workingWeightKg - 1e-6 && seenWeights.add(rounded)) {
            result += WarmupStep(weightKg = rounded, reps = reps, percentLabel = label)
        }
    }
    return result
}

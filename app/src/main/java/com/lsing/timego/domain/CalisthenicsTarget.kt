package com.lsing.timego.domain

/**
 * Added weight to offer for a calisthenics target stored as total load (body weight + added). Never negative: after
 * body weight rises, "total minus current body weight" would otherwise offer, and log, a weight below zero.
 */
fun targetAddedKg(targetTotalKg: Double, bodyWeightKg: Double?): Double =
    (bodyWeightKg?.let { targetTotalKg - it } ?: targetTotalKg).coerceAtLeast(0.0)

/** Aligns a historical calisthenics set's total load with [currentBodyWeightKg] using its recorded
 *  [addedWeightKg], so a later bodyweight increase never shrinks the suggested added load to zero. */
fun effectiveTotalLoadKg(
    storedWeightKg: Double,
    addedWeightKg: Double?,
    currentBodyWeightKg: Double?,
): Double = if (addedWeightKg != null && currentBodyWeightKg != null && currentBodyWeightKg.isFinite() && currentBodyWeightKg > 0.0) {
    currentBodyWeightKg + addedWeightKg.coerceAtLeast(0.0)
} else {
    storedWeightKg
}

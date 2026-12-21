package com.lsing.timego.domain.ai

import com.lsing.timego.domain.DEFAULT_WEIGHT_INCREMENT_KG
import com.lsing.timego.domain.EscalationTier
import com.lsing.timego.domain.OverloadSuggester
import com.lsing.timego.domain.OverloadSuggestion
import com.lsing.timego.domain.PlateauStatus
import com.lsing.timego.domain.RepRange
import com.lsing.timego.domain.SetPerformance
import com.lsing.timego.domain.classifyPlateauStatus
import com.lsing.timego.domain.escalationTierForRpe
import com.lsing.timego.domain.roundDownToIncrement
import com.lsing.timego.domain.rpeAdjustedOneRepMax
import kotlin.math.abs

/**
 * Adaptive overload engine utilizing exponential smoothing (EMA) over historical performance,
 * RPE-adjusted capacity estimates, and mastery ceiling detection for progressive movement transitions.
 */
class AdaptiveOverloadSuggester(
    private val smoothingAlpha: Double = 0.35
) : OverloadSuggester {

    override fun suggestNext(
        sessionHistory: List<SetPerformance>,
        currentSessionWorkingSets: List<SetPerformance>,
        weightIncrementKg: Double?,
        repRange: RepRange?
    ): OverloadSuggestion? {
        // In-session lock: never escalate between working sets within the same session
        if (currentSessionWorkingSets.isNotEmpty()) {
            val locked = currentSessionWorkingSets.first()
            val targetReps = if (repRange != null) locked.targetReps.coerceIn(repRange.floor, repRange.ceiling) else locked.targetReps
            return OverloadSuggestion(
                weightKg = locked.weightKg,
                reps = targetReps,
                note = "Repeating today's weight for $targetReps reps",
                plateauStatus = PlateauStatus.REPEATING
            )
        }

        if (sessionHistory.isEmpty()) return null

        val last = sessionHistory.last()
        val oneRepMaxes = sessionHistory.map { rpeAdjustedOneRepMax(it.weightKg, it.reps, it.rpe) }
        val hitFlags = sessionHistory.map { it.reps >= it.targetReps }
        val status = classifyPlateauStatus(oneRepMaxes, hitFlags)

        // 1. Check for genuine regression / deload requirement
        if (status == PlateauStatus.REGRESSING) {
            val deloadFactor = 0.90
            val deloaded = (last.weightKg * deloadFactor).let {
                if (weightIncrementKg == null) it else roundDownToIncrement(it, weightIncrementKg)
            }
            val deloadReps = if (repRange != null) last.targetReps.coerceIn(repRange.floor, repRange.ceiling) else last.targetReps
            return OverloadSuggestion(
                weightKg = deloaded,
                reps = deloadReps,
                note = "Deload: recovery dip detected across consecutive sessions",
                plateauStatus = status
            )
        }

        // 2. Compute Exponential Moving Average of capacity to smooth out single-session noise
        var ema1RM = oneRepMaxes.first()
        for (i in 1 until oneRepMaxes.size) {
            ema1RM = (smoothingAlpha * oneRepMaxes[i]) + ((1.0 - smoothingAlpha) * ema1RM)
        }

        val last1RM = oneRepMaxes.last()
        val trendSlope = last1RM - ema1RM

        // 3. Check for Plateau status
        if (status == PlateauStatus.PLATEAUING || (sessionHistory.size >= 4 && abs(trendSlope) < maxOf(0.25, ema1RM * 0.005) && !hitFlags.last())) {
            val holdReps = if (repRange != null) last.targetReps.coerceIn(repRange.floor, repRange.ceiling) else last.targetReps
            return OverloadSuggestion(
                weightKg = last.weightKg,
                reps = holdReps,
                note = "Performance holding steady; maintain load for adaptation",
                plateauStatus = PlateauStatus.PLATEAUING
            )
        }

        // 4. Progressing: evaluate overload vector (reps vs weight vs mastery)
        val stepKg = weightIncrementKg ?: DEFAULT_WEIGHT_INCREMENT_KG

        if (repRange == null) {
            return if (last.reps >= last.targetReps) {
                OverloadSuggestion(
                    weightKg = last.weightKg + stepKg,
                    reps = last.targetReps,
                    note = "Target reps achieved, increasing load",
                    plateauStatus = status
                )
            } else {
                OverloadSuggestion(
                    weightKg = last.weightKg,
                    reps = last.reps + 1,
                    note = "Same load, aim for one more rep",
                    plateauStatus = status
                )
            }
        }

        // With repRange: Check if below ceiling
        if (last.reps < repRange.ceiling) {
            val nextReps = maxOf(last.reps + 1, repRange.floor)
            return OverloadSuggestion(
                weightKg = last.weightKg,
                reps = nextReps,
                note = "Building volume: target $nextReps reps toward ceiling (${repRange.ceiling})",
                plateauStatus = status
            )
        }

        // At or above ceiling: check RPE
        return when (escalationTierForRpe(last.rpe)) {
            EscalationTier.FULL -> {
                val isWeightedBodyweight = weightIncrementKg == null && (last.addedWeightKg ?: 0.0) > 0.0
                val isPureBodyweight = weightIncrementKg == null && !isWeightedBodyweight
                val nextWeight = if (isPureBodyweight) last.weightKg else last.weightKg + stepKg
                val nextReps = if (isPureBodyweight) repRange.ceiling + 1 else repRange.floor
                val note = if (isPureBodyweight) {
                    "Ceiling hit with reserve: push volume (+1 rep) or ready for progression upgrade"
                } else {
                    "Ceiling hit with reserve: escalating weight +$stepKg kg"
                }
                OverloadSuggestion(
                    weightKg = nextWeight,
                    reps = nextReps,
                    note = note,
                    plateauStatus = status
                )
            }
            EscalationTier.PARTIAL -> {
                if (weightIncrementKg == null) {
                    OverloadSuggestion(
                        weightKg = last.weightKg,
                        reps = repRange.ceiling,
                        note = "Ceiling hit at high effort: consolidate form before escalating",
                        plateauStatus = status
                    )
                } else {
                    val stepQuantum = if (stepKg < DEFAULT_WEIGHT_INCREMENT_KG) 1.0 else DEFAULT_WEIGHT_INCREMENT_KG
                    val halfStep = roundDownToIncrement(stepKg / 2.0, stepQuantum)
                    if (halfStep <= 0.0) {
                        OverloadSuggestion(
                            weightKg = last.weightKg,
                            reps = repRange.ceiling,
                            note = "Ceiling reached near limit: solidify at this weight",
                            plateauStatus = status
                        )
                    } else {
                        OverloadSuggestion(
                            weightKg = last.weightKg + halfStep,
                            reps = repRange.floor,
                            note = "Ceiling reached with moderate effort: small load increase",
                            plateauStatus = status
                        )
                    }
                }
            }
            EscalationTier.HOLD -> OverloadSuggestion(
                weightKg = last.weightKg,
                reps = repRange.ceiling,
                note = "Ceiling hit at high effort: consolidate form before escalating",
                plateauStatus = status
            )
        }
    }
}

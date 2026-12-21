package com.lsing.timego.domain

data class HoldPerformance(val durationSeconds: Int, val targetDurationSeconds: Int)

data class HoldSuggestion(val targetDurationSeconds: Int, val note: String, val plateauStatus: PlateauStatus)

interface HoldSuggester {
    fun suggestNext(sessionHistory: List<HoldPerformance>, currentSessionWorkingSets: List<HoldPerformance>, exerciseName: String): HoldSuggestion?
}

/** Static, hand-curated progression chain for the tiered HOLD-type calisthenics families added in
 *  the 2026-08-11 library import (Planche/Front Lever/Back Lever/Human Flag) -- not derived from
 *  muscle tags or any naming heuristic, since most of the library isn't tiered. Every HOLD
 *  exercise is CALISTHENICS (enforced by SeedExercisesTest's "every HOLD exercise is CALISTHENICS"
 *  invariant), so no separate category check is needed before consulting this map. */
private val CALISTHENICS_PROGRESSIONS: Map<String, String> = mapOf(
    "Tuck Planche Hold" to "Advanced Tuck Planche Hold",
    "Advanced Tuck Planche Hold" to "Straddle Planche Hold",
    "Straddle Planche Hold" to "Full Planche Hold",
    "Tuck Front Lever" to "Advanced Tuck Front Lever",
    "Advanced Tuck Front Lever" to "Straddle Front Lever",
    "Straddle Front Lever" to "Front Lever Hold",
    "Tuck Back Lever" to "Straddle Back Lever",
    "Straddle Back Lever" to "Back Lever Hold",
    "Human Flag Tuck" to "Human Flag Straddle",
    "Human Flag Straddle" to "Human Flag Hold",
)

private const val PROGRESSION_CEILING_RATIO = 1.5

/** Same deterministic, no-ML philosophy as [RuleBasedOverloadSuggester], applied to timed holds.
 *  [sessionHistory] is one representative (last working) hold per past session (see
 *  [sessionWorkingSetHistory]), not every raw hold. [currentSessionWorkingSets] non-empty --
 *  including the calisthenics tier-progression check below -- locks the suggestion to this
 *  session's *first* working hold's target instead of consulting [sessionHistory] at all: tier
 *  progression is a between-session decision exactly like a weight/duration increase is, per the
 *  2026-08-12 warmup-session-aware-suggester design. */
class RuleBasedHoldSuggester : HoldSuggester {
    override fun suggestNext(
        sessionHistory: List<HoldPerformance>,
        currentSessionWorkingSets: List<HoldPerformance>,
        exerciseName: String,
    ): HoldSuggestion? {
        if (currentSessionWorkingSets.isNotEmpty()) {
            val locked = currentSessionWorkingSets.first()
            val target = if (locked.durationSeconds > 0) locked.durationSeconds else locked.targetDurationSeconds
            return HoldSuggestion(
                targetDurationSeconds = target,
                note = "Repeating today's hold: ${target}s",
                plateauStatus = PlateauStatus.REPEATING,
            )
        }
        if (sessionHistory.isEmpty()) return null
        val last = sessionHistory.last()
        val durations = sessionHistory.map { it.durationSeconds.toDouble() }
        val hitFlags = sessionHistory.map { it.durationSeconds >= it.targetDurationSeconds }
        val status = classifyPlateauStatus(durations, hitFlags)

        val nextTier = CALISTHENICS_PROGRESSIONS[exerciseName]
        val clearedCeiling = last.durationSeconds >= last.targetDurationSeconds * PROGRESSION_CEILING_RATIO
        if (status != PlateauStatus.REGRESSING && clearedCeiling && nextTier != null) {
            val target = maxOf(last.durationSeconds, last.targetDurationSeconds)
            return HoldSuggestion(
                targetDurationSeconds = target,
                note = "Consistently hitting target (${target}s), try $nextTier next",
                plateauStatus = status,
            )
        }

        return when (status) {
            PlateauStatus.REGRESSING -> {
                val target = (last.targetDurationSeconds * 0.9).toInt()
                HoldSuggestion(
                    targetDurationSeconds = target,
                    note = "Deload: missed target hold twice in a row (target ${target}s)",
                    plateauStatus = status,
                )
            }
            PlateauStatus.PLATEAUING -> {
                val target = maxOf(last.durationSeconds, last.targetDurationSeconds)
                HoldSuggestion(
                    targetDurationSeconds = target,
                    note = "Plateau: hold duration has been flat, hold steady at ${target}s",
                    plateauStatus = status,
                )
            }
            PlateauStatus.PROGRESSING -> if (last.durationSeconds >= last.targetDurationSeconds) {
                val target = last.durationSeconds + 5
                HoldSuggestion(
                    targetDurationSeconds = target,
                    note = "Increase hold to ${target}s: hit ${last.durationSeconds}s last time",
                    plateauStatus = status,
                )
            } else {
                HoldSuggestion(
                    targetDurationSeconds = last.targetDurationSeconds,
                    note = "Target ${last.targetDurationSeconds}s: aim to hold longer",
                    plateauStatus = status,
                )
            }
            PlateauStatus.REPEATING -> error("classifyPlateauStatus never returns REPEATING")
        }
    }
}

const val DEFAULT_HOLD_SETS = 3
const val DEFAULT_HOLD_REST_TEXT = "1-2 min"

/** Plan line for timed-hold cards, matching the strength telemetry strip format ("3 x 60s · 1-2 min"). */
fun holdPlanLine(
    targetSeconds: Int?,
    plannedSets: Int = DEFAULT_HOLD_SETS,
    doneSets: Int = 0,
): String = when {
    doneSets >= plannedSets -> "All $plannedSets sets done"
    targetSeconds != null && targetSeconds > 0 -> "$plannedSets x ${targetSeconds}s \u00b7 $DEFAULT_HOLD_REST_TEXT"
    else -> "$plannedSets sets \u00b7 $DEFAULT_HOLD_REST_TEXT"
}

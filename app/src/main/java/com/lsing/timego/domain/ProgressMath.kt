package com.lsing.timego.domain

import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import java.time.LocalDate

/** Epley formula -- standard estimated-1RM approximation, good enough for a trend line without
 *  needing a real max-effort test every session. Returns 0 for non-positive inputs and exact weight for 1 rep. */
fun estimatedOneRepMax(weightKg: Double, reps: Int): Double = when {
    weightKg <= 0.0 || reps <= 0 -> 0.0
    reps == 1 -> weightKg
    else -> weightKg * (1 + reps / 30.0)
}

/** RPE-adjusted estimated 1RM: adds reps in reserve (10 - RPE) when RPE is 5..10 so controlled
 *  sub-maximal sets are scored fairly against all-out sets. */
fun rpeAdjustedOneRepMax(weightKg: Double, reps: Int, rpe: Int?): Double {
    if (weightKg <= 0.0 || reps <= 0) return 0.0
    val rir = if (rpe != null && rpe in 5..10) 10 - rpe else 0
    return estimatedOneRepMax(weightKg, reps + rir)
}

/** Smallest rep count in 1..[maxReps] at [weightKg] that beats [bestOneRepMaxKg], or null if none. */
fun repsToBeatOneRepMax(weightKg: Double, bestOneRepMaxKg: Double, maxReps: Int = 30): Int? {
    if (!weightKg.isFinite() || !bestOneRepMaxKg.isFinite() || weightKg <= 0.0 || bestOneRepMaxKg <= 0.0) return null
    return (1..maxReps).firstOrNull { r -> estimatedOneRepMax(weightKg, r) > bestOneRepMaxKg + 0.05 }
}

data class SessionPr(val weightKg: Double, val reps: Int, val estimatedOneRepMaxKg: Double)

/** Best completed working set from [currentSessionSets] that beats [previousBestOneRepMaxKg], or
 *  null when no set has been logged yet, no prior best exists, or no logged set beats it. */
fun loggedSessionPr(
    currentSessionSets: List<SetLog>,
    previousBestOneRepMaxKg: Double?,
): SessionPr? {
    if (previousBestOneRepMaxKg == null || !previousBestOneRepMaxKg.isFinite() || previousBestOneRepMaxKg <= 0.0) return null
    return currentSessionSets
        .asSequence()
        .filter { !it.isWarmup && it.weightKg > 0.0 && it.reps in 1..15 }
        .map { set -> SessionPr(set.weightKg, set.reps, estimatedOneRepMax(set.weightKg, set.reps)) }
        .filter { it.estimatedOneRepMaxKg > previousBestOneRepMaxKg + 0.05 }
        .maxByOrNull { it.estimatedOneRepMaxKg }
}

/** Best estimated 1RM among [history] (one exercise's sets) logged in the [windowDays] before
 *  [beforeEpochMillis], or null if none qualify. Excludes the set being evaluated by construction
 *  (strictly earlier), so a PR set is measured against what it beat instead of pinning at 100%.
 *  Skips warm-ups, zero-weight sentinels (holds, cardio, bodyweight-only) and reps above 12, where
 *  Epley drifts. */
fun referenceOneRepMax(history: List<SetLog>, beforeEpochMillis: Long, windowDays: Int = 90): Double? {
    val since = beforeEpochMillis - windowDays * 86_400_000L
    return history
        .filter { !it.isWarmup && it.weightKg > 0.0 && it.reps in 1..12 && it.loggedAtEpochMillis in since until beforeEpochMillis }
        .maxOfOrNull { estimatedOneRepMax(it.weightKg, it.reps) }
}

/** Drives the Progress screen's Muscle Distribution + stat-tile timeframe selector. LIFETIME was
 *  removed (2026-08-26) along with the bar/radar Muscle Balance charts it was mainly useful for;
 *  re-add it here (and the `earliestSessionDate ?: today` fallback) if that migrates back. */
enum class ProgressTimeframe {
    WEEK, MONTH, YEAR;

    fun sinceDate(today: LocalDate): LocalDate = when (this) {
        WEEK -> today.minusDays(6)
        MONTH -> today.minusDays(29)
        YEAR -> today.minusDays(364)
    }
}

fun strengthCurve(history: List<SetLog>, sessionDateById: Map<Long, LocalDate>): List<Pair<LocalDate, Double>> =
    history.mapNotNull { log ->
        sessionDateById[log.sessionId]?.let { date -> date to estimatedOneRepMax(log.weightKg, log.reps) }
    }.sortedBy { it.first }

/** Feeds HeatmapGrid's `ratios` param directly -- each day's total volume (weight * reps summed
 *  across sets) normalized against the single highest-volume day in the data, so the heatmap
 *  reads as relative training load rather than a plain yes/no consistency mark. */
fun workoutVolumeRatios(sessions: List<WorkoutSession>, sets: List<SetLog>): Map<LocalDate, Float> {
    val sessionDateById = sessions.associate { it.id to it.date }
    val volumeByDate = sets.mapNotNull { set -> sessionDateById[set.sessionId]?.let { date -> date to set.weightKg * set.reps } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, volumes) -> volumes.sum() }
    val maxVolume = volumeByDate.values.maxOrNull() ?: return emptyMap()
    if (maxVolume <= 0.0) return emptyMap()
    return volumeByDate.mapValues { (_, volume) -> (volume / maxVolume).toFloat().coerceIn(0f, 1f) }
}

enum class PrType { BEST_SET, LONGEST_HOLD }

/** [secondaryValue] carries reps alongside [value]'s weight for a BEST_SET record (null for
 *  LONGEST_HOLD, which is single-valued) -- a "best set" is inherently a weight+reps pair, not a
 *  single number, so both travel together rather than being reported as separate records.
 *  [addedWeightKg] carries the winning set's added-weight-only k for CALISTHENICS exercises (null
 *  otherwise), display-only -- see [SetLog.addedWeightKg]. */
data class PersonalRecord(
    val exerciseId: Long,
    val type: PrType,
    val value: Double,
    val secondaryValue: Double? = null,
    val achievedOn: LocalDate,
    val addedWeightKg: Double? = null,
)

/** Computed fresh from full history each time (not incrementally tracked) -- simpler and correct
 *  by construction; history sizes here are small enough (one person's own lifts) that this is
 *  cheap even called on every Progress screen load. Grouped per exercise -- a global "heaviest
 *  weight across everything" would mix e.g. a squat and a bicep curl together, which is
 *  meaningless. CARDIO/WARMUP sets are excluded entirely via the loggingType check: their
 *  weightKg/reps are 0.0/0 sentinels (see SetLog), not real values worth ranking. HOLD exercises
 *  get their own LONGEST_HOLD record computed separately, since weightKg/reps are sentinels for
 *  them too but holdSeconds is real.
 *
 *  BEST_SET replaces the earlier three-way HEAVIEST_WEIGHT/MOST_REPS/BEST_VOLUME split -- those
 *  independently-maximized numbers usually didn't come from the same set at all (a heavy triple
 *  and a light-weight high-rep set could both "win" separately), which didn't answer "what's the
 *  best I've actually done." One set wins by estimated 1RM (already the app's standard strength
 *  metric, used for the strength curve too), and both its weight and reps are reported together. */
fun personalRecords(
    history: List<SetLog>,
    sessionDateById: Map<Long, LocalDate>,
    exercisesById: Map<Long, Exercise>,
): List<PersonalRecord> {
    val weightRepsRecords = history
        .filter { log -> !log.isWarmup && exercisesById[log.exerciseId]?.loggingType == LoggingType.WEIGHT_REPS.name }
        .groupBy { it.exerciseId }
        .mapNotNull { (exerciseId, sets) ->
            val bestSet = sets.maxBy { estimatedOneRepMax(it.weightKg, it.reps) }
            sessionDateById[bestSet.sessionId]?.let {
                PersonalRecord(exerciseId, PrType.BEST_SET, bestSet.weightKg, bestSet.reps.toDouble(), it, bestSet.addedWeightKg)
            }
        }
    val holdRecords = history
        .filter { log -> !log.isWarmup && exercisesById[log.exerciseId]?.loggingType == LoggingType.HOLD.name && isCleanSet(log) }
        .groupBy { it.exerciseId }
        .flatMap { (exerciseId, sets) ->
            val longest = sets.maxBy { it.holdSeconds ?: 0 }
            listOfNotNull(
                sessionDateById[longest.sessionId]?.let { PersonalRecord(exerciseId, PrType.LONGEST_HOLD, (longest.holdSeconds ?: 0).toDouble(), achievedOn = it) },
            )
        }
    return weightRepsRecords + holdRecords
}

/** Best estimated-1RM per date among sets logged for any STRENGTH/CALISTHENICS exercise tagged
 *  with [muscleGroup] -- an aggregate view across e.g. every QUADS exercise, not just one.
 *  CARDIO/WARMUP exercises are excluded even if tagged with the group (e.g. Cycling is tagged
 *  QUADS for the muscle-nudge feature) since their weightKg/reps are 0.0/0 sentinels, not real
 *  values -- including them would corrupt the curve with fake near-zero 1RM points. */
fun muscleGroupStrengthCurve(
    history: List<SetLog>,
    exercisesById: Map<Long, Exercise>,
    sessionDateById: Map<Long, LocalDate>,
    muscleGroup: String,
): List<Pair<LocalDate, Double>> {
    val bestByDate = mutableMapOf<LocalDate, Double>()
    for (log in history) {
        val exercise = exercisesById[log.exerciseId] ?: continue
        if (exercise.loggingType != LoggingType.WEIGHT_REPS.name) continue
        if (muscleGroup !in exercise.muscleGroups) continue
        if (log.isWarmup) continue
        val date = sessionDateById[log.sessionId] ?: continue
        val oneRepMax = estimatedOneRepMax(log.weightKg, log.reps)
        val current = bestByDate[date]
        if (current == null || oneRepMax > current) bestByDate[date] = oneRepMax
    }
    return bestByDate.entries.sortedBy { it.key }.map { it.key to it.value }
}

/** One chart series: a point per training day, plus what the values mean. */
data class ProgressCurve(val points: List<Pair<LocalDate, Double>>, val unit: String)

/**
 * The progress curve for one exercise: one point per day (that day's best working set; warm-ups excluded), in the
 * metric that means something for the exercise type:
 * - holds: longest hold, in seconds;
 * - calisthenics: most reps in a set; but once the exercise has been done with added weight, the estimated 1RM of
 *   the added load only ("kg added", 0 on a session without any). The stored weight is bodyweight plus the added
 *   load, so an estimate from it would just echo bodyweight;
 * - everything else: estimated one-rep max in kg.
 */
fun exerciseProgressCurve(
    exercise: Exercise,
    history: List<SetLog>,
    sessionDateById: Map<Long, LocalDate>,
): ProgressCurve {
    val isHold = exercise.loggingType == LoggingType.HOLD.name
    val isCalisthenics = exercise.category == ExerciseCategory.CALISTHENICS.name
    val isWeighted = isCalisthenics && history.any { !it.isWarmup && (it.addedWeightKg ?: 0.0) > 0.0 }
    val unit = when {
        isHold -> "s"
        isWeighted -> "kg added"
        isCalisthenics -> "reps"
        else -> "kg"
    }
    val bestByDate = mutableMapOf<LocalDate, Double>()
    for (log in history) {
        if (log.isWarmup) continue
        // An assisted hold is easier than the real thing, so it stays off the main curve (see assistedHoldBests).
        if (isHold && !isCleanSet(log)) continue
        val date = sessionDateById[log.sessionId] ?: continue
        val value = when {
            isHold -> log.holdSeconds?.toDouble()
            isWeighted -> if (log.reps > 0) {
                val added = log.addedWeightKg ?: 0.0
                val bw = (log.weightKg - added).coerceAtLeast(0.0)
                if (bw > 0.0) (estimatedOneRepMax(log.weightKg, log.reps) - bw).coerceAtLeast(0.0)
                else estimatedOneRepMax(added, log.reps)
            } else null
            isCalisthenics -> log.reps.takeIf { it > 0 }?.toDouble()
            else -> estimatedOneRepMax(log.weightKg, log.reps).takeIf { log.reps > 0 }
        } ?: continue
        val current = bestByDate[date]
        if (current == null || value > current) bestByDate[date] = value
    }
    return ProgressCurve(bestByDate.entries.sortedBy { it.key }.map { it.key to it.value }, unit)
}

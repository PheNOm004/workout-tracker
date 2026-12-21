package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.data.WorkoutSession
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ln
import kotlin.math.pow

const val MAX_NEGLECTED_RECOMMENDATIONS = 3

private const val RECENCY_HALF_LIFE_DAYS = 42.0
private const val CO_OCCURRENCE_SMOOTHING_BETA = 3.0
private const val CO_OCCURRENCE_NORM_FLOOR = 0.25
private const val FRESHNESS_RECOVERY_DAYS = 2L
private const val DIVERSITY_MAX_PER_GROUP = 2

private const val WEIGHT_CONTEXT_ALIGNMENT = 0.45
private const val WEIGHT_CONTEXT_CO_OCCURRENCE = 0.35
private const val WEIGHT_CONTEXT_RECENCY = 0.20

private const val WEIGHT_BLANK_RECENCY = 0.60
private const val WEIGHT_BLANK_FRESHNESS = 0.40

enum class QuickAddReasonKind {
    PAIRS_WITH,
    FITS_FOCUS,
    READY_FRESH,
    LAST_DONE,
}

data class QuickAddCandidate(
    val exercise: Exercise,
    val familyKey: String,
    val displayName: String,
    val score: Double,
    val rawRecency: Double,
    val normalizedRecency: Double,
    val coOccurrence: Double,
    val alignment: Double,
    val reasonKind: QuickAddReasonKind,
    val pairedWithExerciseName: String? = null,
    val lastDoneDate: LocalDate? = null,
)

private enum class AnatomicalRegion {
    CHEST,
    BACK,
    SHOULDERS,
    ARMS,
    LEGS,
    CORE,
}

private fun regionOfMuscle(group: String, hasBackMuscles: Boolean = false): AnatomicalRegion? = when (group) {
    MuscleGroup.CHEST.name -> AnatomicalRegion.CHEST
    MuscleGroup.LATS.name,
    MuscleGroup.UPPER_BACK.name,
    MuscleGroup.LOWER_BACK.name,
    MuscleGroup.TRAPS.name -> AnatomicalRegion.BACK
    MuscleGroup.REAR_DELTS.name -> if (hasBackMuscles) AnatomicalRegion.BACK else AnatomicalRegion.SHOULDERS
    MuscleGroup.FRONT_DELTS.name,
    MuscleGroup.SIDE_DELTS.name -> AnatomicalRegion.SHOULDERS
    MuscleGroup.BICEPS.name,
    MuscleGroup.TRICEPS.name,
    MuscleGroup.FOREARMS.name -> AnatomicalRegion.ARMS
    MuscleGroup.QUADS.name,
    MuscleGroup.HAMSTRINGS.name,
    MuscleGroup.GLUTES.name,
    MuscleGroup.ADDUCTORS.name,
    MuscleGroup.CALVES.name -> AnatomicalRegion.LEGS
    MuscleGroup.ABS.name,
    MuscleGroup.OBLIQUES.name -> AnatomicalRegion.CORE
    else -> null
}

private fun effectivePrimaryMuscles(exercise: Exercise): Set<String> =
    primaryMuscleGroups(exercise).ifEmpty { exercise.muscleGroups.toSet() }

private fun dominantPrimaryMuscle(exercise: Exercise): String {
    val primary = effectivePrimaryMuscles(exercise)
    if (primary.isEmpty()) return "OTHER"
    return primary.maxWithOrNull(
        compareBy<String> { exercise.muscleWeights[it] ?: 100 }
            .thenByDescending { -exercise.muscleGroups.indexOf(it).let { idx -> if (idx < 0) Int.MAX_VALUE else idx } },
    ) ?: primary.first()
}

private fun familyKeyOf(exercise: Exercise, variantIndex: VariantIndex): String =
    variantIndex.infoOf(exercise)?.familyKey ?: "id:${exercise.id}"

internal fun recencyWeightedSessionScore(
    sessionIds: Set<Long>,
    pastSessionsById: Map<Long, WorkoutSession>,
    today: LocalDate,
): Double {
    var total = 0.0
    for (sid in sessionIds) {
        val date = pastSessionsById[sid]?.date ?: continue
        val daysAgo = ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L).toDouble()
        total += 2.0.pow(-daysAgo / RECENCY_HALF_LIFE_DAYS)
    }
    return total
}

private fun pickFamiliarFamilyRepresentative(
    members: List<Exercise>,
    preferredId: Long?,
    sessionsByExercise: Map<Long, Set<Long>>,
    pastSessionsById: Map<Long, WorkoutSession>,
    today: LocalDate,
): Exercise = members.firstOrNull { it.id == preferredId }
    ?: members.maxWith(
        compareBy<Exercise> { recencyWeightedSessionScore(sessionsByExercise[it.id].orEmpty(), pastSessionsById, today) }
            .thenByDescending { it.name }
            .thenByDescending { it.id },
    )

data class NeglectedExerciseRecommendation(
    val muscleGroup: String,
    val daysSince: Int?,
    val exercise: Exercise,
    val familyKey: String,
    val displayName: String,
    val rawRecency: Double,
    val isFamiliar: Boolean,
    val lastDoneDate: LocalDate?,
)

/**
 * Ranks up to [limit] contextual Quick Add candidates using Alternative B:
 * - Excludes exercises already in the active session or Favorites (and their variant families).
 * - Collapses equipment variants via [variantIndex], picking [lastUsedVariants] or the most
 *   recently-frequent member.
 * - Requires at least 1 past non-warmup completed session (familiarity bar).
 * - In-context mode: 0.45 * A(f) + 0.35 * C(f) + 0.20 * R(f).
 * - Blank-session mode: 0.60 * R(f) + 0.40 * A(f) (muscle freshness >= 48h).
 * - Cardio/warmup-only session: scopes candidates to CARDIO/WARMUP ranked by R(f).
 */
fun rankQuickAddCandidates(
    allExercises: List<Exercise>,
    setLogs: List<SetLog>,
    sessions: List<WorkoutSession>,
    variantIndex: VariantIndex,
    lastUsedVariants: Map<String, Long>,
    sessionExerciseIds: Set<Long>,
    favoriteExerciseIds: Set<Long>,
    lastWorkedDatesByMuscleGroup: Map<String, LocalDate>,
    today: LocalDate,
    activeSessionId: Long? = null,
    limit: Int = 6,
): List<QuickAddCandidate> {
    if (limit <= 0 || allExercises.isEmpty()) return emptyList()

    val exercisesById = allExercises.associateBy { it.id }
    val sessionExercises = sessionExerciseIds.mapNotNull { exercisesById[it] }

    val cardioWarmupCategories = setOf(ExerciseCategory.CARDIO.name, ExerciseCategory.WARMUP.name)
    val strengthCategories = setOf(ExerciseCategory.STRENGTH.name, ExerciseCategory.CALISTHENICS.name)
    val cardioWarmupOnly = sessionExercises.isNotEmpty() && sessionExercises.all { it.category in cardioWarmupCategories }
    val eligibleCategories = if (cardioWarmupOnly) cardioWarmupCategories else strengthCategories

    val excludedIds = sessionExerciseIds + favoriteExerciseIds
    val excludedFamilies = excludedIds.mapNotNull { exercisesById[it] }.mapTo(mutableSetOf()) { familyKeyOf(it, variantIndex) }

    val pastSessionsById = sessions
        .asSequence()
        .filter { it.endEpochMillis != null && it.id != activeSessionId }
        .associateBy { it.id }
    if (pastSessionsById.isEmpty()) return emptyList()

    val familyByExerciseId = allExercises.associate { it.id to familyKeyOf(it, variantIndex) }

    // Collect distinct past sessions per family and per exercise (for fallback representative selection).
    val sessionsByFamily = mutableMapOf<String, MutableSet<Long>>()
    val sessionsByExercise = mutableMapOf<Long, MutableSet<Long>>()
    val familiesBySession = mutableMapOf<Long, MutableSet<String>>()

    for (log in setLogs) {
        if (log.sessionId !in pastSessionsById) continue
        val exercise = exercisesById[log.exerciseId] ?: continue
        if (exercise.category !in eligibleCategories) continue
        if (!cardioWarmupOnly && log.isWarmup) continue
        val familyKey = familyByExerciseId[exercise.id] ?: continue
        sessionsByFamily.getOrPut(familyKey) { mutableSetOf() }.add(log.sessionId)
        sessionsByExercise.getOrPut(exercise.id) { mutableSetOf() }.add(log.sessionId)
        familiesBySession.getOrPut(log.sessionId) { mutableSetOf() }.add(familyKey)
    }

    // Group eligible non-excluded exercises into families that pass the familiarity bar.
    val eligibleByFamily = allExercises
        .asSequence()
        .filter { it.category in eligibleCategories }
        .groupBy { familyByExerciseId.getValue(it.id) }
        .filterKeys { it !in excludedFamilies && !sessionsByFamily[it].isNullOrEmpty() }

    if (eligibleByFamily.isEmpty()) return emptyList()

    data class FamilyPrep(
        val familyKey: String,
        val rep: Exercise,
        val displayName: String,
        val sessionIds: Set<Long>,
        val rawRecency: Double,
        val lastDoneDate: LocalDate?,
    )

    val preps = eligibleByFamily.map { (familyKey, members) ->
        val rep = pickFamiliarFamilyRepresentative(
            members = members,
            preferredId = lastUsedVariants[familyKey],
            sessionsByExercise = sessionsByExercise,
            pastSessionsById = pastSessionsById,
            today = today,
        )
        val fSessions = sessionsByFamily.getValue(familyKey)
        val lastDone = fSessions.mapNotNull { pastSessionsById[it]?.date }.maxOrNull()
        FamilyPrep(
            familyKey = familyKey,
            rep = rep,
            displayName = variantIndex.displayName(rep),
            sessionIds = fSessions,
            rawRecency = recencyWeightedSessionScore(fSessions, pastSessionsById, today),
            lastDoneDate = lastDone,
        )
    }

    val maxRawRecency = preps.maxOf { it.rawRecency }
    val recencyDenom = ln(1.0 + maxRawRecency)

    val todayFamilies = sessionExercises.mapTo(mutableSetOf()) { familyKeyOf(it, variantIndex) }
    val inContext = todayFamilies.isNotEmpty() && !cardioWarmupOnly

    // Co-occurrence precomputation for in-context mode.
    val todayFamilyDisplayNames = sessionExercises.associate {
        familyKeyOf(it, variantIndex) to variantIndex.displayName(it)
    }
    val sessionsContainingToday = if (inContext) {
        familiesBySession.entries.asSequence()
            .filter { (_, fams) -> fams.any { it in todayFamilies } }
            .map { it.key }
            .toSet()
    } else {
        emptySet()
    }
    val pairBase = sessionsContainingToday.size

    val rawCoByFamily = mutableMapOf<String, Double>()
    val coCountByFamily = mutableMapOf<String, Int>()
    val bestPairNameByFamily = mutableMapOf<String, String?>()

    if (inContext) {
        for (prep in preps) {
            var coSessions = 0
            val pairCounts = mutableMapOf<String, Int>()
            for (sid in prep.sessionIds) {
                if (sid !in sessionsContainingToday) continue
                coSessions++
                val sessionFams = familiesBySession[sid].orEmpty()
                for (tf in todayFamilies) {
                    if (tf in sessionFams) {
                        pairCounts[tf] = (pairCounts[tf] ?: 0) + 1
                    }
                }
            }
            coCountByFamily[prep.familyKey] = coSessions
            rawCoByFamily[prep.familyKey] = coSessions.toDouble() / (pairBase.toDouble() + CO_OCCURRENCE_SMOOTHING_BETA)
            val bestPartnerFamily = pairCounts.entries
                .maxWithOrNull(
                    compareBy<Map.Entry<String, Int>> { it.value }
                        .thenByDescending { todayFamilyDisplayNames[it.key] ?: "" },
                )?.key
            bestPairNameByFamily[prep.familyKey] = bestPartnerFamily?.let { todayFamilyDisplayNames[it] }
        }
    }
    val maxRawCo = rawCoByFamily.values.maxOrNull() ?: 0.0
    val coNormDenom = maxOf(CO_OCCURRENCE_NORM_FLOOR, maxRawCo)

    // Muscle focus precomputation for in-context mode.
    val todayPrimaryMuscles = if (inContext) {
        sessionExercises.flatMapTo(mutableSetOf()) { effectivePrimaryMuscles(it) }
    } else {
        emptySet()
    }
    val todayHasBack = todayPrimaryMuscles.any {
        it == MuscleGroup.LATS.name || it == MuscleGroup.UPPER_BACK.name ||
            it == MuscleGroup.LOWER_BACK.name || it == MuscleGroup.TRAPS.name
    }
    val todayRegions = todayPrimaryMuscles.mapNotNullTo(mutableSetOf()) { regionOfMuscle(it, todayHasBack) }

    val scored = preps.map { prep ->
        val r = if (recencyDenom > 0.0) ln(1.0 + prep.rawRecency) / recencyDenom else 0.0
        val c = if (inContext) ((rawCoByFamily[prep.familyKey] ?: 0.0) / coNormDenom).coerceIn(0.0, 1.0) else 0.0

        val a = when {
            cardioWarmupOnly -> 0.0
            inContext -> {
                val candMuscles = effectivePrimaryMuscles(prep.rep)
                val candRegion = candMuscles.firstNotNullOfOrNull { regionOfMuscle(it, todayHasBack) }
                when {
                    candMuscles.any { it in todayPrimaryMuscles } -> 1.0
                    candRegion != null && candRegion in todayRegions -> 0.65
                    candRegion == AnatomicalRegion.CORE -> 0.40
                    else -> 0.0
                }
            }
            else -> {
                val candMuscles = effectivePrimaryMuscles(prep.rep)
                val allRecovered = candMuscles.all { muscle ->
                    val lastWorked = lastWorkedDatesByMuscleGroup[muscle]
                    lastWorked == null || ChronoUnit.DAYS.between(lastWorked, today) >= FRESHNESS_RECOVERY_DAYS
                }
                if (allRecovered) 1.0 else 0.2
            }
        }

        val score = when {
            cardioWarmupOnly -> r
            inContext -> WEIGHT_CONTEXT_ALIGNMENT * a + WEIGHT_CONTEXT_CO_OCCURRENCE * c + WEIGHT_CONTEXT_RECENCY * r
            else -> WEIGHT_BLANK_RECENCY * r + WEIGHT_BLANK_FRESHNESS * a
        }

        val pairedName = bestPairNameByFamily[prep.familyKey]
        val hasCoOccurrence = (coCountByFamily[prep.familyKey] ?: 0) > 0 && pairedName != null
        val reasonKind = when {
            cardioWarmupOnly -> QuickAddReasonKind.LAST_DONE
            inContext -> {
                val aContrib = WEIGHT_CONTEXT_ALIGNMENT * a
                val cContrib = WEIGHT_CONTEXT_CO_OCCURRENCE * c
                val rContrib = WEIGHT_CONTEXT_RECENCY * r
                when {
                    hasCoOccurrence && cContrib >= aContrib && cContrib >= rContrib -> QuickAddReasonKind.PAIRS_WITH
                    a > 0.0 && aContrib >= rContrib -> QuickAddReasonKind.FITS_FOCUS
                    else -> QuickAddReasonKind.LAST_DONE
                }
            }
            else -> {
                val rContrib = WEIGHT_BLANK_RECENCY * r
                val aContrib = WEIGHT_BLANK_FRESHNESS * a
                if (a >= 1.0 && aContrib > rContrib) QuickAddReasonKind.READY_FRESH else QuickAddReasonKind.LAST_DONE
            }
        }

        QuickAddCandidate(
            exercise = prep.rep,
            familyKey = prep.familyKey,
            displayName = prep.displayName,
            score = score,
            rawRecency = prep.rawRecency,
            normalizedRecency = r,
            coOccurrence = c,
            alignment = a,
            reasonKind = reasonKind,
            pairedWithExerciseName = pairedName,
            lastDoneDate = prep.lastDoneDate,
        )
    }.sortedWith(
        compareByDescending<QuickAddCandidate> { it.score }
            .thenByDescending { it.rawRecency }
            .thenBy { it.displayName },
    )

    // Diversity cap: at most DIVERSITY_MAX_PER_GROUP per primary muscle group when >= limit
    // candidates span multiple groups; backfill in rank order if fewer than limit remain.
    val selected = mutableListOf<QuickAddCandidate>()
    val skipped = mutableListOf<QuickAddCandidate>()
    val countByPrimaryGroup = mutableMapOf<String, Int>()

    for (candidate in scored) {
        if (selected.size >= limit) break
        val group = dominantPrimaryMuscle(candidate.exercise)
        val count = countByPrimaryGroup[group] ?: 0
        if (count < DIVERSITY_MAX_PER_GROUP) {
            selected.add(candidate)
            countByPrimaryGroup[group] = count + 1
        } else {
            skipped.add(candidate)
        }
    }
    if (selected.size < limit) {
        for (candidate in skipped) {
            if (selected.size >= limit) break
            selected.add(candidate)
        }
    }
    return selected
}

/** Concise relative day label for Quick Add reasons ("today", "yesterday", "4 days ago", "2 weeks ago"). */
fun formatRelativeDaysAgo(date: LocalDate?, today: LocalDate): String {
    if (date == null) return "recently"
    val days = ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)
    return when {
        days == 0L -> "today"
        days == 1L -> "yesterday"
        days < 14L -> "$days days ago"
        days < 60L -> {
            val weeks = days / 7L
            if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
        }
        else -> {
            val months = (days / 30L).coerceAtLeast(2L)
            "$months months ago"
        }
    }
}

/** Picks one recommended exercise for each of the top [limit] neglected muscle groups
 *  (already ordered by [muscleTrainingRhythms] / [rankUntrainedMuscleGroups]).
 *  Prefers the exercise family the user knows best via [recencyWeightedSessionScore]; falls back
 *  to [suggestedExerciseFor] over the highest-weight seed-catalogue primary movers when the user
 *  has never trained any eligible exercise for that group. */
fun recommendNeglectedMuscleExercises(
    neglectedMuscles: List<MuscleTrainingRhythm>,
    allExercises: List<Exercise>,
    setLogs: List<SetLog>,
    sessions: List<WorkoutSession>,
    variantIndex: VariantIndex,
    lastUsedVariants: Map<String, Long>,
    sessionExerciseIds: Set<Long>,
    favoriteExerciseIds: Set<Long>,
    today: LocalDate,
    activeSessionId: Long? = null,
    trainingLean: TrainingLean = TrainingLean.BALANCED,
    limit: Int = MAX_NEGLECTED_RECOMMENDATIONS,
): List<NeglectedExerciseRecommendation> {
    if (limit <= 0 || neglectedMuscles.isEmpty() || allExercises.isEmpty()) return emptyList()

    val strengthCategories = setOf(ExerciseCategory.STRENGTH.name, ExerciseCategory.CALISTHENICS.name)
    val exercisesById = allExercises.associateBy { it.id }
    val familyByExerciseId = allExercises.associate { it.id to familyKeyOf(it, variantIndex) }

    val excludedIds = sessionExerciseIds + favoriteExerciseIds
    val excludedFamilies = excludedIds
        .mapNotNull { exercisesById[it] }
        .mapTo(mutableSetOf()) { familyByExerciseId.getValue(it.id) }

    val pastSessionsById = sessions
        .asSequence()
        .filter { it.endEpochMillis != null && it.id != activeSessionId }
        .associateBy { it.id }

    val sessionsByFamily = mutableMapOf<String, MutableSet<Long>>()
    val sessionsByExercise = mutableMapOf<Long, MutableSet<Long>>()
    for (log in setLogs) {
        if (log.sessionId !in pastSessionsById || log.isWarmup) continue
        val exercise = exercisesById[log.exerciseId] ?: continue
        if (exercise.category !in strengthCategories) continue
        val familyKey = familyByExerciseId[exercise.id] ?: continue
        sessionsByFamily.getOrPut(familyKey) { mutableSetOf() }.add(log.sessionId)
        sessionsByExercise.getOrPut(exercise.id) { mutableSetOf() }.add(log.sessionId)
    }

    val usedFamilies = mutableSetOf<String>()
    val recommendations = mutableListOf<NeglectedExerciseRecommendation>()

    for (rhythm in neglectedMuscles.take(limit)) {
        val group = rhythm.muscleGroup
        val eligibleByFamily = allExercises
            .asSequence()
            .filter { ex ->
                ex.category in strengthCategories &&
                    group in primaryMuscleGroups(ex) &&
                    familyByExerciseId.getValue(ex.id).let { it !in excludedFamilies && it !in usedFamilies }
            }
            .groupBy { familyByExerciseId.getValue(it.id) }

        if (eligibleByFamily.isEmpty()) continue

        val familiarFamilies = eligibleByFamily.filterKeys { !sessionsByFamily[it].isNullOrEmpty() }
        if (familiarFamilies.isNotEmpty()) {
            val best = familiarFamilies.entries
                .map { (familyKey, members) ->
                    val fSessions = sessionsByFamily.getValue(familyKey)
                    val rep = pickFamiliarFamilyRepresentative(
                        members = members,
                        preferredId = lastUsedVariants[familyKey],
                        sessionsByExercise = sessionsByExercise,
                        pastSessionsById = pastSessionsById,
                        today = today,
                    )
                    NeglectedExerciseRecommendation(
                        muscleGroup = group,
                        daysSince = rhythm.daysSince,
                        exercise = rep,
                        familyKey = familyKey,
                        displayName = variantIndex.displayName(rep),
                        rawRecency = recencyWeightedSessionScore(fSessions, pastSessionsById, today),
                        isFamiliar = true,
                        lastDoneDate = fSessions.mapNotNull { pastSessionsById[it]?.date }.maxOrNull(),
                    )
                }
                .maxWith(
                    compareBy<NeglectedExerciseRecommendation> { it.rawRecency }
                        .thenByDescending { it.displayName }
                        .thenByDescending { it.familyKey },
                )
            usedFamilies.add(best.familyKey)
            recommendations.add(best)
        } else {
            val familyReps = eligibleByFamily.map { (familyKey, members) ->
                val preferredId = lastUsedVariants[familyKey]
                members.firstOrNull { it.id == preferredId }
                    ?: members.maxWith(
                        compareBy<Exercise> { variantIndex.infoOf(it)?.primaryKey == it.catalogueKey }
                            .thenBy { !it.isCustom }
                            .thenBy { it.muscleWeights[group] ?: 100 }
                            .thenByDescending { it.name }
                            .thenByDescending { it.id },
                    )
            }
            val seedPreferred = familyReps.filterNot { it.isCustom }.ifEmpty { familyReps }
            val maxWeight = seedPreferred.maxOf { it.muscleWeights[group] ?: 100 }
            val topWeighted = seedPreferred.filter { (it.muscleWeights[group] ?: 100) == maxWeight }
            val chosen = suggestedExerciseFor(
                targetGroups = setOf(group),
                exercises = topWeighted,
                lean = trainingLean,
                usageCounts = emptyMap(),
            ) ?: continue
            val chosenFamily = familyByExerciseId.getValue(chosen.id)
            usedFamilies.add(chosenFamily)
            recommendations.add(
                NeglectedExerciseRecommendation(
                    muscleGroup = group,
                    daysSince = rhythm.daysSince,
                    exercise = chosen,
                    familyKey = chosenFamily,
                    displayName = variantIndex.displayName(chosen),
                    rawRecency = 0.0,
                    isFamiliar = false,
                    lastDoneDate = null,
                ),
            )
        }
    }

    return recommendations
}

/** Short truthful reason line derived from [candidate]'s strongest ranking signal. */
fun formatQuickAddReason(
    candidate: QuickAddCandidate,
    sessionFocusLabel: String?,
    today: LocalDate,
): String = when (candidate.reasonKind) {
    QuickAddReasonKind.PAIRS_WITH -> {
        val partner = candidate.pairedWithExerciseName
        if (!partner.isNullOrBlank()) "Pairs with $partner" else "Last done ${formatRelativeDaysAgo(candidate.lastDoneDate, today)}"
    }
    QuickAddReasonKind.FITS_FOCUS -> {
        if (!sessionFocusLabel.isNullOrBlank()) "Fits $sessionFocusLabel" else "Fits today's focus"
    }
    QuickAddReasonKind.READY_FRESH -> "Muscles fresh"
    QuickAddReasonKind.LAST_DONE -> "Last done ${formatRelativeDaysAgo(candidate.lastDoneDate, today)}"
}

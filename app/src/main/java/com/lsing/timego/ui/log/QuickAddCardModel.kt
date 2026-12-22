package com.lsing.timego.ui.log

import androidx.compose.runtime.Immutable
import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.LoggingType
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.Prescription
import com.lsing.timego.data.Routine
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.TrainingLean
import com.lsing.timego.data.WorkoutSession
import com.lsing.timego.domain.HoldSuggestion
import com.lsing.timego.domain.MAX_NEGLECTED_RECOMMENDATIONS
import com.lsing.timego.domain.MuscleTrainingRhythm
import com.lsing.timego.domain.OverloadSuggestion
import com.lsing.timego.domain.QuickAddCandidate
import com.lsing.timego.domain.VariantIndex
import com.lsing.timego.domain.formatCalisthenicsWeight
import com.lsing.timego.domain.formatQuickAddReason
import com.lsing.timego.domain.lastMeaningfullyTrainedDatesByMuscleGroup
import com.lsing.timego.domain.lastWorkedDatesByMuscleGroup
import com.lsing.timego.domain.muscleTrainingRhythms
import com.lsing.timego.domain.prescribeStandalone
import com.lsing.timego.domain.prescriptionLabel
import com.lsing.timego.domain.primaryMuscleGroups
import com.lsing.timego.domain.rankQuickAddCandidates
import com.lsing.timego.domain.recommendNeglectedMuscleExercises
import com.lsing.timego.domain.targetAddedKg
import com.lsing.timego.domain.untrainedMuscleGroups
import com.lsing.timego.profile.TrainingProfile
import com.lsing.timego.ui.common.exerciseDisplayRegion
import com.lsing.timego.ui.common.formatEnumLabel
import com.lsing.timego.ui.common.sessionDayLabel
import com.lsing.timego.ui.common.sessionDisplayRegion
import java.time.LocalDate

private const val QUICK_ADD_PRIMARY_MUSCLE_THRESHOLD = 70

@Immutable
data class QuickAddCardModel(
    val exercise: Exercise,
    val displayName: String,
    val regionLabel: String,
    val primaryMuscleLabel: String?,
    val lastTimeText: String?,
    val targetText: String?,
    val targetIsCoach: Boolean,
    val reasonText: String,
    val pillMetaText: String? = null,
)

@Immutable
data class QuickAddUiState(
    val contextEyebrow: String = "",
    val cards: List<QuickAddCardModel> = emptyList(),
    val neglectedCards: List<QuickAddCardModel> = emptyList(),
)

internal fun selectMostNeglectedMuscles(
    setLogs: List<SetLog>,
    exercisesById: Map<Long, Exercise>,
    sessionDateById: Map<Long, LocalDate>,
    today: LocalDate,
    lastWorkedByGroup: Map<String, LocalDate> = lastMeaningfullyTrainedDatesByMuscleGroup(setLogs, exercisesById, sessionDateById),
    limit: Int = MAX_NEGLECTED_RECOMMENDATIONS,
): List<MuscleTrainingRhythm> {
    if (limit <= 0) return emptyList()
    val allGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }.map { it.name }
    val staleGroups = untrainedMuscleGroups(allGroups, lastWorkedByGroup, today)
    if (staleGroups.isEmpty()) return emptyList()
    return muscleTrainingRhythms(
        groups = staleGroups,
        setLogs = setLogs,
        exercisesById = exercisesById,
        sessionDateById = sessionDateById,
        today = today,
        lastWorkedByGroup = lastWorkedByGroup,
    ).take(limit)
}

internal fun formatQuickAddNumber(value: Double): String =
    "%.2f".format(value).trimEnd('0').trimEnd('.')

internal fun formatLastTimeSet(
    exercise: Exercise,
    lastWorkingSet: SetLog?,
    latestCompletedSetFallback: SetLog?,
): String? = when (exercise.loggingType) {
    LoggingType.HOLD.name -> {
        val seconds = lastWorkingSet?.holdSeconds ?: return null
        "${seconds}s"
    }
    LoggingType.DURATION_DISTANCE.name -> {
        val set = latestCompletedSetFallback ?: return null
        val mins = set.durationMinutes?.takeIf { it > 0.0 }?.let { "${formatQuickAddNumber(it)} min" }
        val dist = set.distanceKm?.takeIf { it > 0.0 }?.let { "${formatQuickAddNumber(it)} km" }
        listOfNotNull(mins, dist).joinToString(" \u00b7 ").ifEmpty { null }
    }
    else -> {
        val set = lastWorkingSet ?: return null
        val isBodyweight = exercise.category == ExerciseCategory.CALISTHENICS.name
        val weight = if (isBodyweight && set.addedWeightKg != null) {
            formatCalisthenicsWeight(set.addedWeightKg)
        } else {
            "${formatQuickAddNumber(set.weightKg)}kg"
        }
        "$weight x ${set.reps}"
    }
}

internal fun primaryMuscleLabel(exercise: Exercise): String? {
    val primary = exercise.muscleGroups
        .map { group -> group to (exercise.muscleWeights[group] ?: 100) }
        .filter { (_, weight) -> weight >= QUICK_ADD_PRIMARY_MUSCLE_THRESHOLD }
    if (primary.isEmpty()) return null
    val best = primary
        .filterNot { (group, _) -> group == MuscleGroup.FULL_BODY.name }
        .maxByOrNull { (_, weight) -> weight }
        ?: primary.maxBy { (_, weight) -> weight }
    return formatEnumLabel(best.first)
}

internal fun formatTarget(
    exercise: Exercise,
    suggestion: OverloadSuggestion?,
    holdSuggestion: HoldSuggestion?,
    prescription: Prescription?,
    latestBodyWeightKg: Double?,
): Pair<String?, Boolean> = when (exercise.loggingType) {
    LoggingType.HOLD.name -> {
        val target = holdSuggestion?.let { "${it.targetDurationSeconds}s" }
        target to (target != null)
    }
    LoggingType.DURATION_DISTANCE.name -> null to false
    else -> {
        if (suggestion != null) {
            val isBodyweight = exercise.category == ExerciseCategory.CALISTHENICS.name
            val text = if (isBodyweight) {
                val addedK = targetAddedKg(suggestion.weightKg, latestBodyWeightKg)
                "${formatCalisthenicsWeight(addedK)} x ${suggestion.reps}"
            } else {
                "${formatQuickAddNumber(suggestion.weightKg)}kg x ${suggestion.reps}"
            }
            text to true
        } else if (prescription != null) {
            prescriptionLabel(prescription) to false
        } else {
            null to false
        }
    }
}

internal fun resolveQuickAddContext(
    sessionExercises: List<Exercise>,
    selectedRoutine: Routine?,
): Pair<String, String?> {
    if (sessionExercises.isEmpty()) {
        return "READY AND RECENT" to null
    }
    val routineName = selectedRoutine?.name?.trim()?.takeIf { it.isNotEmpty() }
    if (routineName != null) {
        return "FITS ${routineName.uppercase()}" to routineName
    }
    val cardioWarmup = setOf(ExerciseCategory.CARDIO.name, ExerciseCategory.WARMUP.name)
    if (sessionExercises.all { it.category in cardioWarmup }) {
        val label = if (sessionExercises.all { it.category == ExerciseCategory.WARMUP.name }) "Warm-up" else "Cardio"
        return "FITS ${label.uppercase()}" to label
    }
    val muscles = sessionExercises.flatMapTo(mutableSetOf()) { primaryMuscleGroups(it).ifEmpty { it.muscleGroups.toSet() } }
    val dayLabel = sessionDayLabel(muscles, isCardioOnly = false)
    return "FITS ${dayLabel.uppercase()}" to dayLabel
}

internal fun formatNeglectedReason(muscleGroup: String, daysSince: Int?): String {
    val label = formatEnumLabel(muscleGroup)
    return when (daysSince) {
        null -> "$label not trained yet"
        1 -> "$label not trained in 1 day"
        else -> "$label not trained in $daysSince days"
    }
}

internal fun resolveEffectiveQuickAddSessionIds(
    sessionExerciseIds: Set<Long>,
    activeSetExerciseIds: Set<Long>,
    routineExerciseIds: Set<Long>,
): Set<Long> = if (sessionExerciseIds.isNotEmpty()) {
    sessionExerciseIds + activeSetExerciseIds
} else {
    routineExerciseIds + activeSetExerciseIds
}

internal fun buildQuickAddUiState(
    allExercises: List<Exercise>,
    setLogs: List<SetLog>,
    sessions: List<WorkoutSession>,
    variantIndex: VariantIndex,
    lastUsedVariants: Map<String, Long>,
    sessionExerciseIds: Set<Long>,
    favoriteExerciseIds: Set<Long>,
    selectedRoutine: Routine?,
    activeSessionId: Long?,
    suggestions: Map<Long, OverloadSuggestion>,
    holdSuggestions: Map<Long, HoldSuggestion>,
    lastWorkingSets: Map<Long, SetLog>,
    latestBodyWeightKg: Double?,
    activePrescriptions: Map<String, Prescription>,
    trainingProfile: TrainingProfile,
    today: LocalDate = LocalDate.now(),
): QuickAddUiState {
    if (allExercises.isEmpty()) return QuickAddUiState()
    val exercisesById = allExercises.associateBy { it.id }
    val sessionDateById = sessions.associate { it.id to it.date }
    val lastWorked = lastWorkedDatesByMuscleGroup(setLogs, exercisesById, sessionDateById)
    val lastTrainedForNeglect = lastMeaningfullyTrainedDatesByMuscleGroup(setLogs, exercisesById, sessionDateById)
    val neglectedMuscles = if (lastTrainedForNeglect.isNotEmpty()) {
        selectMostNeglectedMuscles(
            setLogs = setLogs,
            exercisesById = exercisesById,
            sessionDateById = sessionDateById,
            today = today,
            lastWorkedByGroup = lastTrainedForNeglect,
        )
    } else {
        emptyList()
    }

    val candidates: List<QuickAddCandidate> = rankQuickAddCandidates(
        allExercises = allExercises,
        setLogs = setLogs,
        sessions = sessions,
        variantIndex = variantIndex,
        lastUsedVariants = lastUsedVariants,
        sessionExerciseIds = sessionExerciseIds,
        favoriteExerciseIds = favoriteExerciseIds,
        lastWorkedDatesByMuscleGroup = lastWorked,
        today = today,
        activeSessionId = activeSessionId,
    )
    val neglectedRecs = if (neglectedMuscles.isNotEmpty()) {
        recommendNeglectedMuscleExercises(
            neglectedMuscles = neglectedMuscles,
            allExercises = allExercises,
            setLogs = setLogs,
            sessions = sessions,
            variantIndex = variantIndex,
            lastUsedVariants = lastUsedVariants,
            sessionExerciseIds = sessionExerciseIds,
            favoriteExerciseIds = favoriteExerciseIds,
            today = today,
            activeSessionId = activeSessionId,
            trainingLean = trainingProfile.modality ?: TrainingLean.BALANCED,
        )
    } else {
        emptyList()
    }
    if (candidates.isEmpty() && neglectedRecs.isEmpty()) return QuickAddUiState()

    val closedSessionIds = sessions.asSequence()
        .filter { it.endEpochMillis != null && it.id != activeSessionId }
        .map { it.id }
        .toSet()
    val cardExerciseIds = buildSet {
        candidates.forEach { add(it.exercise.id) }
        neglectedRecs.forEach { add(it.exercise.id) }
    }
    val latestCompletedByExercise = setLogs.asSequence()
        .filter { it.exerciseId in cardExerciseIds && it.sessionId in closedSessionIds }
        .groupBy { it.exerciseId }
        .mapValues { (_, logs) -> logs.maxBy { it.loggedAtEpochMillis } }

    fun toCardModel(
        ex: Exercise,
        displayName: String,
        regionLabel: String,
        primaryMuscleLabel: String?,
        reasonText: String,
        pillMetaText: String? = null,
    ): QuickAddCardModel {
        val prescription = activePrescriptions[ex.name] ?: prescribeStandalone(ex, trainingProfile)
        val (targetText, isCoach) = formatTarget(
            exercise = ex,
            suggestion = suggestions[ex.id],
            holdSuggestion = holdSuggestions[ex.id],
            prescription = prescription,
            latestBodyWeightKg = latestBodyWeightKg,
        )
        return QuickAddCardModel(
            exercise = ex,
            displayName = displayName,
            regionLabel = regionLabel,
            primaryMuscleLabel = primaryMuscleLabel,
            lastTimeText = formatLastTimeSet(
                exercise = ex,
                lastWorkingSet = lastWorkingSets[ex.id],
                latestCompletedSetFallback = latestCompletedByExercise[ex.id],
            ),
            targetText = targetText,
            targetIsCoach = isCoach,
            reasonText = reasonText,
            pillMetaText = pillMetaText,
        )
    }

    val (eyebrow, cards) = if (candidates.isNotEmpty()) {
        val sessionExercises = sessionExerciseIds.mapNotNull { exercisesById[it] }
        val (contextEyebrow, focusLabel) = resolveQuickAddContext(sessionExercises, selectedRoutine)
        contextEyebrow to candidates.map { candidate ->
            toCardModel(
                ex = candidate.exercise,
                displayName = candidate.displayName,
                regionLabel = exerciseDisplayRegion(candidate.exercise),
                primaryMuscleLabel = primaryMuscleLabel(candidate.exercise),
                reasonText = formatQuickAddReason(candidate, focusLabel, today),
            )
        }
    } else {
        "" to emptyList()
    }

    val neglectedCards = neglectedRecs.map { rec ->
        val regionLabel = sessionDisplayRegion(rec.muscleGroup, hasBackMuscles = false)?.label
            ?: exerciseDisplayRegion(rec.exercise)
        toCardModel(
            ex = rec.exercise,
            displayName = rec.displayName,
            regionLabel = regionLabel,
            primaryMuscleLabel = formatEnumLabel(rec.muscleGroup),
            reasonText = formatNeglectedReason(rec.muscleGroup, rec.daysSince),
            pillMetaText = rec.daysSince?.let { "$it d" } ?: "Never",
        )
    }

    return QuickAddUiState(
        contextEyebrow = eyebrow,
        cards = cards,
        neglectedCards = neglectedCards,
    )
}

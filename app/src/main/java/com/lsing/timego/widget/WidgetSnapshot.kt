package com.lsing.timego.widget

import android.content.Context
import com.lsing.timego.data.MuscleGroup
import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.data.TimeGoDatabase
import com.lsing.timego.domain.NeglectedMusclesWidgetSummary
import com.lsing.timego.domain.ProgressTimeframe
import com.lsing.timego.domain.WeeklyStripSummary
import com.lsing.timego.domain.WidgetPlateRegion
import com.lsing.timego.domain.buildLastSessionLabel
import com.lsing.timego.domain.buildNeglectedMusclesWidgetSummary
import com.lsing.timego.domain.buildWeeklyStripSummary
import com.lsing.timego.domain.flexibleRoutines
import com.lsing.timego.domain.formatDaysSince
import com.lsing.timego.domain.freshMuscleRegionsSummary
import com.lsing.timego.domain.inferredRoutineLastDone
import com.lsing.timego.domain.lastMeaningfullyTrainedDatesByMuscleGroup
import com.lsing.timego.domain.lastWorkedDatesByMuscleGroup
import com.lsing.timego.domain.muscleDistributionForTimeframe
import com.lsing.timego.domain.muscleTrainingRhythms
import com.lsing.timego.domain.nextFlexibleRoutineByRecovery
import com.lsing.timego.domain.plateRegionForMuscleGroup
import com.lsing.timego.domain.primaryMuscleGroups
import com.lsing.timego.domain.regionDaysSinceTrained
import com.lsing.timego.domain.routinesForActiveProgram
import com.lsing.timego.domain.routinesForToday
import com.lsing.timego.domain.untrainedMuscleGroups
import com.lsing.timego.domain.widgetRoutineLastDoneDates
import com.lsing.timego.ui.log.RestTimerPrefs
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class WidgetSnapshot(
    val activeRest: RestTimerPrefs.SavedRest?,
    val activeRestGroups: List<String>,
    val nextRoutineName: String,
    val nextRoutineGroups: List<String>,
    val nextRoutineRegions: List<WidgetPlateRegion>,
    val nextRoutineLastLabel: String,
    val weeklyStrip: WeeklyStripSummary,
    val muscleIntensities: Map<String, Float>,
    val regionLoads: Map<WidgetPlateRegion, Float>,
    val freshRegions: List<String>,
    val lastSessionLabel: String,
    /** Whole days since each region was last trained; null = never. */
    val regionDaysSince: Map<WidgetPlateRegion, Int?>,
    /** Whole days since the next routine was last done; null = never. */
    val nextRoutineDaysSince: Int?,
    val neglectedMuscles: NeglectedMusclesWidgetSummary,
)

object WidgetSnapshotLoader {
    /** Fast path for rest-timer updates (start, +15s, expiry) so [RestAlarmReceiver] flips the
     *  Gym Companion widget without scanning all sessions, sets, and neglected-muscle history. */
    suspend fun loadRestFast(context: Context): WidgetSnapshot? {
        val activeRest = RestTimerPrefs.read(context) ?: return null
        val db = TimeGoDatabase.getInstance(context)
        val activeRestGroups = activeRest.exerciseId?.let { id -> db.exerciseDao().getById(id)?.muscleGroups }.orEmpty()
        return WidgetSnapshot(
            activeRest = activeRest,
            activeRestGroups = activeRestGroups,
            nextRoutineName = "Start Workout",
            nextRoutineGroups = emptyList(),
            nextRoutineRegions = emptyList(),
            nextRoutineLastLabel = "",
            weeklyStrip = WeeklyStripSummary(emptyList(), 0, 0),
            muscleIntensities = emptyMap(),
            regionLoads = emptyMap(),
            freshRegions = emptyList(),
            lastSessionLabel = "",
            regionDaysSince = emptyMap(),
            nextRoutineDaysSince = null,
            neglectedMuscles = NeglectedMusclesWidgetSummary(emptyList(), 0),
        )
    }

    suspend fun load(context: Context): WidgetSnapshot {
        val db = TimeGoDatabase.getInstance(context)
        val sessions = db.sessionDao().getAll()
        val sets = db.setLogDao().getAll()
        val exercises = db.exerciseDao().allForShadowSnapshot()
        val routines = db.routineDao().allRoutinesOnce()
        val routineExercises = db.routineDao().allRoutineExercisesOnce()

        val exercisesById = exercises.associateBy { it.id }
        val today = LocalDate.now()
        val activeRest = RestTimerPrefs.read(context)

        val settings = SettingsRepository(context.applicationContext)
        val activeProgramId = settings.activeProgramId.first()
        val calisthenicsTier = settings.calisthenicsTier.first()
        val scopedRoutines = routinesForActiveProgram(routines, activeProgramId, calisthenicsTier.name)

        val routineExercisesMap = routineExercises.groupBy { it.routineId }
            .mapValues { (_, list) -> list.mapNotNull { exercisesById[it.exerciseId] } }
        val routinePrimaryGroups = routineExercisesMap.mapValues { (_, list) ->
            list.flatMapTo(mutableSetOf()) { primaryMuscleGroups(it) }
        }
        val scopedSteps = routineExercisesMap.filterKeys { id -> scopedRoutines.any { it.id == id } }
        val inferred = inferredRoutineLastDone(sessions, sets, scopedSteps, exercisesById)
        val routineLastDone = widgetRoutineLastDoneDates(sessions, sets, inferred)
        val sessionDateById = sessions.associate { it.id to it.date }
        val lastWorked = lastWorkedDatesByMuscleGroup(sets, exercisesById, sessionDateById)

        val nextRoutine = routinesForToday(scopedRoutines, today.dayOfWeek).firstOrNull()
            ?: nextFlexibleRoutineByRecovery(
                flexibleRoutines = flexibleRoutines(scopedRoutines),
                routinePrimaryGroups = routinePrimaryGroups,
                lastWorkedByGroup = lastWorked,
                routineLastCompleted = routineLastDone,
                today = today,
            )
            ?: scopedRoutines.firstOrNull()

        val nextRoutineRegions = nextRoutine?.let { routine ->
            routinePrimaryGroups[routine.id].orEmpty()
                .map { plateRegionForMuscleGroup(it) }
                .distinct()
                .take(4)
        }.orEmpty()

        val nextRoutineLastLabel = if (nextRoutine == null) {
            "Tap to log a workout"
        } else {
            formatDaysSince(routineLastDone[nextRoutine.id], today)
        }

        val weeklyStrip = buildWeeklyStripSummary(sessions, sets, exercisesById, today)
        val muscleIntensities = muscleDistributionForTimeframe(
            timeframe = ProgressTimeframe.WEEK,
            sessions = sessions,
            sets = sets,
            exercisesById = exercisesById,
            today = today,
        )
        val freshRegions = freshMuscleRegionsSummary(muscleIntensities, limit = 2)

        val lastSessionLabel = buildLastSessionLabel(sessions, sets, routines, today)

        val activeRestGroups = activeRest?.exerciseId?.let { id -> exercisesById[id]?.muscleGroups }.orEmpty()
        val nextRoutineGroups = nextRoutine?.let { routine ->
            routinePrimaryGroups[routine.id].orEmpty().toList()
        }.orEmpty()
        val regionLoads = WidgetPlateRegion.entries.associateWith { region ->
            muscleIntensities.filterKeys { plateRegionForMuscleGroup(it) == region }.values.maxOrNull() ?: 0f
        }

        fun daysSince(date: LocalDate): Int = ChronoUnit.DAYS.between(date, today).toInt().coerceAtLeast(0)
        val regionDaysSince = regionDaysSinceTrained(sets, exercisesById, sessionDateById, today)
        val nextRoutineDaysSince = nextRoutine?.let { routineLastDone[it.id] }?.let(::daysSince)
        val allGroups = MuscleGroup.entries.filterNot { it == MuscleGroup.FULL_BODY }.map { it.name }
        val lastTrainedForNeglect = lastMeaningfullyTrainedDatesByMuscleGroup(sets, exercisesById, sessionDateById)
        val staleGroups = untrainedMuscleGroups(allGroups, lastTrainedForNeglect, today)
        val neglectedRhythms = muscleTrainingRhythms(
            groups = staleGroups,
            setLogs = sets,
            exercisesById = exercisesById,
            sessionDateById = sessionDateById,
            today = today,
            lastWorkedByGroup = lastTrainedForNeglect,
        )
        val neglectedMuscles = buildNeglectedMusclesWidgetSummary(neglectedRhythms, limit = 4)

        return WidgetSnapshot(
            activeRest = activeRest,
            activeRestGroups = activeRestGroups,
            nextRoutineName = nextRoutine?.name ?: "Start Workout",
            nextRoutineGroups = nextRoutineGroups,
            nextRoutineRegions = nextRoutineRegions,
            nextRoutineLastLabel = nextRoutineLastLabel,
            weeklyStrip = weeklyStrip,
            muscleIntensities = muscleIntensities,
            regionLoads = regionLoads,
            freshRegions = freshRegions,
            lastSessionLabel = lastSessionLabel,
            regionDaysSince = regionDaysSince,
            nextRoutineDaysSince = nextRoutineDaysSince,
            neglectedMuscles = neglectedMuscles,
        )
    }
}

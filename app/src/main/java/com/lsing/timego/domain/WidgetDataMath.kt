package com.lsing.timego.domain

import com.lsing.timego.data.Exercise
import com.lsing.timego.data.ExerciseCategory
import com.lsing.timego.data.Routine
import com.lsing.timego.data.SetLog
import com.lsing.timego.data.WorkoutSession
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields

/** Plate-colour region buckets used by home-screen widgets. */
enum class WidgetPlateRegion(val label: String) {
    CHEST("Chest"),
    BACK("Back"),
    SHOULDERS("Shoulders"),
    LEGS("Legs"),
    ARMS("Arms"),
    CORE("Core"),
}

fun plateRegionForMuscleGroup(groupName: String, hasBackMuscles: Boolean = false): WidgetPlateRegion = when (groupName.uppercase()) {
    "CHEST" -> WidgetPlateRegion.CHEST
    "LATS", "UPPER_BACK", "LOWER_BACK", "TRAPS", "BACK" -> WidgetPlateRegion.BACK
    "REAR_DELTS" -> if (hasBackMuscles) WidgetPlateRegion.BACK else WidgetPlateRegion.SHOULDERS
    "SHOULDERS", "FRONT_DELTS", "SIDE_DELTS" -> WidgetPlateRegion.SHOULDERS
    "QUADS", "HAMSTRINGS", "GLUTES", "CALVES", "LEGS", "ADDUCTORS", "ABDUCTORS" -> WidgetPlateRegion.LEGS
    "BICEPS", "TRICEPS", "FOREARMS", "ARMS" -> WidgetPlateRegion.ARMS
    else -> WidgetPlateRegion.CORE
}

data class DayPlateSlot(
    val date: LocalDate,
    val dayLetter: String,
    val isToday: Boolean,
    val dominantRegion: WidgetPlateRegion?,
)

data class WeeklyStripSummary(
    val days: List<DayPlateSlot>,
    val sessionsThisWeek: Int,
    val weekStreak: Int,
)

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

fun buildWeeklyStripSummary(
    sessions: List<WorkoutSession>,
    sets: List<SetLog>,
    exercisesById: Map<Long, Exercise>,
    today: LocalDate,
): WeeklyStripSummary {
    val monday = today.with(DayOfWeek.MONDAY)
    val sessionsByDate = sessions.groupBy { it.date }
    val setsBySessionId = sets.groupBy { it.sessionId }

    val days = (0..6).map { offset ->
        val date = monday.plusDays(offset.toLong())
        val daySessions = sessionsByDate[date].orEmpty()
        val dominant = if (daySessions.isEmpty()) {
            null
        } else {
            val scores = mutableMapOf<WidgetPlateRegion, Double>()
            for (session in daySessions) {
                for (log in setsBySessionId[session.id].orEmpty()) {
                    val exercise = exercisesById[log.exerciseId] ?: continue
                    if (log.isWarmup || exercise.category == ExerciseCategory.WARMUP.name) continue
                    if (exercise.category == ExerciseCategory.CARDIO.name) {
                        scores[WidgetPlateRegion.CORE] = (scores[WidgetPlateRegion.CORE] ?: 0.0) + 0.5
                        continue
                    }
                    for (group in exercise.muscleGroups) {
                        val region = plateRegionForMuscleGroup(group)
                        val weight = (exercise.muscleWeights[group] ?: 100) / 100.0
                        scores[region] = (scores[region] ?: 0.0) + weight
                    }
                }
            }
            scores.maxByOrNull { it.value }?.key ?: WidgetPlateRegion.CORE
        }
        DayPlateSlot(
            date = date,
            dayLetter = DAY_LETTERS[offset],
            isToday = date == today,
            dominantRegion = dominant,
        )
    }

    val sessionsThisWeek = days.count { it.dominantRegion != null }
    val trainedWeeks = sessions.map { weekKey(it.date) }.toSet()
    val currentWeek = weekKey(today)
    var streak = 0
    var cursor = if (currentWeek in trainedWeeks) today else today.minusWeeks(1)
    while (weekKey(cursor) in trainedWeeks) {
        streak += 1
        cursor = cursor.minusWeeks(1)
    }

    return WeeklyStripSummary(
        days = days,
        sessionsThisWeek = sessionsThisWeek,
        weekStreak = streak,
    )
}

private fun weekKey(date: LocalDate): Int {
    val wf = WeekFields.ISO
    return date.get(wf.weekBasedYear()) * 100 + date.get(wf.weekOfWeekBasedYear())
}

/** Returns up to [limit] major muscle regions with the lowest 7-day load (preferring <= 0.5f, i.e. <=25% raw share). */
fun freshMuscleRegionsSummary(
    intensities: Map<String, Float>,
    limit: Int = 2,
): List<String> {
    val maxByRegion = WidgetPlateRegion.entries.associateWith { 0f }.toMutableMap()
    for ((group, value) in intensities) {
        val region = plateRegionForMuscleGroup(group)
        val current = maxByRegion[region] ?: 0f
        if (value > current) maxByRegion[region] = value
    }
    val sorted = maxByRegion.entries.sortedBy { it.value }
    val fresh = sorted.filter { it.value <= 0.5f }.map { it.key.label }
    return (if (fresh.isNotEmpty()) fresh else sorted.map { it.key.label }).take(limit)
}

data class RegionLegendRow(
    val region: WidgetPlateRegion,
    val daysSince: Int?,
)

/** Builds the Muscle Freshness widget legend rows across all six plate regions so no READY group is omitted. */
fun buildRegionLegendRows(regionDaysSince: Map<WidgetPlateRegion, Int?>): List<RegionLegendRow> =
    WidgetPlateRegion.entries.map { region ->
        RegionLegendRow(region = region, daysSince = regionDaysSince[region])
    }

/** Whole days since each plate region was genuinely trained (primary movers only, weight >= 70).
 *  Synergists/stabilizers (e.g. Forearms on a deadlift or Triceps on bench) do not mark a region 0d. */
fun regionDaysSinceTrained(
    setLogs: List<SetLog>,
    exercisesById: Map<Long, Exercise>,
    sessionDateById: Map<Long, LocalDate>,
    today: LocalDate,
): Map<WidgetPlateRegion, Int?> {
    val lastTrained = lastTrainedDatesByMuscleGroup(setLogs, exercisesById, sessionDateById)
    return WidgetPlateRegion.entries.associateWith { region ->
        lastTrained
            .filterKeys { plateRegionForMuscleGroup(it) == region }
            .values
            .maxOrNull()
            ?.let { date -> ChronoUnit.DAYS.between(date, today).toInt().coerceAtLeast(0) }
    }
}

/** Latest date per routine across closed sessions, inferred freeform matches, and any active
 *  session that already has at least one logged set (so today's in-progress routine counts in the
 *  rotation immediately, while an empty abandoned session is ignored). */
fun widgetRoutineLastDoneDates(
    sessions: List<WorkoutSession>,
    setLogs: List<SetLog>,
    inferredLastDone: Map<Long, LocalDate>,
): Map<Long, LocalDate> {
    val sessionIdsWithSets = setLogs.mapTo(mutableSetOf()) { it.sessionId }
    return buildMap {
        putAll(inferredLastDone)
        for (session in sessions) {
            val routineId = session.routineId ?: continue
            if (session.endEpochMillis == null && session.id !in sessionIdsWithSets) continue
            merge(routineId, session.date) { a, b -> maxOf(a, b) }
        }
    }
}

/** Formats the most recent trained session for widgets (e.g. "Lower B · Today"). Includes active
 *  sessions that have at least one logged set so a workout in progress today is not shadowed by an
 *  older closed session, and orders by calendar date before timestamp. */
fun buildLastSessionLabel(
    sessions: List<WorkoutSession>,
    setLogs: List<SetLog>,
    routines: List<Routine>,
    today: LocalDate,
): String {
    val sessionIdsWithSets = setLogs.mapTo(mutableSetOf()) { it.sessionId }
    val latest = sessions
        .filter { it.endEpochMillis != null || it.id in sessionIdsWithSets }
        .maxWithOrNull(
            compareBy<WorkoutSession> { it.date }
                .thenBy { it.endEpochMillis ?: it.startEpochMillis }
                .thenBy { it.id },
        ) ?: return "No sessions yet"
    val routineName = latest.routineId?.let { id -> routines.firstOrNull { it.id == id }?.name } ?: "Freeform"
    return "$routineName · ${formatDaysSince(latest.date, today)}"
}

data class NeglectedMuscleWidgetRow(
    val muscleGroup: String,
    val displayName: String,
    val region: WidgetPlateRegion,
    val weeklySetCounts: List<Int>,
    val lastSessionWeekIndex: Int,
    val daysLabel: String,
)

data class NeglectedMusclesWidgetSummary(
    val rows: List<NeglectedMuscleWidgetRow>,
    val totalNeglectedCount: Int,
)

fun buildNeglectedMusclesWidgetSummary(
    rhythms: List<MuscleTrainingRhythm>,
    limit: Int = 4,
): NeglectedMusclesWidgetSummary {
    val ordered = rhythms.sortedWith(
        compareByDescending<MuscleTrainingRhythm> { it.daysSince == null }
            .thenByDescending { it.daysSince ?: Int.MAX_VALUE },
    )
    val rows = ordered.take(limit.coerceAtLeast(0)).map { item ->
        val displayName = item.muscleGroup
            .lowercase()
            .split("_")
            .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
        val lastSessionWeekIndex = item.daysSince
            ?.takeIf { it in 0 until item.weeklySetCounts.size * 7 }
            ?.let { item.weeklySetCounts.size - 1 - (it / 7) }
            ?: -1
        NeglectedMuscleWidgetRow(
            muscleGroup = item.muscleGroup,
            displayName = displayName,
            region = plateRegionForMuscleGroup(item.muscleGroup),
            weeklySetCounts = item.weeklySetCounts,
            lastSessionWeekIndex = lastSessionWeekIndex,
            daysLabel = item.daysSince?.let { "$it d" } ?: "Never",
        )
    }
    return NeglectedMusclesWidgetSummary(
        rows = rows,
        totalNeglectedCount = rhythms.size,
    )
}

package com.lsing.timego.domain

import com.lsing.timego.data.Prescription
import com.lsing.timego.data.SetLog

/** A running rest period. Wall-clock based so it survives recomposition and keeps counting while the
 *  screen is off; [totalSeconds] is adjustable mid-rest. */
data class RestTimerState(val startedAtMillis: Long, val totalSeconds: Int)

/** Whole seconds left; negative once the rest has run over. */
fun RestTimerState.remainingSeconds(nowMillis: Long): Int =
    totalSeconds - ((nowMillis - startedAtMillis) / 1000L).toInt()

val RestTimerState.endAtMillis: Long
    get() = startedAtMillis + totalSeconds * 1000L

/** Converts a wall-clock [endAtMillis] into the SystemClock.elapsedRealtime() base required by RemoteViews.setChronometer. */
fun chronometerBaseElapsed(endAtMillis: Long, nowWallMillis: Long, nowElapsedMillis: Long): Long =
    nowElapsedMillis + (endAtMillis - nowWallMillis)

/** True only when an end-of-rest alert should fire: matches the currently active timer end time,
 *  has not already been delivered for this end time, and the clock has reached the target (within 500ms tolerance). */
fun shouldFireRestAlert(
    currentEndAtMillis: Long,
    expectedEndAtMillis: Long,
    alertedEndAtMillis: Long,
    nowMillis: Long,
): Boolean =
    currentEndAtMillis > 0L &&
        currentEndAtMillis == expectedEndAtMillis &&
        alertedEndAtMillis != currentEndAtMillis &&
        nowMillis >= currentEndAtMillis - 500L

enum class RestAlarmDisposition {
    DELIVER_NOW,
    WAIT_SHORT,
    RESCHEDULE,
    IGNORE,
}

private const val MAX_ALARM_SHORT_WAIT_MILLIS = 5_000L

/** Decides how [RestAlarmReceiver] should handle an incoming expiry broadcast so an early wakeup
 *  neither silently drops the expiry nor leaves the rest widget stuck in RESTING. */
fun restAlarmDisposition(
    currentEndAtMillis: Long,
    expectedEndAtMillis: Long,
    alertedEndAtMillis: Long,
    nowMillis: Long,
): RestAlarmDisposition {
    if (currentEndAtMillis <= 0L ||
        currentEndAtMillis != expectedEndAtMillis ||
        alertedEndAtMillis == currentEndAtMillis
    ) {
        return RestAlarmDisposition.IGNORE
    }
    val remaining = currentEndAtMillis - nowMillis
    return when {
        remaining <= 500L -> RestAlarmDisposition.DELIVER_NOW
        remaining <= MAX_ALARM_SHORT_WAIT_MILLIS -> RestAlarmDisposition.WAIT_SHORT
        else -> RestAlarmDisposition.RESCHEDULE
    }
}

fun RestTimerState.adjusted(deltaSeconds: Int): RestTimerState =
    copy(totalSeconds = (totalSeconds + deltaSeconds).coerceAtLeast(MIN_REST_SECONDS))

/** Extends the rest timer by [deltaSeconds]. If the rest has already run out and [deltaSeconds] is positive,
 *  starts a fresh countdown from [nowMillis] so it doesn't stay in the past and re-fire immediately.
 *  Negative adjustments on an already-finished rest are a no-op so they never re-trigger the end alert. */
fun RestTimerState.extendedBy(deltaSeconds: Int, nowMillis: Long): RestTimerState = when {
    deltaSeconds > 0 && endAtMillis <= nowMillis ->
        RestTimerState(startedAtMillis = nowMillis, totalSeconds = deltaSeconds.coerceAtLeast(MIN_REST_SECONDS))
    deltaSeconds < 0 && endAtMillis <= nowMillis -> this
    else -> adjusted(deltaSeconds)
}

/** True when the rest period has elapsed or its completion alert has already been claimed. */
fun isRestOver(endAtMillis: Long, alertedEndAtMillis: Long, nowMillis: Long): Boolean =
    endAtMillis > 0L && (nowMillis >= endAtMillis || alertedEndAtMillis == endAtMillis)

/** A finished rest older than this is cleared when the app reopens instead of showing a stale overrun
 *  bar or firing a late chime hours later. */
const val STALE_REST_OVER_MILLIS = 15L * 60L * 1000L

fun isRestTooStaleToRestore(endAtMillis: Long, nowMillis: Long): Boolean =
    endAtMillis > 0L && nowMillis - endAtMillis > STALE_REST_OVER_MILLIS

/** A rest saved before the process died, only while it still has time left: a finished one would buzz on launch.
 *  A start in the future means the clock moved, so it is dropped. */
fun restorableRest(startedAtMillis: Long, totalSeconds: Int, nowMillis: Long): RestTimerState? =
    RestTimerState(startedAtMillis, totalSeconds)
        .takeIf { startedAtMillis in 1..nowMillis && it.remainingSeconds(nowMillis) > 0 }

/** Rest for the set just logged. Static: always [defaultSeconds]. Adaptive: the program's prescribed rest
 *  (midpoint of its range) when there is one, else [defaultSeconds], then nudged by how hard the set was:
 *  RPE 9+ rests 30s longer, RPE 6 or lower 15s shorter. */
fun restSecondsFor(prescription: Prescription?, defaultSeconds: Int, adaptive: Boolean = true, lastRpe: Int? = null): Int {
    if (!adaptive) return defaultSeconds
    val base = prescription?.let { (it.restMinSec + it.restMaxSec) / 2 } ?: defaultSeconds
    val nudge = when {
        lastRpe == null -> 0
        lastRpe >= 9 -> 30
        lastRpe <= 6 -> -15
        else -> 0
    }
    return (base + nudge).coerceAtLeast(MIN_REST_SECONDS)
}

/** Which routine exercise to open once rest is over: [restedId] while it still has prescribed working sets
 *  left (or has no prescription, so "next set" can't be known), otherwise the next exercise in [orderedIds]
 *  that isn't finished. Null when every later exercise is done, so the caller leaves the screen alone. */
fun nextExerciseAfterRest(
    orderedIds: List<Long>,
    restedId: Long,
    doneSets: (Long) -> Int,
    prescribedSets: (Long) -> Int?,
): Long? {
    val current = orderedIds.indexOf(restedId)
    if (current < 0) return null
    val prescribed = prescribedSets(restedId)
    if (prescribed == null || doneSets(restedId) < prescribed) return restedId
    return orderedIds.drop(current + 1).firstOrNull { doneSets(it) < (prescribedSets(it) ?: 1) }
}

/** Routine exercise order with in-session swaps substituted into their slots, without pulling in ad hoc exercises. */
fun effectiveRoutineOrder(routineIds: List<Long>, swaps: List<Pair<Long, Long>>): List<Long> =
    swaps.fold(routineIds) { current, (from, to) ->
        current.map { id -> if (id == from) to else id }
    }.distinct()

/** Working-set count for an exercise right after logging [justLoggedSetId].
 *  Room's flow may or may not have emitted the newly inserted row yet, so count it once either way. */
fun workingSetCountAfterLog(exerciseSets: List<SetLog>, justLoggedSetId: Long? = null): Int {
    val existing = exerciseSets.count { !it.isWarmup }
    if (justLoggedSetId == null) return existing
    return if (exerciseSets.any { it.id == justLoggedSetId }) existing else existing + 1
}

/** True when a rest timer should start after logging a working set of [exerciseId].
 *  Exercises in [routineOrder] follow the routine progression (skipping only after the final set of
 *  the routine); ad hoc exercises and freeform sessions follow their own plan if one exists and
 *  never suppress rest because the routine itself is already finished. */
fun shouldStartRestAfterSet(
    routineOrder: List<Long>,
    exerciseId: Long,
    doneSets: (Long) -> Int,
    prescribedSets: (Long) -> Int?,
): Boolean {
    if (exerciseId in routineOrder) {
        return nextExerciseAfterRest(routineOrder, exerciseId, doneSets, prescribedSets) != null
    }
    val prescribed = prescribedSets(exerciseId)
    return prescribed == null || doneSets(exerciseId) < prescribed
}

data class RestDisplayMeta(
    val targetExerciseId: Long?,
    val exerciseName: String?,
    val setLabel: String?,
)

/** Resolves the exercise name, target id, and set label for the rest notification and widget.
 *  Routine exercises cue the next routine exercise once their prescribed sets finish; ad hoc and
 *  freeform exercises stay on their own name and set count. */
fun resolveRestDisplay(
    routineOrder: List<Long>,
    restedExerciseId: Long?,
    namesById: Map<Long, String>,
    doneSets: (Long) -> Int,
    prescribedSets: (Long) -> Int?,
    fallbackExerciseName: String? = null,
    fallbackSetLabel: String? = null,
): RestDisplayMeta {
    val nextId = if (restedExerciseId != null && restedExerciseId in routineOrder) {
        nextExerciseAfterRest(routineOrder, restedExerciseId, doneSets, prescribedSets)
    } else {
        restedExerciseId
    }
    return if (nextId != null && nextId != restedExerciseId) {
        val nextName = namesById[nextId] ?: fallbackExerciseName
        val nextPrescribed = prescribedSets(nextId)
        val nextSetNumber = (doneSets(nextId) + 1).coerceAtLeast(1)
        val label = if (nextPrescribed != null) "Next · Set $nextSetNumber/$nextPrescribed" else (fallbackSetLabel ?: "Next exercise")
        RestDisplayMeta(nextId, nextName, label)
    } else {
        val currentName = restedExerciseId?.let { namesById[it] } ?: fallbackExerciseName
        val label = restedExerciseId?.let { id ->
            val done = doneSets(id)
            val prescribed = prescribedSets(id)
            if (done <= 0) fallbackSetLabel else if (prescribed != null) "Set $done/$prescribed" else "Set $done"
        } ?: fallbackSetLabel
        RestDisplayMeta(restedExerciseId, currentName, label)
    }
}

/** "2:05", or "+0:12" once over. */
fun formatRestClock(remainingSeconds: Int): String {
    val abs = kotlin.math.abs(remainingSeconds)
    return "${if (remainingSeconds < 0) "+" else ""}${abs / 60}:${"%02d".format(abs % 60)}"
}

const val MIN_REST_SECONDS = 5
const val DEFAULT_REST_SECONDS = 120
const val DEFAULT_REST_HEADS_UP_SECONDS = 10
const val MIN_REST_FOR_HEADS_UP_SECONDS = 20

data class HeadsUpSchedule(
    val triggerAtMillis: Long,
    val leadSeconds: Int,
)

/** Effective heads-up lead time in seconds, or null when heads-up is disabled or the rest is too short.
 *  Rests shorter than [MIN_REST_FOR_HEADS_UP_SECONDS] get no heads-up; otherwise the lead time is capped
 *  at one third of [totalSeconds]. */
fun effectiveHeadsUpLeadSeconds(totalSeconds: Int, configuredLeadSeconds: Int): Int? {
    if (configuredLeadSeconds <= 0 || totalSeconds < MIN_REST_FOR_HEADS_UP_SECONDS) return null
    val capped = minOf(configuredLeadSeconds, totalSeconds / 3)
    return capped.takeIf { it > 0 }
}

/** Computes when the heads-up alarm should fire for [state], or null when heads-up is off, the rest is
 *  too short, or the remaining time is already at or below the lead time. */
fun headsUpAtMillis(
    state: RestTimerState,
    configuredLeadSeconds: Int,
    nowMillis: Long,
): HeadsUpSchedule? {
    val leadSeconds = effectiveHeadsUpLeadSeconds(state.totalSeconds, configuredLeadSeconds) ?: return null
    val triggerAt = state.endAtMillis - leadSeconds * 1000L
    if (triggerAt <= nowMillis) return null
    return HeadsUpSchedule(triggerAtMillis = triggerAt, leadSeconds = leadSeconds)
}

/** True only when a heads-up alert should fire: matches the active timer end time, has not already fired
 *  for this rest, the main end alert has not fired, the clock reached the heads-up target (within 500ms),
 *  and the rest has not already ended. */
fun shouldFireRestHeadsUp(
    currentEndAtMillis: Long,
    expectedEndAtMillis: Long,
    headsUpAtMillis: Long,
    headsUpAlertedEndAtMillis: Long,
    endAlertedEndAtMillis: Long,
    nowMillis: Long,
): Boolean =
    currentEndAtMillis > 0L &&
        currentEndAtMillis == expectedEndAtMillis &&
        headsUpAtMillis in 1L until currentEndAtMillis &&
        headsUpAlertedEndAtMillis != currentEndAtMillis &&
        endAlertedEndAtMillis != currentEndAtMillis &&
        nowMillis >= headsUpAtMillis - 500L &&
        nowMillis < currentEndAtMillis - 500L

/** Decides how [RestAlarmReceiver] should handle an incoming heads-up alarm broadcast. */
fun restHeadsUpDisposition(
    currentEndAtMillis: Long,
    expectedEndAtMillis: Long,
    headsUpAtMillis: Long,
    headsUpAlertedEndAtMillis: Long,
    endAlertedEndAtMillis: Long,
    nowMillis: Long,
): RestAlarmDisposition {
    if (currentEndAtMillis <= 0L ||
        currentEndAtMillis != expectedEndAtMillis ||
        headsUpAtMillis !in 1L until currentEndAtMillis ||
        headsUpAlertedEndAtMillis == currentEndAtMillis ||
        endAlertedEndAtMillis == currentEndAtMillis ||
        nowMillis >= currentEndAtMillis - 500L
    ) {
        return RestAlarmDisposition.IGNORE
    }
    val remaining = headsUpAtMillis - nowMillis
    return when {
        remaining <= 500L -> RestAlarmDisposition.DELIVER_NOW
        remaining <= MAX_ALARM_SHORT_WAIT_MILLIS -> RestAlarmDisposition.WAIT_SHORT
        else -> RestAlarmDisposition.RESCHEDULE
    }
}

fun formatHeadsUpNotificationText(
    leadSeconds: Int,
    exerciseName: String?,
    setLabel: String?,
): String {
    val target = exerciseName?.takeIf { it.isNotBlank() } ?: setLabel?.takeIf { it.isNotBlank() }
    return if (target != null) "Next set in $leadSeconds s: $target" else "Next set in $leadSeconds s"
}

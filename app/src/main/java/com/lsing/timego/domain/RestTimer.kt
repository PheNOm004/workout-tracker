package com.lsing.timego.domain

import com.lsing.timego.data.Prescription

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

/** "2:05", or "+0:12" once over. */
fun formatRestClock(remainingSeconds: Int): String {
    val abs = kotlin.math.abs(remainingSeconds)
    return "${if (remainingSeconds < 0) "+" else ""}${abs / 60}:${"%02d".format(abs % 60)}"
}

const val MIN_REST_SECONDS = 5
const val DEFAULT_REST_SECONDS = 120

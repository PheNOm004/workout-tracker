package com.lsing.timego.ui.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lsing.timego.domain.RestAlarmDisposition
import com.lsing.timego.domain.endAtMillis
import com.lsing.timego.domain.extendedBy
import com.lsing.timego.domain.isRestOver
import com.lsing.timego.domain.restAlarmDisposition
import com.lsing.timego.domain.restHeadsUpDisposition
import com.lsing.timego.widget.TimeGoWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Handles exact-alarm rest completion and lock-screen / widget quick actions (+15s, Skip). */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    when (action) {
                        ACTION_REST_FINISHED -> {
                            val expectedEndAt = intent.getLongExtra(EXTRA_END_AT_MILLIS, 0L)
                            val saved = RestTimerPrefs.read(context) ?: return@withTimeoutOrNull
                            val now = System.currentTimeMillis()
                            when (restAlarmDisposition(saved.state.endAtMillis, expectedEndAt, saved.alertedEndAt, now)) {
                                RestAlarmDisposition.DELIVER_NOW -> {
                                    RestAlert.claimAndDeliverFinished(context, expectedEndAt, now, refreshWidgets = false)
                                    TimeGoWidgets.refreshRestWidgetsSuspend(context)
                                }
                                RestAlarmDisposition.WAIT_SHORT -> {
                                    val waitMs = (saved.state.endAtMillis - now).coerceAtLeast(1L)
                                    delay(waitMs)
                                    RestAlert.claimAndDeliverFinished(context, expectedEndAt, refreshWidgets = false)
                                    TimeGoWidgets.refreshRestWidgetsSuspend(context)
                                }
                                RestAlarmDisposition.RESCHEDULE -> {
                                    RestAlert.schedule(context, saved.state, saved.exerciseName, saved.setLabel, saved.headsUpSeconds)
                                }
                                RestAlarmDisposition.IGNORE -> {
                                    if (isRestOver(saved.state.endAtMillis, saved.alertedEndAt, now)) {
                                        TimeGoWidgets.refreshRestWidgetsSuspend(context)
                                    }
                                }
                            }
                        }
                        ACTION_REST_HEADS_UP -> {
                            val expectedEndAt = intent.getLongExtra(EXTRA_END_AT_MILLIS, 0L)
                            val headsUpAt = intent.getLongExtra(EXTRA_HEADS_UP_AT_MILLIS, 0L)
                            val leadSeconds = intent.getIntExtra(EXTRA_HEADS_UP_LEAD_SECONDS, 0)
                            if (leadSeconds <= 0) return@withTimeoutOrNull
                            val saved = RestTimerPrefs.read(context) ?: return@withTimeoutOrNull
                            val now = System.currentTimeMillis()
                            when (
                                restHeadsUpDisposition(
                                    currentEndAtMillis = saved.state.endAtMillis,
                                    expectedEndAtMillis = expectedEndAt,
                                    headsUpAtMillis = headsUpAt,
                                    headsUpAlertedEndAtMillis = saved.headsUpAlertedEndAt,
                                    endAlertedEndAtMillis = saved.alertedEndAt,
                                    nowMillis = now,
                                )
                            ) {
                                RestAlarmDisposition.DELIVER_NOW -> {
                                    RestAlert.claimAndDeliverHeadsUp(context, expectedEndAt, headsUpAt, leadSeconds, now)
                                }
                                RestAlarmDisposition.WAIT_SHORT -> {
                                    val waitMs = (headsUpAt - now).coerceAtLeast(1L)
                                    delay(waitMs)
                                    RestAlert.claimAndDeliverHeadsUp(context, expectedEndAt, headsUpAt, leadSeconds)
                                }
                                RestAlarmDisposition.RESCHEDULE -> {
                                    RestAlert.schedule(context, saved.state, saved.exerciseName, saved.setLabel, saved.headsUpSeconds)
                                }
                                RestAlarmDisposition.IGNORE -> Unit
                            }
                        }
                        ACTION_ADD_15S -> {
                            val saved = RestTimerPrefs.read(context) ?: return@withTimeoutOrNull
                            val updated = saved.state.extendedBy(15, System.currentTimeMillis())
                            RestTimerPrefs.write(context, updated, saved.exerciseId, saved.exerciseName, saved.setLabel, saved.headsUpSeconds)
                            RestAlert.schedule(context, updated, saved.exerciseName, saved.setLabel, saved.headsUpSeconds)
                            TimeGoWidgets.refreshRestWidgetsSuspend(context)
                        }
                        ACTION_SKIP -> {
                            RestTimerPrefs.clear(context)
                            RestAlert.cancelAll(context)
                            TimeGoWidgets.refreshRestWidgetsSuspend(context)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REST_FINISHED = "com.lsing.timego.ACTION_REST_FINISHED"
        const val ACTION_REST_HEADS_UP = "com.lsing.timego.ACTION_REST_HEADS_UP"
        const val ACTION_ADD_15S = "com.lsing.timego.ACTION_ADD_15S"
        const val ACTION_SKIP = "com.lsing.timego.ACTION_SKIP"
        const val EXTRA_END_AT_MILLIS = "extra_end_at_millis"
        const val EXTRA_HEADS_UP_AT_MILLIS = "extra_heads_up_at_millis"
        const val EXTRA_HEADS_UP_LEAD_SECONDS = "extra_heads_up_lead_seconds"
    }
}

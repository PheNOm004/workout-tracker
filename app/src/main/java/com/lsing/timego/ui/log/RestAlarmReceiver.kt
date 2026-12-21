package com.lsing.timego.ui.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lsing.timego.domain.extendedBy
import com.lsing.timego.widget.TimeGoWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
                            RestAlert.claimAndDeliverFinished(context, expectedEndAt, refreshWidgets = false)
                            TimeGoWidgets.refreshRestWidgetsSuspend(context)
                        }
                        ACTION_ADD_15S -> {
                            val saved = RestTimerPrefs.read(context) ?: return@withTimeoutOrNull
                            val updated = saved.state.extendedBy(15, System.currentTimeMillis())
                            RestTimerPrefs.write(context, updated, saved.exerciseId, saved.exerciseName, saved.setLabel)
                            RestAlert.schedule(context, updated, saved.exerciseName, saved.setLabel)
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
        const val ACTION_ADD_15S = "com.lsing.timego.ACTION_ADD_15S"
        const val ACTION_SKIP = "com.lsing.timego.ACTION_SKIP"
        const val EXTRA_END_AT_MILLIS = "extra_end_at_millis"
    }
}

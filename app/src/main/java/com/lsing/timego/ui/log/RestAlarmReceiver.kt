package com.lsing.timego.ui.log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lsing.timego.domain.adjusted
import com.lsing.timego.widget.TimeGoWidgets

/** Handles exact-alarm rest completion and lock-screen / widget quick actions (+15s, Skip). */
class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REST_FINISHED -> {
                val expectedEndAt = intent.getLongExtra(EXTRA_END_AT_MILLIS, 0L)
                RestAlert.claimAndDeliverFinished(context, expectedEndAt)
            }
            ACTION_ADD_15S -> {
                val saved = RestTimerPrefs.read(context) ?: return
                val updated = saved.state.adjusted(15)
                RestTimerPrefs.write(context, updated, saved.exerciseId, saved.exerciseName, saved.setLabel)
                RestAlert.schedule(context, updated, saved.exerciseName, saved.setLabel)
                TimeGoWidgets.refreshRestWidgets(context)
            }
            ACTION_SKIP -> {
                RestTimerPrefs.clear(context)
                RestAlert.cancelAll(context)
                TimeGoWidgets.refreshRestWidgets(context)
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

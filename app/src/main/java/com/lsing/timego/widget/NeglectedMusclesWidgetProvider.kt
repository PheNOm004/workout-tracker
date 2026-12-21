package com.lsing.timego.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.RemoteViews
import com.lsing.timego.MainActivity
import com.lsing.timego.R
import com.lsing.timego.data.MuscleGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class NeglectedMusclesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val snapshot = WidgetSnapshotLoader.load(context)
                    val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    for (id in appWidgetIds) {
                        appWidgetManager.updateAppWidget(id, buildViews(context, snapshot, dark))
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val TOTAL_MUSCLE_GROUPS = MuscleGroup.entries.count { it != MuscleGroup.FULL_BODY }

        fun buildViews(context: Context, snapshot: WidgetSnapshot, darkTheme: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_neglected_muscles)
            val openRoutinesIntent = PendingIntent.getActivity(
                context,
                4306,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_ROUTE, "routines")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.neglected_widget_root, openRoutinesIntent)

            val summary = snapshot.neglectedMuscles
            if (summary.rows.isEmpty()) {
                views.setTextViewText(R.id.neglected_count_text, "All trained")
                views.setViewVisibility(R.id.neglected_rows_image, View.GONE)
                views.setViewVisibility(R.id.neglected_empty_text, View.VISIBLE)
            } else {
                views.setTextViewText(
                    R.id.neglected_count_text,
                    "${summary.totalNeglectedCount} of $TOTAL_MUSCLE_GROUPS",
                )
                views.setViewVisibility(R.id.neglected_rows_image, View.VISIBLE)
                views.setViewVisibility(R.id.neglected_empty_text, View.GONE)
                val rowsBmp = WidgetBitmapRenderer.renderNeglectedMuscles(summary.rows, darkTheme)
                views.setImageViewUri(
                    R.id.neglected_rows_image,
                    WidgetBitmapRenderer.saveBitmapForWidget(context, "neglected", rowsBmp),
                )
            }
            return views
        }
    }
}

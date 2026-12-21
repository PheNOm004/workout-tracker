package com.lsing.timego.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import com.lsing.timego.MainActivity
import com.lsing.timego.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class WeeklyStripWidgetProvider : AppWidgetProvider() {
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
        fun buildViews(context: Context, snapshot: WidgetSnapshot, darkTheme: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weekly_strip)
            val openProgressIntent = PendingIntent.getActivity(
                context,
                4304,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_ROUTE, "progress")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.weekly_widget_root, openProgressIntent)
            val stripBmp = WidgetBitmapRenderer.renderWeeklyStrip(snapshot.weeklyStrip, darkTheme)
            views.setImageViewUri(
                R.id.weekly_strip_image,
                WidgetBitmapRenderer.saveBitmapForWidget(context, "strip", stripBmp),
            )
            views.setTextViewText(R.id.weekly_count_text, "${snapshot.weeklyStrip.sessionsThisWeek}/wk")
            views.setTextViewText(R.id.weekly_streak_text, "${snapshot.weeklyStrip.weekStreak}w")
            return views
        }
    }
}

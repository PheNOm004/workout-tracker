package com.lsing.timego.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Dispatches updates to pinned TimeGo home-screen widgets without doing work when none are installed. */
object TimeGoWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun refreshRestWidgets(context: Context) {
        scope.launch { refreshRestWidgetsSuspend(context) }
    }

    suspend fun refreshRestWidgetsSuspend(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(appContext, GymCompanionWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val snapshot = WidgetSnapshotLoader.load(appContext)
        val dark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        for (id in ids) {
            manager.updateAppWidget(id, GymCompanionWidgetProvider.buildViews(appContext, snapshot, dark))
        }
    }

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val gymIds = manager.getAppWidgetIds(ComponentName(appContext, GymCompanionWidgetProvider::class.java))
        val stripIds = manager.getAppWidgetIds(ComponentName(appContext, WeeklyStripWidgetProvider::class.java))
        val bodyIds = manager.getAppWidgetIds(ComponentName(appContext, BodymapWidgetProvider::class.java))
        if (gymIds.isEmpty() && stripIds.isEmpty() && bodyIds.isEmpty()) return

        scope.launch {
            val snapshot = WidgetSnapshotLoader.load(appContext)
            val dark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            for (id in gymIds) manager.updateAppWidget(id, GymCompanionWidgetProvider.buildViews(appContext, snapshot, dark))
            for (id in stripIds) manager.updateAppWidget(id, WeeklyStripWidgetProvider.buildViews(appContext, snapshot, dark))
            for (id in bodyIds) manager.updateAppWidget(id, BodymapWidgetProvider.buildViews(appContext, snapshot, dark))
        }
    }
}

package com.lsing.timego.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Dispatches updates to pinned TimeGo home-screen widgets without doing work when none are installed. */
object TimeGoWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()

    fun refreshRestWidgets(context: Context) {
        scope.launch { refreshRestWidgetsSuspend(context) }
    }

    suspend fun refreshRestWidgetsSuspend(context: Context) {
        refreshMutex.withLock {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(appContext, GymCompanionWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val snapshot = WidgetSnapshotLoader.loadRestFast(appContext) ?: WidgetSnapshotLoader.load(appContext)
            val dark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val views = GymCompanionWidgetProvider.buildViews(appContext, snapshot, dark)
            for (id in ids) {
                manager.updateAppWidget(id, views)
            }
        }
    }

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        // Querying AppWidgetManager makes 4 Binder IPC calls; keep them off the main thread
        // (refreshAll is called from ON_START in LogViewModel.onAppForegrounded).
        scope.launch {
            val manager = AppWidgetManager.getInstance(appContext) ?: return@launch
            val gymIds = manager.getAppWidgetIds(ComponentName(appContext, GymCompanionWidgetProvider::class.java))
            val stripIds = manager.getAppWidgetIds(ComponentName(appContext, WeeklyStripWidgetProvider::class.java))
            val bodyIds = manager.getAppWidgetIds(ComponentName(appContext, BodymapWidgetProvider::class.java))
            val neglectedIds = manager.getAppWidgetIds(ComponentName(appContext, NeglectedMusclesWidgetProvider::class.java))
            if (gymIds.isEmpty() && stripIds.isEmpty() && bodyIds.isEmpty() && neglectedIds.isEmpty()) return@launch

            refreshMutex.withLock {
                val snapshot = WidgetSnapshotLoader.load(appContext)
                val dark = (appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                if (gymIds.isNotEmpty()) {
                    val gymViews = GymCompanionWidgetProvider.buildViews(appContext, snapshot, dark)
                    for (id in gymIds) manager.updateAppWidget(id, gymViews)
                }
                if (stripIds.isNotEmpty()) {
                    val stripViews = WeeklyStripWidgetProvider.buildViews(appContext, snapshot, dark)
                    for (id in stripIds) manager.updateAppWidget(id, stripViews)
                }
                if (bodyIds.isNotEmpty()) {
                    val bodyViews = BodymapWidgetProvider.buildViews(appContext, snapshot, dark)
                    for (id in bodyIds) manager.updateAppWidget(id, bodyViews)
                }
                if (neglectedIds.isNotEmpty()) {
                    val neglectedViews = NeglectedMusclesWidgetProvider.buildViews(appContext, snapshot, dark)
                    for (id in neglectedIds) manager.updateAppWidget(id, neglectedViews)
                }
            }
        }
    }
}

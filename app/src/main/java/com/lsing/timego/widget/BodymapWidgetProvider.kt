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

class BodymapWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000L) {
                    val snapshot = WidgetSnapshotLoader.load(context)
                    val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                    if (appWidgetIds.isNotEmpty()) {
                        val views = buildViews(context, snapshot, dark)
                        for (id in appWidgetIds) {
                            appWidgetManager.updateAppWidget(id, views)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun buildViews(context: Context, snapshot: WidgetSnapshot, darkTheme: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_bodymap)
            val openProgressIntent = PendingIntent.getActivity(
                context,
                4305,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_ROUTE, "progress")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.bodymap_widget_root, openProgressIntent)

            val freshestName = snapshot.freshRegions.firstOrNull() ?: "Legs"
            val (crop, active, useBack) = when (freshestName) {
                "Back" -> Triple(setOf("LATS", "UPPER_BACK", "TRAPS", "REAR_DELTS", "TRICEPS"), setOf("LATS", "UPPER_BACK"), true)
                "Chest" -> Triple(setOf("CHEST", "SHOULDERS", "BICEPS", "FOREARMS"), setOf("CHEST"), false)
                "Shoulders" -> Triple(setOf("FRONT_DELTS", "SIDE_DELTS", "CHEST", "BICEPS"), setOf("FRONT_DELTS", "SIDE_DELTS"), false)
                "Arms" -> Triple(setOf("CHEST", "SHOULDERS", "BICEPS", "FOREARMS"), setOf("BICEPS", "FOREARMS"), false)
                "Core" -> Triple(setOf("ABS", "OBLIQUES", "CHEST", "QUADS"), setOf("ABS", "OBLIQUES"), false)
                else -> Triple(setOf("QUADS", "CALVES"), setOf("QUADS", "CALVES"), false)
            }

            val bodyBmp = WidgetBitmapRenderer.renderPartialAnatomyBg(
                cropGroups = crop,
                activeGroups = active,
                useBackSide = useBack,
                darkTheme = darkTheme,
                widthPx = 720,
                heightPx = 720,
                fadeTop = true,
                regionLoads = snapshot.regionLoads,
            )
            val matrixBmp = WidgetBitmapRenderer.renderRegionLegend(snapshot.regionDaysSince, darkTheme)
            views.setImageViewUri(
                R.id.bodymap_image,
                WidgetBitmapRenderer.saveBitmapForWidget(context, "fresh", bodyBmp),
            )
            views.setImageViewUri(
                R.id.bodymap_matrix,
                WidgetBitmapRenderer.saveBitmapForWidget(context, "matrix", matrixBmp),
            )
            views.setTextViewText(R.id.bodymap_fresh_text, freshestName)
            views.setTextViewText(R.id.bodymap_last_text, snapshot.lastSessionLabel)
            return views
        }
    }
}

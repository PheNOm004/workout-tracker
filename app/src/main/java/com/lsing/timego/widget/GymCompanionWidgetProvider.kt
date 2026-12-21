package com.lsing.timego.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.lsing.timego.MainActivity
import com.lsing.timego.R
import com.lsing.timego.domain.chronometerBaseElapsed
import com.lsing.timego.domain.endAtMillis
import com.lsing.timego.domain.WidgetPlateRegion
import com.lsing.timego.domain.isRestOver
import com.lsing.timego.ui.log.RestAlarmReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class GymCompanionWidgetProvider : AppWidgetProvider() {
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
        private val BACK_GROUPS = setOf("LATS", "UPPER_BACK", "LOWER_BACK", "TRAPS", "REAR_DELTS", "GLUTES", "HAMSTRINGS")
        private val UPPER_BACK_GROUPS = setOf("LATS", "UPPER_BACK", "LOWER_BACK", "TRAPS", "REAR_DELTS")
        private val LOWER_GROUPS = setOf("QUADS", "HAMSTRINGS", "GLUTES", "CALVES", "ADDUCTORS", "ABDUCTORS")
        private val UPPER_FRONT_CROP = setOf("CHEST", "SHOULDERS", "FRONT_DELTS", "SIDE_DELTS", "BICEPS", "FOREARMS")
        private val UPPER_BACK_CROP = setOf("LATS", "UPPER_BACK", "LOWER_BACK", "TRAPS", "REAR_DELTS", "TRICEPS", "FOREARMS")
        private val LOWER_FRONT_CROP = setOf("QUADS", "CALVES", "ADDUCTORS")

        private fun selectCrop(active: Set<String>): Triple<Set<String>, Boolean, Unit> {
            val lowerCount = active.count { it in LOWER_GROUPS }
            val upperBackCount = active.count { it in UPPER_BACK_GROUPS }
            return when {
                lowerCount > 0 && lowerCount >= upperBackCount -> Triple(LOWER_FRONT_CROP, false, Unit)
                upperBackCount > 0 && "CHEST" !in active -> Triple(UPPER_BACK_CROP, true, Unit)
                else -> Triple(UPPER_FRONT_CROP, false, Unit)
            }
        }

        /** A routine not done for this many days gets its "days ago" in the yellow used for plateau and attention. */
        private const val STALE_DAYS = 7

        /** "● Chest  ● Back": a plate-colour dot before each region name, so the words match the lit art. */
        private fun regionDots(regions: List<WidgetPlateRegion>, darkTheme: Boolean): CharSequence {
            if (regions.isEmpty()) return "Ready"
            val text = SpannableStringBuilder()
            regions.forEachIndexed { index, region ->
                if (index > 0) text.append("   ")
                val start = text.length
                text.append("●")
                text.setSpan(
                    ForegroundColorSpan(WidgetBitmapRenderer.plateColorInt(region, darkTheme)),
                    start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                text.append(" ").append(region.label)
            }
            return text
        }

        /** "Last · 42 days ago", with the number in yellow once it is stale. */
        private fun lastDoneText(context: Context, snapshot: WidgetSnapshot): CharSequence {
            val days = snapshot.nextRoutineDaysSince
                ?: return "Last · ${snapshot.nextRoutineLastLabel}"
            val label = when (days) {
                0 -> "today"
                1 -> "1 day ago"
                else -> "$days days ago"
            }
            val text = SpannableStringBuilder("Last · ").append(label)
            if (days >= STALE_DAYS) {
                text.setSpan(
                    ForegroundColorSpan(ContextCompat.getColor(context, R.color.widget_yellow)),
                    text.length - label.length, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
            }
            return text
        }

        fun buildViews(context: Context, snapshot: WidgetSnapshot, darkTheme: Boolean): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_gym_companion)
            val openLogIntent = PendingIntent.getActivity(
                context,
                4301,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_START_ROUTE, "log")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.gym_widget_root, openLogIntent)

            val rest = snapshot.activeRest
            if (rest != null) {
                views.setViewVisibility(R.id.gym_rest_container, View.VISIBLE)
                views.setViewVisibility(R.id.gym_idle_container, View.GONE)

                val nowWall = System.currentTimeMillis()
                val endAt = rest.state.endAtMillis
                val isOver = isRestOver(endAt, rest.alertedEndAt, nowWall)

                views.setInt(
                    R.id.gym_rest_eyebrow,
                    "setBackgroundResource",
                    if (isOver) R.drawable.widget_pill_yellow else R.drawable.widget_pill_blue,
                )
                views.setTextColor(
                    R.id.gym_rest_eyebrow,
                    ContextCompat.getColor(context, if (isOver) R.color.widget_yellow else R.color.widget_blue),
                )
                views.setTextViewText(R.id.gym_rest_eyebrow, if (isOver) "REST OVER" else "RESTING")
                views.setTextViewText(R.id.gym_rest_set_badge, (rest.setLabel ?: "REST").uppercase())
                views.setTextViewText(R.id.gym_rest_exercise, rest.exerciseName ?: "Next set")
                views.setTextViewText(R.id.gym_rest_skip, if (isOver) "Done" else "Skip")

                val base = chronometerBaseElapsed(endAt, nowWall, SystemClock.elapsedRealtime())
                views.setChronometerCountDown(R.id.gym_rest_chronometer, !isOver)
                views.setChronometer(R.id.gym_rest_chronometer, base, if (isOver) "+%s" else null, true)
                views.setTextColor(
                    R.id.gym_rest_chronometer,
                    ContextCompat.getColor(context, if (isOver) R.color.widget_yellow else R.color.widget_text_primary),
                )

                val active = snapshot.activeRestGroups.toSet()
                val (crop, useBack, _) = selectCrop(active)
                val bmp = WidgetBitmapRenderer.renderPartialAnatomyBg(
                    cropGroups = crop,
                    activeGroups = active,
                    useBackSide = useBack,
                    darkTheme = darkTheme,
                    widthPx = 1080,
                    heightPx = 540,
                    fadeTop = false,
                    regionLoads = snapshot.regionLoads,
                )
                views.setImageViewUri(R.id.gym_vec_bg, WidgetBitmapRenderer.saveBitmapForWidget(context, "gym", bmp))

                val add15Intent = PendingIntent.getBroadcast(
                    context,
                    4302,
                    Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_ADD_15S),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val skipIntent = PendingIntent.getBroadcast(
                    context,
                    4303,
                    Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_SKIP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                views.setOnClickPendingIntent(R.id.gym_rest_add15, add15Intent)
                views.setOnClickPendingIntent(R.id.gym_rest_skip, skipIntent)
            } else {
                views.setViewVisibility(R.id.gym_rest_container, View.GONE)
                views.setViewVisibility(R.id.gym_idle_container, View.VISIBLE)
                views.setTextViewText(R.id.gym_idle_routine, snapshot.nextRoutineName)
                views.setTextViewText(R.id.gym_idle_regions, regionDots(snapshot.nextRoutineRegions, darkTheme))
                views.setTextViewText(R.id.gym_idle_last, lastDoneText(context, snapshot))
                views.setOnClickPendingIntent(R.id.gym_idle_start, openLogIntent)

                val active = snapshot.nextRoutineGroups.toSet()
                val (crop, useBack, _) = selectCrop(active)
                val bmp = WidgetBitmapRenderer.renderPartialAnatomyBg(
                    cropGroups = crop,
                    activeGroups = active,
                    useBackSide = useBack,
                    darkTheme = darkTheme,
                    widthPx = 1080,
                    heightPx = 540,
                    fadeTop = false,
                    regionLoads = snapshot.regionLoads,
                )
                views.setImageViewUri(R.id.gym_vec_bg, WidgetBitmapRenderer.saveBitmapForWidget(context, "gym", bmp))
            }
            return views
        }
    }
}

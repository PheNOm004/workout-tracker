package com.lsing.timego.ui.log

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lsing.timego.MainActivity
import com.lsing.timego.domain.RestTimerState
import com.lsing.timego.domain.endAtMillis
import com.lsing.timego.domain.shouldFireRestAlert
import com.lsing.timego.widget.TimeGoWidgets

/** Shared persistence contract for the active rest timer between [LogViewModel], [RestAlarmReceiver], and widgets. */
object RestTimerPrefs {
    private const val PREFS_NAME = "rest_timer"
    private const val KEY_STARTED_AT = "startedAt"
    private const val KEY_TOTAL = "total"
    private const val KEY_EXERCISE_ID = "exerciseId"
    private const val KEY_EXERCISE_NAME = "exerciseName"
    private const val KEY_SET_LABEL = "setLabel"
    private const val KEY_ALERTED_END_AT = "alertedEndAt"

    data class SavedRest(
        val state: RestTimerState,
        val exerciseId: Long?,
        val exerciseName: String?,
        val setLabel: String?,
        val alertedEndAt: Long,
    )

    @Synchronized
    fun read(context: Context): SavedRest? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        val total = prefs.getInt(KEY_TOTAL, 0)
        if (startedAt <= 0L || total <= 0) return null
        val exerciseId = prefs.getLong(KEY_EXERCISE_ID, -1L).takeIf { it >= 0L }
        val exerciseName = prefs.getString(KEY_EXERCISE_NAME, null)
        val setLabel = prefs.getString(KEY_SET_LABEL, null)
        val alertedEndAt = prefs.getLong(KEY_ALERTED_END_AT, 0L)
        return SavedRest(
            state = RestTimerState(startedAt, total),
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            setLabel = setLabel,
            alertedEndAt = alertedEndAt,
        )
    }

    @Synchronized
    fun write(
        context: Context,
        state: RestTimerState,
        exerciseId: Long?,
        exerciseName: String?,
        setLabel: String?,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_STARTED_AT, state.startedAtMillis)
            .putInt(KEY_TOTAL, state.totalSeconds)
            .putLong(KEY_EXERCISE_ID, exerciseId ?: -1L)
            .putString(KEY_EXERCISE_NAME, exerciseName)
            .putString(KEY_SET_LABEL, setLabel)
            .putLong(KEY_ALERTED_END_AT, 0L)
            .commit()
    }

    @Synchronized
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    fun registerListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(listener)
    }

    /** Atomically claims delivery for [expectedEndAtMillis] so [RestAlarmReceiver] and [LogViewModel] never double-fire. */
    @Synchronized
    fun claimAlert(context: Context, expectedEndAtMillis: Long, nowMillis: Long): SavedRest? {
        val saved = read(context) ?: return null
        val currentEndAt = saved.state.endAtMillis
        if (!shouldFireRestAlert(currentEndAt, expectedEndAtMillis, saved.alertedEndAt, nowMillis)) {
            return null
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_ALERTED_END_AT, currentEndAt)
            .commit()
        return saved.copy(alertedEndAt = currentEndAt)
    }
}

/** End-of-rest alarm scheduling, live lock-screen countdown notification, and foreground haptic alert. */
object RestAlert {
    private const val LEGACY_CHANNEL_ID = "rest_timer"
    private const val LEGACY_ALERT_CHANNEL_ID = "rest_timer_alert"
    private const val LEGACY_ALERT_V2_CHANNEL_ID = "rest_timer_alert_v2"
    private const val LEGACY_ONGOING_CHANNEL_ID = "rest_timer_ongoing"
    private const val ALERT_CHANNEL_ID = "rest_timer_alert_v3"
    private const val ONGOING_CHANNEL_ID = "rest_timer_ongoing_v2"
    private const val NOTIFICATION_ID_FINISHED = 4201
    private const val NOTIFICATION_ID_ONGOING = 4202

    private const val REQ_ALARM = 4210
    private const val REQ_TAP = 4211
    private const val REQ_ADD_15 = 4212
    private const val REQ_SKIP = 4213
    private const val REQ_FINISHED_DELETE = 4214

    private val VIBRATION_PATTERN = longArrayOf(0, 200, 120, 200)

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun exactAlarmSettingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }

    fun schedule(
        context: Context,
        state: RestTimerState,
        exerciseName: String?,
        setLabel: String?,
    ) {
        cancelFinishedNotification(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val alarmIntent = alarmPendingIntent(context, state.endAtMillis)
        alarmManager?.cancel(alarmIntent)
        if (alarmManager != null) {
            if (canScheduleExactAlarms(context)) {
                try {
                    val clockInfo = AlarmManager.AlarmClockInfo(state.endAtMillis, launchLogPendingIntent(context))
                    alarmManager.setAlarmClock(clockInfo, alarmIntent)
                } catch (_: SecurityException) {
                    try {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, state.endAtMillis, alarmIntent)
                    } catch (_: SecurityException) {
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, state.endAtMillis, alarmIntent)
                    }
                }
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, state.endAtMillis, alarmIntent)
            }
        }
        showOngoingCountdown(context, state, exerciseName, setLabel)
    }

    fun cancelAll(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val existing = PendingIntent.getBroadcast(
            context,
            REQ_ALARM,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_REST_FINISHED),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )
        if (existing != null) {
            alarmManager?.cancel(existing)
            existing.cancel()
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIFICATION_ID_ONGOING)
        manager.cancel(NOTIFICATION_ID_FINISHED)
    }

    fun cancelOngoingNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_ONGOING)
    }

    fun cancelFinishedNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID_FINISHED)
    }

    /** Atomically claims and delivers the end-of-rest alert. Returns true if this caller won the claim. */
    fun claimAndDeliverFinished(
        context: Context,
        expectedEndAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        refreshWidgets: Boolean = true,
    ): Boolean {
        val claimed = RestTimerPrefs.claimAlert(context, expectedEndAtMillis, nowMillis) ?: return false
        cancelOngoingNotification(context)

        if (isAppVisibleToUser(context)) {
            vibrateForeground(context)
            playForegroundChime(context)
        } else if (canNotify(context)) {
            postFinishedNotification(context, claimed.exerciseName)
        } else {
            vibrateForeground(context)
        }
        if (refreshWidgets) {
            TimeGoWidgets.refreshRestWidgets(context)
        }
        return true
    }

    private fun showOngoingCountdown(
        context: Context,
        state: RestTimerState,
        exerciseName: String?,
        setLabel: String?,
    ) {
        if (!canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(manager)

        val add15Intent = PendingIntent.getBroadcast(
            context,
            REQ_ADD_15,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_ADD_15S),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val skipIntent = PendingIntent.getBroadcast(
            context,
            REQ_SKIP,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_SKIP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val title = exerciseName?.let { "Rest · $it" } ?: "Resting"
        val body = setLabel ?: "Next set coming up"

        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(state.endAtMillis)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(launchLogPendingIntent(context))
            .addAction(0, "+15s", add15Intent)
            .addAction(0, "Skip", skipIntent)

        if (Build.VERSION.SDK_INT >= 36) {
            runCatching {
                builder.javaClass.getMethod("setRequestPromotedOngoing", Boolean::class.javaPrimitiveType)
                    .invoke(builder, true)
            }
        }
        manager.notify(NOTIFICATION_ID_ONGOING, builder.build())
    }

    private fun postFinishedNotification(context: Context, exerciseName: String?) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(manager)
        val add15Intent = PendingIntent.getBroadcast(
            context,
            REQ_ADD_15,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_ADD_15S),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val doneIntent = PendingIntent.getBroadcast(
            context,
            REQ_SKIP,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_SKIP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val deleteIntent = PendingIntent.getBroadcast(
            context,
            REQ_FINISHED_DELETE,
            Intent(context, RestAlarmReceiver::class.java).setAction(RestAlarmReceiver.ACTION_SKIP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Rest over")
            .setContentText(exerciseName?.let { "Next up: $it" } ?: "Hit your next set")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(launchLogPendingIntent(context))
            .setDeleteIntent(deleteIntent)
            .addAction(0, "+15s", add15Intent)
            .addAction(0, "Done", doneIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID_FINISHED, notification)
    }

    private fun ensureChannels(manager: NotificationManager) {
        manager.deleteNotificationChannel(LEGACY_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_ALERT_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_ALERT_V2_CHANNEL_ID)
        manager.deleteNotificationChannel(LEGACY_ONGOING_CHANNEL_ID)
        if (manager.getNotificationChannel(ALERT_CHANNEL_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val alertChannel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Rest timer alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                enableVibration(true)
                vibrationPattern = VIBRATION_PATTERN
                setSound(soundUri, audioAttrs)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(alertChannel)
        }
        if (manager.getNotificationChannel(ONGOING_CHANNEL_ID) == null) {
            val ongoingChannel = NotificationChannel(
                ONGOING_CHANNEL_ID,
                "Rest countdown",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(ongoingChannel)
        }
    }

    private fun alarmPendingIntent(context: Context, endAtMillis: Long): PendingIntent {
        val intent = Intent(context, RestAlarmReceiver::class.java)
            .setAction(RestAlarmReceiver.ACTION_REST_FINISHED)
            .putExtra(RestAlarmReceiver.EXTRA_END_AT_MILLIS, endAtMillis)
        return PendingIntent.getBroadcast(
            context,
            REQ_ALARM,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun launchLogPendingIntent(context: Context): PendingIntent {
        val launch = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_ROUTE, "log")
        }
        return PendingIntent.getActivity(
            context,
            REQ_TAP,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun vibrateForeground(context: Context) {
        val effect = VibrationEffect.createWaveform(VIBRATION_PATTERN, -1)
        // The attributes overload of vibrate() needs API 33; 31 and 32 take the plain call below.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val vm = context.getSystemService(VibratorManager::class.java) ?: return
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
                .build()
            vm.defaultVibrator.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)?.vibrate(effect)
        }
    }

    private fun playForegroundChime(context: Context) {
        runCatching {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val ringtone = RingtoneManager.getRingtone(context, soundUri) ?: return
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            ringtone.play()
        }
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun isAppVisibleToUser(context: Context): Boolean {
        val processes = context.getSystemService(ActivityManager::class.java)?.runningAppProcesses ?: return false
        val isForeground = processes.any {
            it.processName == context.packageName &&
                it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }
        if (!isForeground) return false
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return (power?.isInteractive != false) && (keyguard?.isKeyguardLocked != true)
    }
}

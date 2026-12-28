package com.lsing.timego.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lsing.timego.MainActivity
import com.lsing.timego.domain.blockStatus
import com.lsing.timego.domain.millisUntilBlockNotification
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Nudges the user once per training block when it is time to rotate accessories. Scheduling is one unique work item
 *  that is replaced whenever the block start or length changes. */
object BlockRotation {
    private const val UNIQUE_WORK = "block_rotation"
    private const val CHANNEL_ID = "block_rotation"
    private const val NOTIFICATION_ID = 4107

    /** Ensures a block-rotation reminder is scheduled without replacing an existing one on every cold launch. */
    suspend fun ensureScheduled(context: Context) = schedule(context, ExistingWorkPolicy.KEEP)

    suspend fun reschedule(context: Context) = schedule(context, ExistingWorkPolicy.REPLACE)

    private suspend fun schedule(context: Context, policy: ExistingWorkPolicy) {
        val settings = SettingsRepository(context)
        val start = settings.blockStartEpochDay.first() ?: return
        val weeks = settings.blockLengthWeeks.first()
        val delay = millisUntilBlockNotification(
            startEpochDay = start,
            lengthWeeks = weeks,
            todayEpochDay = LocalDate.now().toEpochDay(),
            millisIntoDay = LocalTime.now().toNanoOfDay() / 1_000_000,
        )
        val request = OneTimeWorkRequestBuilder<BlockRotationWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK, policy, request)
    }

    internal fun notifyIfDue(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Training blocks", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val granted = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time to rotate accessories")
            .setContentText("Your training block is up. Open Programs to see the swap options.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

class BlockRotationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext)
        val start = settings.blockStartEpochDay.first() ?: return Result.success()
        val status = blockStatus(start, settings.blockLengthWeeks.first(), LocalDate.now().toEpochDay())
        if (!status.due) {
            BlockRotation.reschedule(applicationContext)
            return Result.success()
        }
        if (settings.blockNotifiedForStart.first() != start) {
            BlockRotation.notifyIfDue(applicationContext)
            settings.markBlockNotified(start)
        }
        return Result.success()
    }
}

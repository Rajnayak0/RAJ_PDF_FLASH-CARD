package com.raj.pdfflashcards.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.raj.pdfflashcards.MainActivity
import com.raj.pdfflashcards.R
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.preferences.AppPreferences
import com.raj.pdfflashcards.data.preferences.SettingsDataStore
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val ACTION_DAILY_ALARM = "com.raj.pdfflashcards.ACTION_DAILY_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.raj.pdfflashcards.ACTION_SNOOZE_ALARM"
    const val ACTION_ACTION_SNOOZE = "com.raj.pdfflashcards.ACTION_SNOOZE_CLICK"
    const val ACTION_ACTION_DISMISS = "com.raj.pdfflashcards.ACTION_DISMISS_CLICK"
    const val EXTRA_OPEN_DUE_STUDY = "open_due_study"
    const val EXTRA_NOTIFICATION_ID = "notification_id"

    private const val DAILY_REQ_CODE = 4101
    private const val SNOOZE_REQ_CODE = 4102
    const val NOTIF_ID_DAILY = 7101
    const val NOTIF_ID_MOTION = 7102
    private const val WORK_NAME = "raj_pdf_reminder_periodic_check"

    fun scheduleFromPreferences(context: Context, prefs: AppPreferences) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_DAILY_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!prefs.reminderEnabled) {
            alarmManager.cancel(pi)
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            return
        }

        val nextTriggerMs = computeNextTriggerMillis(prefs.reminderHour, prefs.reminderMinute, prefs.reminderDaysMask)
        if (nextTriggerMs != null) {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMs, pi)
            }
        }

        val intervalHours = if (prefs.additionalReminderFreqHours > 0) {
            prefs.additionalReminderFreqHours.toLong().coerceAtLeast(1L)
        } else {
            12L
        }
        val workRequest = PeriodicWorkRequestBuilder<ReminderCheckWorker>(intervalHours, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
    }

    fun scheduleSnooze(context: Context, minutes: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SNOOZE_ALARM
        }
        val pi = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + minutes.coerceAtLeast(1) * 60_000L
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun computeNextTriggerMillis(hour: Int, minute: Int, daysMask: Int): Long? {
        if (daysMask == 0) return null
        val now = Calendar.getInstance()
        for (offsetDays in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offsetDays)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.timeInMillis <= now.timeInMillis + 1000L) continue
            // Calendar.DAY_OF_WEEK: Sun=1, Mon=2 .. Sat=7 -> convert to Mon=0..Sun=6
            val dowBit = when (candidate.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            if ((daysMask and (1 shl dowBit)) != 0) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    fun showReminderNotification(
        context: Context,
        dueCount: Int,
        isMotionTriggered: Boolean,
        soundUriString: String?,
        vibrate: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        NotificationChannels.createAll(context)
        val channelId = if (isMotionTriggered) {
            NotificationChannels.CHANNEL_MOTION_REMINDERS
        } else {
            NotificationChannels.CHANNEL_DAILY_REMINDERS
        }
        val notifId = if (isMotionTriggered) NOTIF_ID_MOTION else NOTIF_ID_DAILY

        val openStudyIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DUE_STUDY, true)
        }
        val studyPendingIntent = PendingIntent.getActivity(
            context,
            5101,
            openStudyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_ACTION_SNOOZE
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            5102 + notifId,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_ACTION_DISMISS
            putExtra(EXTRA_NOTIFICATION_ID, notifId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            5103 + notifId,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isMotionTriggered) {
            "Phone pickup detected — Quick revision?"
        } else {
            "Your daily revision is waiting!"
        }
        val body = if (dueCount > 0) {
            "$dueCount flashcards are ready today. Complete your study target."
        } else {
            "Keep your streak alive with a quick flashcard review!"
        }

        val soundUri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(studyPendingIntent)
            .setSound(soundUri)
            .addAction(0, "STUDY NOW", studyPendingIntent)
            .addAction(0, "SNOOZE", snoozePendingIntent)
            .addAction(0, "DISMISS", dismissPendingIntent)

        if (vibrate) {
            builder.setVibrate(longArrayOf(0, 220, 120, 220))
            triggerVibration(context)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, builder.build())
    }

    private fun triggerVibration(context: Context) {
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(effect)
            }
        }
    }
}

class ReminderCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = SettingsDataStore(applicationContext).preferencesFlow.first()
        if (!prefs.reminderEnabled) return Result.success()

        // Ensure alarm stays scheduled
        ReminderScheduler.scheduleFromPreferences(applicationContext, prefs)

        if (prefs.additionalReminderFreqHours > 0) {
            val db = AppDatabase.getInstance(applicationContext)
            val cards = db.flashcardDao().getAllActiveCards()
            val todayEnd = SpacedRepetitionEngine.endOfDayMillis()
            val due = cards.count { it.nextReviewAt in 1..todayEnd || it.reviewCount == 0 }
            if (due > 0) {
                ReminderScheduler.showReminderNotification(
                    context = applicationContext,
                    dueCount = due,
                    isMotionTriggered = false,
                    soundUriString = prefs.reminderSoundUri,
                    vibrate = prefs.reminderVibrate
                )
            }
        }
        return Result.success()
    }
}

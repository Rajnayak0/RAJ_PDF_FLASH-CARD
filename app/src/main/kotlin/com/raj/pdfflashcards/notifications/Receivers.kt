package com.raj.pdfflashcards.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.preferences.SettingsDataStore
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = SettingsDataStore(context).preferencesFlow.first()
                when (action) {
                    ReminderScheduler.ACTION_DAILY_ALARM,
                    ReminderScheduler.ACTION_SNOOZE_ALARM -> {
                        val db = AppDatabase.getInstance(context)
                        val cards = db.flashcardDao().getAllActiveCards()
                        val todayEnd = SpacedRepetitionEngine.endOfDayMillis()
                        val dueCount = cards.count { it.nextReviewAt in 1..todayEnd || it.reviewCount == 0 }
                        ReminderScheduler.showReminderNotification(
                            context = context,
                            dueCount = dueCount,
                            isMotionTriggered = false,
                            soundUriString = prefs.reminderSoundUri,
                            vibrate = prefs.reminderVibrate
                        )
                        if (action == ReminderScheduler.ACTION_DAILY_ALARM) {
                            ReminderScheduler.scheduleFromPreferences(context, prefs)
                        }
                    }

                    ReminderScheduler.ACTION_ACTION_SNOOZE -> {
                        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, ReminderScheduler.NOTIF_ID_DAILY)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(notifId)
                        ReminderScheduler.scheduleSnooze(context, prefs.snoozeMinutes)
                    }

                    ReminderScheduler.ACTION_ACTION_DISMISS -> {
                        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, ReminderScheduler.NOTIF_ID_DAILY)
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.cancel(notifId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = SettingsDataStore(context).preferencesFlow.first()
                    ReminderScheduler.scheduleFromPreferences(context, prefs)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

package com.raj.pdfflashcards.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    const val CHANNEL_DAILY_REMINDERS = "daily_reminders"
    const val CHANNEL_MOTION_REMINDERS = "motion_reminders"
    const val CHANNEL_MOTION_FOREGROUND = "motion_foreground"
    const val CHANNEL_STUDY_TIMER = "study_timer"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val daily = NotificationChannel(
            CHANNEL_DAILY_REMINDERS,
            "Daily Study Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Scheduled daily notifications for due flashcards and exam targets."
            enableVibration(true)
        }

        val motion = NotificationChannel(
            CHANNEL_MOTION_REMINDERS,
            "Motion Study Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Triggered when phone pickup/movement is detected during active monitoring."
            enableVibration(true)
        }

        val motionFg = NotificationChannel(
            CHANNEL_MOTION_FOREGROUND,
            "Motion Monitoring Session",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Visible ongoing indicator while motion-triggered reminder monitoring is active."
            setShowBadge(false)
        }

        val timer = NotificationChannel(
            CHANNEL_STUDY_TIMER,
            "Focus Timer",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when Pomodoro or study break timers complete."
        }

        nm.createNotificationChannels(listOf(daily, motion, motionFg, timer))
    }
}

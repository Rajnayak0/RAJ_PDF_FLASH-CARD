package com.raj.pdfflashcards.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.raj.pdfflashcards.MainActivity
import com.raj.pdfflashcards.R
import com.raj.pdfflashcards.RajPdfFlashcardsApp
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.preferences.SettingsDataStore
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class MotionDetector(
    private val context: Context,
    private val onSignificantMotion: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var gravity = floatArrayOf(0f, 0f, SensorManager.GRAVITY_EARTH)
    private var sensitivity: Float = 0.55f
    private var cooldownMs: Long = 30 * 60_000L
    private var lastTriggerMs: Long = 0L
    private var registered = false

    fun updateConfig(sensitivity: Float, cooldownMinutes: Int, lastTriggerMs: Long) {
        this.sensitivity = sensitivity.coerceIn(0.1f, 1.0f)
        this.cooldownMs = cooldownMinutes.coerceAtLeast(1) * 60_000L
        if (lastTriggerMs > this.lastTriggerMs) {
            this.lastTriggerMs = lastTriggerMs
        }
    }

    fun start(): Boolean {
        if (registered || accelerometer == null) return registered
        registered = sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        return registered
    }

    fun stop() {
        if (registered) {
            sensorManager.unregisterListener(this)
            registered = false
        }
    }

    fun isSensorAvailable(): Boolean = accelerometer != null

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val alpha = 0.8f
        gravity[0] = alpha * gravity[0] + (1 - alpha) * event.values[0]
        gravity[1] = alpha * gravity[1] + (1 - alpha) * event.values[1]
        gravity[2] = alpha * gravity[2] + (1 - alpha) * event.values[2]

        val lx = event.values[0] - gravity[0]
        val ly = event.values[1] - gravity[1]
        val lz = event.values[2] - gravity[2]
        val linearMagnitude = sqrt(lx * lx + ly * ly + lz * lz)

        // Higher sensitivity -> lower threshold (1.0 -> 1.3 m/s^2, 0.1 -> 4.8 m/s^2)
        val threshold = 5.2f - (sensitivity * 3.9f)
        val now = System.currentTimeMillis()
        if (linearMagnitude >= threshold && (now - lastTriggerMs) >= cooldownMs) {
            lastTriggerMs = now
            onSignificantMotion()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

/**
 * Android-compliant user-started foreground service for motion-triggered study reminders.
 * Clearly shows an ongoing notification and stops cleanly when disabled.
 */
class MotionReminderService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var detector: MotionDetector
    private lateinit var dataStore: SettingsDataStore

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        dataStore = SettingsDataStore(this)
        detector = MotionDetector(this) {
            handleMotionEvent()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            detector.stop()
            scope.launch { dataStore.updateMotionSettings(enabled = false) }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            6101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            6102,
            Intent(this, MotionReminderService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, NotificationChannels.CHANNEL_MOTION_FOREGROUND)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Motion Study Reminder Active")
            .setContentText("Detects phone pickup to nudge your revision. Tap Stop to save battery.")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "STOP", stopIntent)
            .build()

        startForeground(FG_NOTIF_ID, notification)
        detector.start()

        scope.launch {
            dataStore.preferencesFlow.collectLatest { prefs ->
                if (!prefs.motionReminderEnabled) {
                    detector.stop()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    detector.updateConfig(
                        sensitivity = prefs.motionSensitivity,
                        cooldownMinutes = prefs.motionCooldownMinutes,
                        lastTriggerMs = prefs.lastMotionTriggerMs
                    )
                }
            }
        }

        return START_STICKY
    }

    private fun handleMotionEvent() {
        scope.launch {
            triggerIfAllowed()
        }
    }

    private suspend fun triggerIfAllowed() {
        val app = applicationContext as? RajPdfFlashcardsApp ?: return
        if (app.repository.isActivelyStudying.get()) return
        val prefs = dataStore.preferencesFlow.firstOrNull() ?: return

        if (!prefs.motionReminderEnabled) return
        val now = System.currentTimeMillis()
        val cooldownMs = prefs.motionCooldownMinutes * 60_000L
        if (now - prefs.lastMotionTriggerMs < cooldownMs) return

        val db = AppDatabase.getInstance(this)
        val cards = db.flashcardDao().getAllActiveCards()
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(now)
        val due = cards.count { it.nextReviewAt in 1..todayEnd || it.reviewCount == 0 }
        if (due > 0) {
            dataStore.updateMotionSettings(lastTriggerMs = now)
            ReminderScheduler.showReminderNotification(
                context = this,
                dueCount = due,
                isMotionTriggered = true,
                soundUriString = prefs.reminderSoundUri,
                vibrate = prefs.reminderVibrate
            )
        }
    }

    override fun onDestroy() {
        detector.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.raj.pdfflashcards.ACTION_STOP_MOTION"
        private const val FG_NOTIF_ID = 7201

        fun start(context: Context) {
            val intent = Intent(context, MotionReminderService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MotionReminderService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}

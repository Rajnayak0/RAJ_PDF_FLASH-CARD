package com.raj.pdfflashcards.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.raj.pdfflashcards.domain.model.ColorThemePreset
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "raj_pdf_flashcards_prefs")

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: ColorThemePreset = ColorThemePreset.VIBRANT_PURPLE,
    val cardAnimationsEnabled: Boolean = true,
    val reducedAnimations: Boolean = false,
    val fontScale: Float = 1.0f,

    val defaultStudyMode: StudyMode = StudyMode.NORMAL,
    val dailyNewLimit: Int = 25,
    val dailyReviewLimit: Int = 100,
    val dailyCapacityMinutes: Int = 45,
    val swipeLeftAction: ReviewRating = ReviewRating.AGAIN,
    val swipeUpAction: ReviewRating = ReviewRating.HARD,
    val swipeRightAction: ReviewRating = ReviewRating.GOOD,
    val swipeDownAction: ReviewRating = ReviewRating.EASY,
    val defaultRepeatCount: Int = 1,
    val maxExtraRepetitions: Int = 10,
    val schedulerAlgorithm: SchedulerAlgorithm = SchedulerAlgorithm.FSRS,

    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val reminderDaysMask: Int = 0b1111111,
    val reminderSoundUri: String? = null,
    val reminderVibrate: Boolean = true,
    val snoozeMinutes: Int = 15,
    val additionalReminderFreqHours: Int = 0,

    val motionReminderEnabled: Boolean = false,
    val motionSensitivity: Float = 0.55f,
    val motionCooldownMinutes: Int = 30,
    val lastMotionTriggerMs: Long = 0L,

    val firstDayOfWeek: Int = 1, // 1=Mon, 7=Sun
    val dateFormatPattern: String = "dd MMM yyyy",
    val languageCode: String = "en",
    val lastStudiedDeckId: Long = -1L,
    val lastStudyMode: StudyMode = StudyMode.NORMAL
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val CARD_ANIMATIONS = booleanPreferencesKey("card_animations")
        val REDUCED_ANIMATIONS = booleanPreferencesKey("reduced_animations")
        val FONT_SCALE = floatPreferencesKey("font_scale")

        val DEFAULT_STUDY_MODE = stringPreferencesKey("default_study_mode")
        val DAILY_NEW_LIMIT = intPreferencesKey("daily_new_limit")
        val DAILY_REVIEW_LIMIT = intPreferencesKey("daily_review_limit")
        val DAILY_CAPACITY_MINUTES = intPreferencesKey("daily_capacity_minutes")
        val SWIPE_LEFT = stringPreferencesKey("swipe_left")
        val SWIPE_UP = stringPreferencesKey("swipe_up")
        val SWIPE_RIGHT = stringPreferencesKey("swipe_right")
        val SWIPE_DOWN = stringPreferencesKey("swipe_down")
        val DEFAULT_REPEAT_COUNT = intPreferencesKey("default_repeat_count")
        val MAX_EXTRA_REPS = intPreferencesKey("max_extra_reps")
        val SCHEDULER_ALGORITHM = stringPreferencesKey("scheduler_algorithm")

        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_DAYS_MASK = intPreferencesKey("reminder_days_mask")
        val REMINDER_SOUND_URI = stringPreferencesKey("reminder_sound_uri")
        val REMINDER_VIBRATE = booleanPreferencesKey("reminder_vibrate")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val ADDITIONAL_FREQ_HOURS = intPreferencesKey("additional_freq_hours")

        val MOTION_REMINDER_ENABLED = booleanPreferencesKey("motion_reminder_enabled")
        val MOTION_SENSITIVITY = floatPreferencesKey("motion_sensitivity")
        val MOTION_COOLDOWN_MINUTES = intPreferencesKey("motion_cooldown_minutes")
        val LAST_MOTION_TRIGGER_MS = longPreferencesKey("last_motion_trigger_ms")

        val FIRST_DAY_OF_WEEK = intPreferencesKey("first_day_of_week")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val LAST_STUDIED_DECK_ID = longPreferencesKey("last_studied_deck_id")
        val LAST_STUDY_MODE = stringPreferencesKey("last_study_mode")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeMode = enumOrDefault(prefs[Keys.THEME_MODE], ThemeMode.SYSTEM),
            colorTheme = enumOrDefault(prefs[Keys.COLOR_THEME], ColorThemePreset.VIBRANT_PURPLE),
            cardAnimationsEnabled = prefs[Keys.CARD_ANIMATIONS] ?: true,
            reducedAnimations = prefs[Keys.REDUCED_ANIMATIONS] ?: false,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,

            defaultStudyMode = enumOrDefault(prefs[Keys.DEFAULT_STUDY_MODE], StudyMode.NORMAL),
            dailyNewLimit = prefs[Keys.DAILY_NEW_LIMIT] ?: 25,
            dailyReviewLimit = prefs[Keys.DAILY_REVIEW_LIMIT] ?: 100,
            dailyCapacityMinutes = prefs[Keys.DAILY_CAPACITY_MINUTES] ?: 45,
            swipeLeftAction = enumOrDefault(prefs[Keys.SWIPE_LEFT], ReviewRating.AGAIN),
            swipeUpAction = enumOrDefault(prefs[Keys.SWIPE_UP], ReviewRating.HARD),
            swipeRightAction = enumOrDefault(prefs[Keys.SWIPE_RIGHT], ReviewRating.GOOD),
            swipeDownAction = enumOrDefault(prefs[Keys.SWIPE_DOWN], ReviewRating.EASY),
            defaultRepeatCount = prefs[Keys.DEFAULT_REPEAT_COUNT] ?: 1,
            maxExtraRepetitions = prefs[Keys.MAX_EXTRA_REPS] ?: 10,
            schedulerAlgorithm = enumOrDefault(prefs[Keys.SCHEDULER_ALGORITHM], SchedulerAlgorithm.FSRS),

            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 19,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            reminderDaysMask = prefs[Keys.REMINDER_DAYS_MASK] ?: 0b1111111,
            reminderSoundUri = prefs[Keys.REMINDER_SOUND_URI],
            reminderVibrate = prefs[Keys.REMINDER_VIBRATE] ?: true,
            snoozeMinutes = prefs[Keys.SNOOZE_MINUTES] ?: 15,
            additionalReminderFreqHours = prefs[Keys.ADDITIONAL_FREQ_HOURS] ?: 0,

            motionReminderEnabled = prefs[Keys.MOTION_REMINDER_ENABLED] ?: false,
            motionSensitivity = prefs[Keys.MOTION_SENSITIVITY] ?: 0.55f,
            motionCooldownMinutes = prefs[Keys.MOTION_COOLDOWN_MINUTES] ?: 30,
            lastMotionTriggerMs = prefs[Keys.LAST_MOTION_TRIGGER_MS] ?: 0L,

            firstDayOfWeek = prefs[Keys.FIRST_DAY_OF_WEEK] ?: 1,
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd MMM yyyy",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            lastStudiedDeckId = prefs[Keys.LAST_STUDIED_DECK_ID] ?: -1L,
            lastStudyMode = enumOrDefault(prefs[Keys.LAST_STUDY_MODE], StudyMode.NORMAL)
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateAppearance(
        themeMode: ThemeMode? = null,
        colorTheme: ColorThemePreset? = null,
        cardAnimations: Boolean? = null,
        reducedAnimations: Boolean? = null,
        fontScale: Float? = null
    ) {
        context.dataStore.edit { p ->
            themeMode?.let { p[Keys.THEME_MODE] = it.name }
            colorTheme?.let { p[Keys.COLOR_THEME] = it.name }
            cardAnimations?.let { p[Keys.CARD_ANIMATIONS] = it }
            reducedAnimations?.let { p[Keys.REDUCED_ANIMATIONS] = it }
            fontScale?.let { p[Keys.FONT_SCALE] = it.coerceIn(0.85f, 1.4f) }
        }
    }

    suspend fun updateStudySettings(
        defaultStudyMode: StudyMode? = null,
        dailyNewLimit: Int? = null,
        dailyReviewLimit: Int? = null,
        dailyCapacityMinutes: Int? = null,
        swipeLeft: ReviewRating? = null,
        swipeUp: ReviewRating? = null,
        swipeRight: ReviewRating? = null,
        swipeDown: ReviewRating? = null,
        defaultRepeatCount: Int? = null,
        maxExtraRepetitions: Int? = null,
        algorithm: SchedulerAlgorithm? = null
    ) {
        context.dataStore.edit { p ->
            defaultStudyMode?.let { p[Keys.DEFAULT_STUDY_MODE] = it.name }
            dailyNewLimit?.let { p[Keys.DAILY_NEW_LIMIT] = it.coerceIn(1, 500) }
            dailyReviewLimit?.let { p[Keys.DAILY_REVIEW_LIMIT] = it.coerceIn(5, 1000) }
            dailyCapacityMinutes?.let { p[Keys.DAILY_CAPACITY_MINUTES] = it.coerceIn(5, 600) }
            swipeLeft?.let { p[Keys.SWIPE_LEFT] = it.name }
            swipeUp?.let { p[Keys.SWIPE_UP] = it.name }
            swipeRight?.let { p[Keys.SWIPE_RIGHT] = it.name }
            swipeDown?.let { p[Keys.SWIPE_DOWN] = it.name }
            defaultRepeatCount?.let { p[Keys.DEFAULT_REPEAT_COUNT] = it.coerceIn(1, 10) }
            maxExtraRepetitions?.let { p[Keys.MAX_EXTRA_REPS] = it.coerceIn(1, 50) }
            algorithm?.let { p[Keys.SCHEDULER_ALGORITHM] = it.name }
        }
    }

    suspend fun updateReminderSettings(
        enabled: Boolean? = null,
        hour: Int? = null,
        minute: Int? = null,
        daysMask: Int? = null,
        soundUri: String? = null,
        clearSoundUri: Boolean = false,
        vibrate: Boolean? = null,
        snoozeMinutes: Int? = null,
        additionalFreqHours: Int? = null
    ) {
        context.dataStore.edit { p ->
            enabled?.let { p[Keys.REMINDER_ENABLED] = it }
            hour?.let { p[Keys.REMINDER_HOUR] = it.coerceIn(0, 23) }
            minute?.let { p[Keys.REMINDER_MINUTE] = it.coerceIn(0, 59) }
            daysMask?.let { p[Keys.REMINDER_DAYS_MASK] = it }
            if (clearSoundUri) {
                p.remove(Keys.REMINDER_SOUND_URI)
            } else if (soundUri != null) {
                p[Keys.REMINDER_SOUND_URI] = soundUri
            }
            vibrate?.let { p[Keys.REMINDER_VIBRATE] = it }
            snoozeMinutes?.let { p[Keys.SNOOZE_MINUTES] = it.coerceIn(5, 120) }
            additionalFreqHours?.let { p[Keys.ADDITIONAL_FREQ_HOURS] = it.coerceIn(0, 12) }
        }
    }

    suspend fun updateMotionSettings(
        enabled: Boolean? = null,
        sensitivity: Float? = null,
        cooldownMinutes: Int? = null,
        lastTriggerMs: Long? = null
    ) {
        context.dataStore.edit { p ->
            enabled?.let { p[Keys.MOTION_REMINDER_ENABLED] = it }
            sensitivity?.let { p[Keys.MOTION_SENSITIVITY] = it.coerceIn(0.1f, 1.0f) }
            cooldownMinutes?.let { p[Keys.MOTION_COOLDOWN_MINUTES] = it.coerceIn(1, 240) }
            lastTriggerMs?.let { p[Keys.LAST_MOTION_TRIGGER_MS] = it }
        }
    }

    suspend fun updateGeneralSettings(
        firstDayOfWeek: Int? = null,
        dateFormatPattern: String? = null,
        languageCode: String? = null
    ) {
        context.dataStore.edit { p ->
            firstDayOfWeek?.let { p[Keys.FIRST_DAY_OF_WEEK] = it }
            dateFormatPattern?.let { p[Keys.DATE_FORMAT] = it }
            languageCode?.let { p[Keys.LANGUAGE_CODE] = it }
        }
    }

    suspend fun saveLastSession(deckId: Long, mode: StudyMode) {
        context.dataStore.edit { p ->
            p[Keys.LAST_STUDIED_DECK_ID] = deckId
            p[Keys.LAST_STUDY_MODE] = mode.name
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}

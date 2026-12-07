package com.raj.pdfflashcards.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.raj.pdfflashcards.data.local.dao.AchievementDao
import com.raj.pdfflashcards.data.local.dao.DailyPlanDao
import com.raj.pdfflashcards.data.local.dao.DeckDao
import com.raj.pdfflashcards.data.local.dao.FlashcardDao
import com.raj.pdfflashcards.data.local.dao.ImageAssetDao
import com.raj.pdfflashcards.data.local.dao.PdfDocumentDao
import com.raj.pdfflashcards.data.local.dao.ReminderDao
import com.raj.pdfflashcards.data.local.dao.ReviewDao
import com.raj.pdfflashcards.data.local.dao.StudySessionDao
import com.raj.pdfflashcards.data.local.dao.TagDao
import com.raj.pdfflashcards.data.local.dao.UserSettingsDao
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DailyPlanEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.ImageAssetEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.ReminderEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.data.local.entity.StudySessionEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        DeckEntity::class,
        PdfDocumentEntity::class,
        FlashcardEntity::class,
        ImageAssetEntity::class,
        TagEntity::class,
        FlashcardTagCrossRef::class,
        ReviewHistoryEntity::class,
        StudySessionEntity::class,
        DailyPlanEntity::class,
        ReminderEntity::class,
        AchievementEntity::class,
        UserSettingsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deckDao(): DeckDao
    abstract fun pdfDocumentDao(): PdfDocumentDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun imageAssetDao(): ImageAssetDao
    abstract fun tagDao(): TagDao
    abstract fun reviewDao(): ReviewDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun dailyPlanDao(): DailyPlanDao
    abstract fun reminderDao(): ReminderDao
    abstract fun achievementDao(): AchievementDao
    abstract fun userSettingsDao(): UserSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "raj_pdf_flashcards.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        suspend fun seedInitialData(db: AppDatabase) {
            db.userSettingsDao().upsert(UserSettingsEntity())
            if (db.reminderDao().getPrimaryReminder() == null) {
                db.reminderDao().upsertReminder(
                    ReminderEntity(
                        id = 1,
                        title = "Daily Revision Reminder",
                        hour = 19,
                        minute = 0,
                        daysOfWeekMask = 0b1111111,
                        isEnabled = true,
                        vibrate = true,
                        snoozeMinutes = 15
                    )
                )
            }
            val defaultTags = listOf(
                TagEntity(name = "Important", colorHex = 0xFFFF65A5),
                TagEntity(name = "Formula", colorHex = 0xFF7657F6),
                TagEntity(name = "Revision", colorHex = 0xFF3887FF),
                TagEntity(name = "Difficult", colorHex = 0xFFFF9D45),
                TagEntity(name = "Diagram", colorHex = 0xFF20C8D7),
                TagEntity(name = "Exam Prep", colorHex = 0xFF37C98B)
            )
            defaultTags.forEach { db.tagDao().insertTag(it) }

            val defaultAchievements = listOf(
                AchievementEntity(
                    achievementKey = "first_pdf",
                    title = "First PDF Imported",
                    description = "Import your first PDF document into flashcards.",
                    badgeIcon = "picture_as_pdf",
                    targetValue = 1
                ),
                AchievementEntity(
                    achievementKey = "reviews_100",
                    title = "Century Scholar",
                    description = "Complete 100 flashcard reviews.",
                    badgeIcon = "bolt",
                    targetValue = 100
                ),
                AchievementEntity(
                    achievementKey = "streak_7",
                    title = "7-Day Streak",
                    description = "Study every day for 7 consecutive days.",
                    badgeIcon = "local_fire_department",
                    targetValue = 7
                ),
                AchievementEntity(
                    achievementKey = "reviews_500",
                    title = "Memory Master",
                    description = "Complete 500 flashcard reviews.",
                    badgeIcon = "workspace_premium",
                    targetValue = 500
                ),
                AchievementEntity(
                    achievementKey = "target_completed",
                    title = "Target Conquered",
                    description = "Complete all first exposures for a deck with a target date.",
                    badgeIcon = "emoji_events",
                    targetValue = 1
                ),
                AchievementEntity(
                    achievementKey = "minutes_1000",
                    title = "Deep Focus 1000",
                    description = "Accumulate 1,000 minutes of focused study.",
                    badgeIcon = "timer",
                    targetValue = 1000
                )
            )
            db.achievementDao().insertAll(defaultAchievements)
        }
    }
}

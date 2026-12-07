package com.raj.pdfflashcards.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.StudyMode
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subject: String = "",
    val coverImagePath: String? = null,
    val importance: ImportanceLevel = ImportanceLevel.NORMAL,
    val targetDateEpochDay: Long? = null,
    val dailyNewLimit: Int? = null,
    val dailyMinutesTarget: Int? = null,
    val notificationEnabled: Boolean = true,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "pdf_documents",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("deckId"), Index("sha256Hash")]
)
data class PdfDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val fileName: String,
    val filePath: String,
    val sha256Hash: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val importedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "flashcards",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceDocumentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("deckId"),
        Index("sourceDocumentId"),
        Index("nextReviewAt"),
        Index("memorizationStatus"),
        Index("importance")
    ]
)
data class FlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val cardType: CardType = CardType.PDF_PAGE,
    val sourceDocumentId: Long? = null,
    val sourceDocumentName: String = "",
    val sourcePageNumber: Int = 1,
    val imageFilePath: String,
    val aspectRatio: Float = 0.707f,
    val extractedText: String = "",
    val ocrText: String = "",
    val isOcrGenerated: Boolean = false,
    val ocrReportedIncorrect: Boolean = false,
    val personalNotes: String = "",
    val importance: ImportanceLevel = ImportanceLevel.NORMAL,
    val targetDateEpochDay: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val firstStudiedAt: Long? = null,
    val lastReviewedAt: Long? = null,
    val nextReviewAt: Long = 0L, // Epoch millis; 0 means unscheduled/new
    val reviewCount: Int = 0,
    val forgottenCount: Int = 0,
    val successfulCount: Int = 0,
    val difficulty: Double = 5.0, // FSRS D in [1..10], or SM-2 ease proxy
    val stability: Double = 1.0,  // FSRS stability in days, or SM-2 ease factor
    val intervalDays: Double = 0.0,
    val consecutiveSuccess: Int = 0,
    val extraRepetitionsRemaining: Int = 0,
    val memorizationStatus: MemorizationStatus = MemorizationStatus.NEW,
    val isSuspended: Boolean = false,
    val isBookmarked: Boolean = false,
    val isFormula: Boolean = false
)

@Serializable
@Entity(
    tableName = "image_assets",
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PdfDocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("deckId"), Index("documentId"), Index("flashcardId")]
)
data class ImageAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long,
    val documentId: Long? = null,
    val flashcardId: Long? = null,
    val pageNumber: Int = 1,
    val filePath: String,
    val width: Int = 0,
    val height: Int = 0,
    val byteSize: Long = 0L,
    val assetType: String = "EXTRACTED", // EXTRACTED, IMPORTED, CROPPED
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long = 0xFF7657F6
)

@Serializable
@Entity(
    tableName = "flashcard_tag_cross_ref",
    primaryKeys = ["flashcardId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = FlashcardEntity::class,
            parentColumns = ["id"],
            childColumns = ["flashcardId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("flashcardId"), Index("tagId")]
)
data class FlashcardTagCrossRef(
    val flashcardId: Long,
    val tagId: Long
)

data class FlashcardWithTags(
    @Embedded val flashcard: FlashcardEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = FlashcardTagCrossRef::class,
            parentColumn = "flashcardId",
            entityColumn = "tagId"
        )
    )
    val tags: List<TagEntity>
)

@Serializable
@Entity(
    tableName = "review_history",
    foreignKeys = [
        ForeignKey(
            entity = FlashcardEntity::class,
            parentColumns = ["id"],
            childColumns = ["flashcardId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("flashcardId"), Index("sessionId"), Index("reviewedAt")]
)
data class ReviewHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val flashcardId: Long,
    val sessionId: Long? = null,
    val rating: ReviewRating,
    val reviewedAt: Long = System.currentTimeMillis(),
    val intervalBeforeDays: Double = 0.0,
    val intervalAfterDays: Double = 0.0,
    val responseTimeMs: Long = 0L,
    val wasExtraRep: Boolean = false
)

@Serializable
@Entity(
    tableName = "study_sessions",
    indices = [Index("startTimeMs"), Index("deckId")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deckId: Long? = null,
    val studyMode: StudyMode = StudyMode.NORMAL,
    val startTimeMs: Long = System.currentTimeMillis(),
    val endTimeMs: Long? = null,
    val durationMs: Long = 0L,
    val cardsViewed: Int = 0,
    val cardsReviewed: Int = 0,
    val rememberedCount: Int = 0,
    val hardCount: Int = 0,
    val forgottenCount: Int = 0,
    val extraRepsCount: Int = 0,
    val newCardsCompleted: Int = 0,
    val revisionCardsCompleted: Int = 0
)

@Serializable
@Entity(tableName = "daily_plans")
data class DailyPlanEntity(
    @PrimaryKey val dateEpochDay: Long,
    val plannedNewCount: Int = 0,
    val plannedRevisionCount: Int = 0,
    val plannedOverdueCount: Int = 0,
    val plannedImportantCount: Int = 0,
    val capacityCards: Int = 50,
    val capacityMinutes: Int = 45,
    val postponedCardIdsCsv: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "Daily Study Reminder",
    val hour: Int = 19,
    val minute: Int = 0,
    val daysOfWeekMask: Int = 0b1111111, // Mon..Sun bitmask
    val isEnabled: Boolean = true,
    val soundUri: String? = null,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 15,
    val additionalFrequencyHours: Int = 0,
    val motionReminderEnabled: Boolean = false
)

@Serializable
@Entity(
    tableName = "achievements",
    indices = [Index(value = ["achievementKey"], unique = true)]
)
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val achievementKey: String,
    val title: String,
    val description: String,
    val badgeIcon: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val unlockedAt: Long? = null
)

@Serializable
@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val dailyNewLimit: Int = 25,
    val dailyReviewLimit: Int = 100,
    val dailyCapacityMinutes: Int = 45,
    val maxExtraRepetitions: Int = 10,
    val defaultRepeatCount: Int = 1,
    val useFsrs: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

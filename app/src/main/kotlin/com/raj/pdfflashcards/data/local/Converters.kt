package com.raj.pdfflashcards.data.local

import androidx.room.TypeConverter
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.StudyMode

class Converters {
    @TypeConverter
    fun fromImportance(value: ImportanceLevel): Int = value.level

    @TypeConverter
    fun toImportance(value: Int): ImportanceLevel = ImportanceLevel.fromLevel(value)

    @TypeConverter
    fun fromCardType(value: CardType): String = value.name

    @TypeConverter
    fun toCardType(value: String): CardType =
        runCatching { CardType.valueOf(value) }.getOrDefault(CardType.PDF_PAGE)

    @TypeConverter
    fun fromMemorizationStatus(value: MemorizationStatus): String = value.name

    @TypeConverter
    fun toMemorizationStatus(value: String): MemorizationStatus =
        runCatching { MemorizationStatus.valueOf(value) }.getOrDefault(MemorizationStatus.NEW)

    @TypeConverter
    fun fromReviewRating(value: ReviewRating): String = value.name

    @TypeConverter
    fun toReviewRating(value: String): ReviewRating =
        runCatching { ReviewRating.valueOf(value) }.getOrDefault(ReviewRating.GOOD)

    @TypeConverter
    fun fromStudyMode(value: StudyMode): String = value.name

    @TypeConverter
    fun toStudyMode(value: String): StudyMode =
        runCatching { StudyMode.valueOf(value) }.getOrDefault(StudyMode.NORMAL)
}

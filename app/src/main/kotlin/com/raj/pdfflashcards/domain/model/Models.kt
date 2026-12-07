package com.raj.pdfflashcards.domain.model

import kotlinx.serialization.Serializable

enum class ImportanceLevel(val level: Int, val label: String) {
    NORMAL(0, "Normal"),
    IMPORTANT(1, "Important"),
    VERY_IMPORTANT(2, "Very Important"),
    CRITICAL(3, "Critical");

    companion object {
        fun fromLevel(level: Int): ImportanceLevel =
            entries.firstOrNull { it.level == level } ?: NORMAL
    }
}

enum class CardType(val label: String) {
    PDF_PAGE("PDF Page"),
    EXTRACTED_IMAGE("Extracted Image"),
    IMPORTED_IMAGE("Imported Image"),
    CROPPED_IMAGE("Cropped Diagram")
}

enum class MemorizationStatus(val label: String) {
    NEW("New"),
    LEARNING("Learning"),
    REVIEW("Review"),
    DIFFICULT("Difficult"),
    OVERDUE("Overdue"),
    SUSPENDED("Suspended"),
    MATURE("Mature")
}

enum class ReviewRating(val label: String, val grade: Int) {
    AGAIN("Again", 1),
    HARD("Hard", 2),
    GOOD("Good", 3),
    EASY("Easy", 4)
}

enum class StudyMode(val label: String, val description: String) {
    NORMAL("Normal Study", "Balanced queue of overdue, due revisions, and new cards"),
    IMPORTANT_ONLY("Important Cards", "Important, Very Important, and Critical cards"),
    OVERDUE_ONLY("Overdue Cards", "Cards past their scheduled review date"),
    DIFFICULT_ONLY("Difficult Cards", "Frequently forgotten and high-difficulty cards"),
    IMAGE_REVISION("Image Revision", "Extracted, imported, and cropped image cards"),
    PDF_PAGE_REVISION("PDF Page Revision", "Full PDF page flashcards in page order"),
    FORMULA_REVISION("Formula Revision", "Cards marked or tagged as formulas"),
    CUSTOM_TAG_REVISION("Custom Tag Revision", "Filter study queue by a specific tag"),
    TARGET_DATE_REVISION("Target-Date Revision", "Cards prioritized by upcoming exam deadlines"),
    RANDOM_REVISION("Random Revision", "Shuffled active flashcards for rapid testing")
}

enum class SchedulerAlgorithm(val label: String) {
    FSRS("FSRS (Recommended)"),
    SM2("SM-2 (Classic)")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

enum class ColorThemePreset(val label: String) {
    VIBRANT_PURPLE("Vibrant Purple"),
    OCEAN_BLUE("Ocean Blue"),
    EMERALD_MINT("Emerald Mint"),
    SUNSET_CORAL("Sunset Coral")
}

enum class DeadlineStatus(val label: String) {
    ON_TRACK("ON TRACK"),
    FALLING_BEHIND("FALLING BEHIND"),
    AT_RISK("AT RISK"),
    COMPLETED("COMPLETED"),
    NO_DEADLINE("NO DEADLINE")
}

enum class DuplicateAction {
    SKIP,
    REPLACE,
    IMPORT_SEPARATE
}

@Serializable
data class ImportConfig(
    val pdfDisplayName: String,
    val deckName: String,
    val subject: String = "",
    val tags: List<String> = emptyList(),
    val importance: ImportanceLevel = ImportanceLevel.NORMAL,
    val targetDateEpochDay: Long? = null,
    val dailyNewLimit: Int? = null,
    val dailyMinutesTarget: Int? = null,
    val notificationEnabled: Boolean = true,
    val runOcrOnScannedPages: Boolean = true,
    val extractEmbeddedImages: Boolean = true,
    val existingDeckIdToAppend: Long? = null
)

enum class ImportPhase(val label: String) {
    PREPARING("Reading PDF"),
    DETECTING_PAGES("Detecting page count"),
    RENDERING_PAGES("Rendering pages & creating flashcards"),
    EXTRACTING_TEXT("Extracting selectable text"),
    EXTRACTING_IMAGES("Extracting embedded images"),
    RUNNING_OCR("Running offline OCR on scanned pages"),
    SAVING("Saving content to database"),
    DONE("Import complete"),
    CANCELLED("Cancelled"),
    FAILED("Failed")
}

data class ImportProgress(
    val phase: ImportPhase = ImportPhase.PREPARING,
    val fileName: String = "",
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val extractedImagesCount: Int = 0,
    val ocrPagesCount: Int = 0,
    val errorMessage: String? = null
) {
    val fraction: Float
        get() = if (totalPages <= 0) 0f else (currentPage.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
}

data class ImportResult(
    val deckId: Long,
    val deckName: String,
    val pdfPages: Int,
    val pageCardsCreated: Int,
    val imagesExtracted: Int,
    val imageCardsCreated: Int,
    val ocrPagesProcessed: Int,
    val totalCardsCreated: Int
)

data class DeckDeadlineReport(
    val deckId: Long,
    val deckName: String,
    val subject: String,
    val importance: ImportanceLevel,
    val targetDateEpochDay: Long?,
    val totalCards: Int,
    val memorizedAtLeastOnce: Int,
    val matureCards: Int,
    val remainingFirstReviews: Int,
    val dueRevisionCards: Int,
    val overdueCards: Int,
    val daysRemaining: Long?,
    val requiredNewCardsPerDay: Int,
    val requiredTotalPerDay: Int,
    val status: DeadlineStatus,
    val warningMessage: String? = null
)

data class TodayTargetSummary(
    val newCardsPlanned: Int,
    val revisionCardsPlanned: Int,
    val overdueCardsCount: Int,
    val importantDueCount: Int,
    val totalPlanned: Int,
    val completedToday: Int,
    val remainingToday: Int,
    val completionPercent: Float,
    val estimatedRemainingMinutes: Int,
    val capacityCards: Int,
    val isOverCapacity: Boolean
)

data class PriorityCounts(
    val overdue: Int,
    val important: Int,
    val approachingDeadline: Int,
    val difficult: Int,
    val dueToday: Int,
    val newToday: Int
)

data class StudySessionStats(
    val cardsReviewed: Int,
    val newCards: Int,
    val remembered: Int,
    val hard: Int,
    val forgotten: Int,
    val extraRepetitions: Int,
    val durationMs: Long,
    val accuracyPercent: Float,
    val nextDueDescription: String,
    val dailyTargetPercent: Float
)

data class StorageStats(
    val pdfBytes: Long,
    val thumbnailBytes: Long,
    val extractedImageBytes: Long,
    val cacheBytes: Long
) {
    val totalBytes: Long get() = pdfBytes + thumbnailBytes + extractedImageBytes + cacheBytes
}

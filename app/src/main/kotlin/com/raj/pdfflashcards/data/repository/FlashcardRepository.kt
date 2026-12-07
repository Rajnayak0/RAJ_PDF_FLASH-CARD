package com.raj.pdfflashcards.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DailyPlanEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.FlashcardWithTags
import com.raj.pdfflashcards.data.local.entity.ImageAssetEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.data.local.entity.StudySessionEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.model.StorageStats
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

data class UndoSnapshot(
    val previousCard: FlashcardEntity,
    val reviewId: Long,
    val sessionId: Long?
)

data class StreakInfo(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalStudyDays: Int,
    val activityByEpochDay: Map<Long, Int>
)

class FlashcardRepository(
    private val context: Context,
    val db: AppDatabase
) {
    val isActivelyStudying = AtomicBoolean(false)

    val allDecks: Flow<List<DeckEntity>> = db.deckDao().observeAllDecks()
    val activeDecks: Flow<List<DeckEntity>> = db.deckDao().observeActiveDecks()
    val allDocuments: Flow<List<PdfDocumentEntity>> = db.pdfDocumentDao().observeAllDocuments()
    val allFlashcards: Flow<List<FlashcardEntity>> = db.flashcardDao().observeAllFlashcards()
    val allFlashcardsWithTags: Flow<List<FlashcardWithTags>> = db.flashcardDao().observeAllFlashcardsWithTags()
    val allTags: Flow<List<TagEntity>> = db.tagDao().observeAllTags()
    val allCrossRefs: Flow<List<FlashcardTagCrossRef>> = db.tagDao().observeAllCrossRefs()
    val allReviews: Flow<List<ReviewHistoryEntity>> = db.reviewDao().observeAllReviews()
    val allSessions: Flow<List<StudySessionEntity>> = db.studySessionDao().observeAllSessions()
    val allAchievements: Flow<List<AchievementEntity>> = db.achievementDao().observeAllAchievements()
    val formulaCards: Flow<List<FlashcardEntity>> = db.flashcardDao().observeFormulaCards()
    val bookmarkedCards: Flow<List<FlashcardEntity>> = db.flashcardDao().observeBookmarkedCards()

    suspend fun startStudySession(deckId: Long?, mode: StudyMode): Long {
        isActivelyStudying.set(true)
        return db.studySessionDao().insertSession(
            StudySessionEntity(
                deckId = deckId,
                studyMode = mode,
                startTimeMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun finishStudySession(
        sessionId: Long,
        cardsViewed: Int,
        cardsReviewed: Int,
        remembered: Int,
        hard: Int,
        forgotten: Int,
        extraReps: Int,
        newCompleted: Int,
        revCompleted: Int
    ): StudySessionEntity? {
        isActivelyStudying.set(false)
        val existing = db.studySessionDao().getById(sessionId) ?: return null
        val end = System.currentTimeMillis()
        val updated = existing.copy(
            endTimeMs = end,
            durationMs = (end - existing.startTimeMs).coerceAtLeast(1000L),
            cardsViewed = cardsViewed,
            cardsReviewed = cardsReviewed,
            rememberedCount = remembered,
            hardCount = hard,
            forgottenCount = forgotten,
            extraRepsCount = extraReps,
            newCardsCompleted = newCompleted,
            revisionCardsCompleted = revCompleted
        )
        db.studySessionDao().updateSession(updated)
        refreshAchievements()
        return updated
    }

    suspend fun submitReview(
        card: FlashcardEntity,
        rating: ReviewRating,
        algorithm: SchedulerAlgorithm,
        sessionId: Long?,
        responseTimeMs: Long,
        wasExtraRep: Boolean
    ): Pair<FlashcardEntity, UndoSnapshot> {
        val now = System.currentTimeMillis()
        val scheduled = SpacedRepetitionEngine.scheduleReview(card, rating, algorithm, now)
        val finalCard = if (wasExtraRep && scheduled.extraRepetitionsRemaining > 0) {
            scheduled.copy(extraRepetitionsRemaining = scheduled.extraRepetitionsRemaining - 1)
        } else {
            scheduled
        }

        val reviewId = db.withTransaction {
            db.flashcardDao().updateCard(finalCard)
            val revId = db.reviewDao().insertReview(
                ReviewHistoryEntity(
                    flashcardId = card.id,
                    sessionId = sessionId,
                    rating = rating,
                    reviewedAt = now,
                    intervalBeforeDays = card.intervalDays,
                    intervalAfterDays = finalCard.intervalDays,
                    responseTimeMs = responseTimeMs,
                    wasExtraRep = wasExtraRep
                )
            )
            revId
        }
        refreshAchievements()
        return finalCard to UndoSnapshot(previousCard = card, reviewId = reviewId, sessionId = sessionId)
    }

    suspend fun undoReview(snapshot: UndoSnapshot): FlashcardEntity {
        db.withTransaction {
            db.flashcardDao().updateCard(snapshot.previousCard)
            db.reviewDao().deleteReviewById(snapshot.reviewId)
        }
        return snapshot.previousCard
    }

    suspend fun setExtraRepetitions(cardId: Long, extraCount: Int): FlashcardEntity? {
        val card = db.flashcardDao().getCardById(cardId) ?: return null
        val updated = card.copy(extraRepetitionsRemaining = extraCount.coerceAtLeast(0))
        db.flashcardDao().updateCard(updated)
        return updated
    }

    suspend fun updateCardDetails(
        card: FlashcardEntity,
        importance: ImportanceLevel = card.importance,
        notes: String = card.personalNotes,
        targetDateEpochDay: Long? = card.targetDateEpochDay,
        isSuspended: Boolean = card.isSuspended,
        isBookmarked: Boolean = card.isBookmarked,
        isFormula: Boolean = card.isFormula,
        ocrReportedIncorrect: Boolean = card.ocrReportedIncorrect
    ): FlashcardEntity {
        val status = if (isSuspended) {
            MemorizationStatus.SUSPENDED
        } else {
            SpacedRepetitionEngine.computeStatus(card.copy(isSuspended = false))
        }
        val updated = card.copy(
            importance = importance,
            personalNotes = notes,
            targetDateEpochDay = targetDateEpochDay,
            isSuspended = isSuspended,
            isBookmarked = isBookmarked,
            isFormula = isFormula,
            ocrReportedIncorrect = ocrReportedIncorrect,
            memorizationStatus = status
        )
        db.flashcardDao().updateCard(updated)
        return updated
    }

    suspend fun createOrAttachTag(cardId: Long, tagName: String, colorHex: Long = 0xFF7657F6) {
        val clean = tagName.trim()
        if (clean.isBlank()) return
        db.withTransaction {
            val existing = db.tagDao().getByName(clean)
            val tagId = existing?.id ?: db.tagDao().insertTag(TagEntity(name = clean, colorHex = colorHex))
            if (tagId > 0) {
                db.tagDao().attachTagToCard(FlashcardTagCrossRef(cardId, tagId))
            }
        }
    }

    suspend fun detachTag(cardId: Long, tagId: Long) {
        db.tagDao().detachTagFromCard(cardId, tagId)
    }

    suspend fun updateDeck(deck: DeckEntity) {
        db.deckDao().updateDeck(deck.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCardsFromDeck(cardIds: List<Long>) = withContext(Dispatchers.IO) {
        if (cardIds.isEmpty()) return@withContext
        val cards = cardIds.mapNotNull { db.flashcardDao().getCardById(it) }
        db.withTransaction {
            cardIds.chunked(500).forEach { chunk ->
                db.flashcardDao().deleteCardsByIds(chunk)
            }
        }
        cards.forEach { card ->
            runCatching {
                val f = File(card.imageFilePath)
                if (f.exists()) f.delete()
            }
        }
    }

    suspend fun deleteDeckWithFiles(deckId: Long) = withContext(Dispatchers.IO) {
        val docs = db.pdfDocumentDao().getDocumentsForDeck(deckId)
        val cards = db.flashcardDao().getCardsForDeck(deckId)
        db.deckDao().deleteDeckById(deckId)
        docs.forEach { doc ->
            runCatching { File(doc.filePath).delete() }
        }
        cards.forEach { card ->
            runCatching {
                val f = File(card.imageFilePath)
                if (f.exists()) f.delete()
            }
        }
    }

    suspend fun postponeCardToday(cardId: Long) {
        val today = SpacedRepetitionEngine.epochDay()
        val plan = db.dailyPlanDao().getPlan(today) ?: DailyPlanEntity(dateEpochDay = today)
        val existing = plan.postponedCardIdsCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
        existing.add(cardId.toString())
        db.dailyPlanDao().upsertPlan(
            plan.copy(
                postponedCardIdsCsv = existing.joinToString(","),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun computeStreaks(): StreakInfo = withContext(Dispatchers.Default) {
        val reviews = db.reviewDao().getAllReviewsAscending()
        val zone = ZoneId.systemDefault()
        val activityMap = mutableMapOf<Long, Int>()
        for (rev in reviews) {
            val day = Instant.ofEpochMilli(rev.reviewedAt).atZone(zone).toLocalDate().toEpochDay()
            activityMap[day] = (activityMap[day] ?: 0) + 1
        }
        if (activityMap.isEmpty()) {
            return@withContext StreakInfo(0, 0, 0, emptyMap())
        }
        val sortedDays = activityMap.keys.sorted()
        var longest = 1
        var run = 1
        for (i in 1 until sortedDays.size) {
            if (sortedDays[i] == sortedDays[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }
        val today = LocalDate.now(zone).toEpochDay()
        var current = 0
        var cursor = if (activityMap.containsKey(today)) today else today - 1L
        while (activityMap.containsKey(cursor)) {
            current++
            cursor--
        }
        StreakInfo(
            currentStreak = current,
            longestStreak = longest,
            totalStudyDays = activityMap.size,
            activityByEpochDay = activityMap
        )
    }

    suspend fun refreshAchievements() {
        val achievements = db.achievementDao().getAllAchievements()
        val docsCount = db.pdfDocumentDao().getDocumentsForDeck(0).size // quick check via reviews below
        val totalReviews = db.reviewDao().getTotalReviewCount()
        val totalMinutes = (db.studySessionDao().getTotalStudyMillis() / 60_000L).toInt()
        val streaks = computeStreaks()
        val decks = db.deckDao().getActiveDecks()
        val allCards = db.flashcardDao().getAllActiveCards()
        val completedTargetDeck = decks.any { d ->
            d.targetDateEpochDay != null &&
                allCards.filter { it.deckId == d.id }.let { dc ->
                    dc.isNotEmpty() && dc.all { it.firstStudiedAt != null || it.reviewCount > 0 }
                }
        }

        val now = System.currentTimeMillis()
        for (ach in achievements) {
            val progress = when (ach.achievementKey) {
                "first_pdf" -> if (ach.unlockedAt != null || allCards.any { it.sourceDocumentId != null }) 1 else 0
                "reviews_100" -> totalReviews
                "reviews_500" -> totalReviews
                "streak_7" -> streaks.longestStreak
                "target_completed" -> if (completedTargetDeck) 1 else 0
                "minutes_1000" -> totalMinutes
                else -> ach.currentValue
            }
            val shouldUnlock = ach.unlockedAt == null && progress >= ach.targetValue
            if (progress != ach.currentValue || shouldUnlock) {
                db.achievementDao().update(
                    ach.copy(
                        currentValue = progress.coerceAtMost(ach.targetValue),
                        unlockedAt = if (shouldUnlock) now else ach.unlockedAt
                    )
                )
            }
        }
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        StorageStats(
            pdfBytes = dirSize(File(context.filesDir, "pdfs")),
            thumbnailBytes = dirSize(File(context.filesDir, "thumbnails")),
            extractedImageBytes = dirSize(File(context.filesDir, "extracted_images")),
            cacheBytes = dirSize(context.cacheDir)
        )
    }

    suspend fun clearRenderCache() = withContext(Dispatchers.IO) {
        com.raj.pdfflashcards.data.pdf.PdfPageRenderCache.clear()
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}

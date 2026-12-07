package com.raj.pdfflashcards.domain.scheduler

import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.domain.model.DeadlineStatus
import com.raj.pdfflashcards.domain.model.DeckDeadlineReport
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.PriorityCounts
import com.raj.pdfflashcards.domain.model.TodayTargetSummary
import kotlin.math.ceil
import kotlin.math.max

object DeadlinePlanner {

    fun calculateDeckDeadlineReport(
        deck: DeckEntity,
        cards: List<FlashcardEntity>,
        dailyCapacityCards: Int,
        nowMs: Long = System.currentTimeMillis()
    ): DeckDeadlineReport {
        val activeCards = cards.filter { !it.isSuspended }
        val total = activeCards.size
        val memorizedAtLeastOnce = activeCards.count { it.firstStudiedAt != null || it.reviewCount > 0 }
        val matureCards = activeCards.count {
            SpacedRepetitionEngine.computeStatus(it, nowMs) == MemorizationStatus.MATURE
        }
        val remainingFirst = total - memorizedAtLeastOnce
        val todayStart = SpacedRepetitionEngine.startOfDayMillis(nowMs)
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(nowMs)
        val todayEpochDay = SpacedRepetitionEngine.epochDay(nowMs)

        val overdue = activeCards.count { it.nextReviewAt in 1 until todayStart }
        val dueRevisions = activeCards.count { it.nextReviewAt in todayStart..todayEnd }

        val targetDay = deck.targetDateEpochDay
        val daysRemaining = targetDay?.let { it - todayEpochDay }
        val deckCapacity = deck.dailyNewLimit ?: dailyCapacityCards

        if (total > 0 && remainingFirst == 0 && dueRevisions == 0 && overdue == 0) {
            return DeckDeadlineReport(
                deckId = deck.id,
                deckName = deck.name,
                subject = deck.subject,
                importance = deck.importance,
                targetDateEpochDay = targetDay,
                totalCards = total,
                memorizedAtLeastOnce = memorizedAtLeastOnce,
                matureCards = matureCards,
                remainingFirstReviews = 0,
                dueRevisionCards = 0,
                overdueCards = 0,
                daysRemaining = daysRemaining,
                requiredNewCardsPerDay = 0,
                requiredTotalPerDay = 0,
                status = DeadlineStatus.COMPLETED
            )
        }

        if (targetDay == null) {
            val defaultNew = minOf(remainingFirst, deckCapacity)
            return DeckDeadlineReport(
                deckId = deck.id,
                deckName = deck.name,
                subject = deck.subject,
                importance = deck.importance,
                targetDateEpochDay = null,
                totalCards = total,
                memorizedAtLeastOnce = memorizedAtLeastOnce,
                matureCards = matureCards,
                remainingFirstReviews = remainingFirst,
                dueRevisionCards = dueRevisions,
                overdueCards = overdue,
                daysRemaining = null,
                requiredNewCardsPerDay = defaultNew,
                requiredTotalPerDay = defaultNew + dueRevisions + overdue,
                status = if (overdue > 10) DeadlineStatus.FALLING_BEHIND else DeadlineStatus.NO_DEADLINE
            )
        }

        val effectiveDays = max(1L, daysRemaining ?: 1L)
        val baseRequiredNew = if (remainingFirst == 0) 0 else ceil(remainingFirst.toDouble() / effectiveDays).toInt()
        // Include 10% safety buffer when > 3 days left so learner doesn't fall behind
        val bufferedNew = if (remainingFirst > 0 && effectiveDays > 3) {
            max(baseRequiredNew, ceil(remainingFirst * 1.10 / effectiveDays).toInt())
        } else {
            baseRequiredNew
        }
        val requiredTotal = bufferedNew + dueRevisions + overdue

        val (status, warning) = when {
            (daysRemaining ?: 0L) < 0 && remainingFirst > 0 -> {
                DeadlineStatus.AT_RISK to
                    "Target date passed with $remainingFirst new cards unstudied. Update target date."
            }
            (daysRemaining ?: 0L) == 0L && remainingFirst > deckCapacity -> {
                DeadlineStatus.AT_RISK to
                    "$remainingFirst new cards remain today — exceeds daily capacity ($deckCapacity)."
            }
            bufferedNew > deckCapacity || requiredTotal > dailyCapacityCards -> {
                DeadlineStatus.AT_RISK to
                    "Needs $bufferedNew new + ${dueRevisions + overdue} rev/day ($requiredTotal total), exceeding capacity ($dailyCapacityCards)."
            }
            overdue > 5 -> {
                DeadlineStatus.FALLING_BEHIND to
                    "$overdue overdue cards need catch-up to stay on track."
            }
            else -> DeadlineStatus.ON_TRACK to null
        }

        return DeckDeadlineReport(
            deckId = deck.id,
            deckName = deck.name,
            subject = deck.subject,
            importance = deck.importance,
            targetDateEpochDay = targetDay,
            totalCards = total,
            memorizedAtLeastOnce = memorizedAtLeastOnce,
            matureCards = matureCards,
            remainingFirstReviews = remainingFirst,
            dueRevisionCards = dueRevisions,
            overdueCards = overdue,
            daysRemaining = daysRemaining,
            requiredNewCardsPerDay = bufferedNew,
            requiredTotalPerDay = requiredTotal,
            status = status,
            warningMessage = warning
        )
    }

    fun calculateTodayTarget(
        decks: List<DeckEntity>,
        cards: List<FlashcardEntity>,
        todayReviews: List<ReviewHistoryEntity>,
        dailyNewLimit: Int,
        dailyReviewLimit: Int,
        dailyCapacityMinutes: Int,
        postponedCardIds: Set<Long> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): TodayTargetSummary {
        val activeDeckIds = decks.filter { !it.isArchived }.map { it.id }.toSet()
        val activeCards = cards.filter { !it.isSuspended && it.deckId in activeDeckIds && it.id !in postponedCardIds }
        val decksById = decks.associateBy { it.id }

        val todayStart = SpacedRepetitionEngine.startOfDayMillis(nowMs)
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(nowMs)

        val overdueCount = activeCards.count { it.nextReviewAt in 1 until todayStart }
        val dueTodayRevisions = activeCards.count { it.nextReviewAt in todayStart..todayEnd }
        val totalRevisionsNeeded = minOf(dailyReviewLimit, overdueCount + dueTodayRevisions)

        // Sum deadline-driven new card requirements across decks, falling back to dailyNewLimit
        var deadlineNewNeeded = 0
        val cardsByDeck = activeCards.groupBy { it.deckId }
        for (deck in decks.filter { !it.isArchived }) {
            val deckCards = cardsByDeck[deck.id].orEmpty()
            val unstudied = deckCards.count { it.firstStudiedAt == null && it.reviewCount == 0 }
            if (unstudied == 0) continue
            val report = calculateDeckDeadlineReport(deck, deckCards, dailyNewLimit, nowMs)
            deadlineNewNeeded += if (deck.targetDateEpochDay != null) {
                report.requiredNewCardsPerDay
            } else {
                minOf(unstudied, deck.dailyNewLimit ?: dailyNewLimit)
            }
        }
        val totalUnstudied = activeCards.count { it.firstStudiedAt == null && it.reviewCount == 0 }
        val plannedNew = if (totalUnstudied == 0) 0 else minOf(totalUnstudied, max(deadlineNewNeeded, minOf(dailyNewLimit, totalUnstudied)))

        val importantDue = activeCards.count {
            it.importance.level >= ImportanceLevel.IMPORTANT.level &&
                (it.nextReviewAt <= todayEnd || it.reviewCount == 0)
        }

        // Count unique cards completed today from actual review history
        val completedUniqueCardIdsToday = todayReviews
            .filter { it.reviewedAt >= todayStart }
            .map { it.flashcardId }
            .distinct()
            .size

        val totalRemaining = plannedNew + totalRevisionsNeeded
        val totalPlanned = totalRemaining + completedUniqueCardIdsToday
        val completionPct = if (totalPlanned <= 0) {
            if (activeCards.isEmpty()) 0f else 100f
        } else {
            ((completedUniqueCardIdsToday.toFloat() / totalPlanned.toFloat()) * 100f).coerceIn(0f, 100f)
        }

        // Estimate ~35 seconds per card
        val estMinutes = if (totalRemaining == 0) 0 else max(1, ceil(totalRemaining * 0.6).toInt())
        val totalCapacity = dailyNewLimit + dailyReviewLimit

        return TodayTargetSummary(
            newCardsPlanned = plannedNew,
            revisionCardsPlanned = dueTodayRevisions,
            overdueCardsCount = overdueCount,
            importantDueCount = importantDue,
            totalPlanned = totalPlanned,
            completedToday = completedUniqueCardIdsToday,
            remainingToday = totalRemaining,
            completionPercent = completionPct,
            estimatedRemainingMinutes = estMinutes,
            capacityCards = totalCapacity,
            isOverCapacity = totalRemaining > totalCapacity || estMinutes > dailyCapacityMinutes
        )
    }

    fun calculatePriorityCounts(
        decks: List<DeckEntity>,
        cards: List<FlashcardEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): PriorityCounts {
        val activeDeckIds = decks.filter { !it.isArchived }.map { it.id }.toSet()
        val decksById = decks.associateBy { it.id }
        val active = cards.filter { !it.isSuspended && it.deckId in activeDeckIds }

        val todayStart = SpacedRepetitionEngine.startOfDayMillis(nowMs)
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(nowMs)
        val todayEpochDay = SpacedRepetitionEngine.epochDay(nowMs)

        val overdue = active.count { it.nextReviewAt in 1 until todayStart }
        val important = active.count { it.importance.level >= ImportanceLevel.IMPORTANT.level }
        val approachingDeadline = active.count { card ->
            val target = card.targetDateEpochDay ?: decksById[card.deckId]?.targetDateEpochDay
            target != null && (target - todayEpochDay) <= 7 && card.reviewCount == 0
        }
        val difficult = active.count {
            SpacedRepetitionEngine.computeStatus(it, nowMs) == MemorizationStatus.DIFFICULT ||
                it.forgottenCount >= 2 ||
                it.difficulty >= 7.0
        }
        val dueToday = active.count { it.nextReviewAt in todayStart..todayEnd }
        val newToday = active.count { it.firstStudiedAt == null && it.reviewCount == 0 }

        return PriorityCounts(
            overdue = overdue,
            important = important,
            approachingDeadline = approachingDeadline,
            difficult = difficult,
            dueToday = dueToday,
            newToday = newToday
        )
    }

    fun buildDailyStudyQueue(
        decks: List<DeckEntity>,
        cards: List<FlashcardEntity>,
        dailyNewLimit: Int,
        dailyReviewLimit: Int,
        postponedCardIds: Set<Long> = emptySet(),
        deckFilterId: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<FlashcardEntity> {
        val activeDeckIds = decks.filter { !it.isArchived }.map { it.id }.toSet()
        val decksById = decks.associateBy { it.id }
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(nowMs)

        val eligible = cards.filter { card ->
            !card.isSuspended &&
                card.deckId in activeDeckIds &&
                card.id !in postponedCardIds &&
                (deckFilterId == null || card.deckId == deckFilterId)
        }

        val dueAndOverdue = SpacedRepetitionEngine.sortByPriority(
            eligible.filter { it.reviewCount > 0 && it.nextReviewAt in 1..todayEnd },
            decksById,
            nowMs
        ).take(dailyReviewLimit)

        val newCards = SpacedRepetitionEngine.sortByPriority(
            eligible.filter { it.firstStudiedAt == null && it.reviewCount == 0 },
            decksById,
            nowMs
        ).take(dailyNewLimit)

        return dueAndOverdue + newCards
    }
}

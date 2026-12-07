package com.raj.pdfflashcards

import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.domain.model.DeadlineStatus
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.scheduler.DeadlinePlanner
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerAndPlannerTest {

    private val nowMs = 1_780_000_000_000L

    private fun makeCard(
        id: Long,
        deckId: Long = 1L,
        page: Int = id.toInt(),
        importance: ImportanceLevel = ImportanceLevel.NORMAL
    ) = FlashcardEntity(
        id = id,
        deckId = deckId,
        sourceDocumentName = "Test.pdf",
        sourcePageNumber = page,
        imageFilePath = "/tmp/p$page.jpg",
        importance = importance
    )

    @Test
    fun testTargetDatePlanner100CardsIn10Days() {
        val todayEpoch = SpacedRepetitionEngine.epochDay(nowMs)
        val deck = DeckEntity(id = 1L, name = "GATE Math", targetDateEpochDay = todayEpoch + 10)
        val cards = (1..100).map { makeCard(it.toLong()) }

        val report = DeadlinePlanner.calculateDeckDeadlineReport(
            deck = deck,
            cards = cards,
            dailyCapacityCards = 20,
            nowMs = nowMs
        )

        assertEquals(100, report.totalCards)
        assertEquals(0, report.memorizedAtLeastOnce)
        assertEquals(100, report.remainingFirstReviews)
        assertEquals(10L, report.daysRemaining)
        assertTrue(report.requiredNewCardsPerDay in 10..12)
        assertEquals(DeadlineStatus.ON_TRACK, report.status)
    }

    @Test
    fun testUnrealisticDeadlineShowsAtRiskWarning() {
        val todayEpoch = SpacedRepetitionEngine.epochDay(nowMs)
        val deck = DeckEntity(id = 1L, name = "Huge PDF", targetDateEpochDay = todayEpoch + 2)
        val cards = (1..200).map { makeCard(it.toLong()) }

        val report = DeadlinePlanner.calculateDeckDeadlineReport(
            deck = deck,
            cards = cards,
            dailyCapacityCards = 25,
            nowMs = nowMs
        )

        assertEquals(DeadlineStatus.AT_RISK, report.status)
        assertTrue(report.requiredNewCardsPerDay >= 100)
        assertNotNull(report.warningMessage)
    }

    @Test
    fun testSpacedRepetitionAgainThenGoodFsrsAndSm2() {
        listOf(SchedulerAlgorithm.FSRS, SchedulerAlgorithm.SM2).forEach { alg ->
            val card = makeCard(1L)
            val afterAgain = SpacedRepetitionEngine.scheduleReview(card, ReviewRating.AGAIN, alg, nowMs)

            assertEquals(1, afterAgain.reviewCount)
            assertEquals(1, afterAgain.forgottenCount)
            assertEquals(0, afterAgain.consecutiveSuccess)
            assertTrue(afterAgain.nextReviewAt > nowMs)
            assertTrue(afterAgain.intervalDays < 1.0) // Same-day relearning

            val laterMs = nowMs + 15 * 60_000L
            val afterGood = SpacedRepetitionEngine.scheduleReview(afterAgain, ReviewRating.GOOD, alg, laterMs)
            assertEquals(2, afterGood.reviewCount)
            assertEquals(1, afterGood.consecutiveSuccess)
            assertTrue(afterGood.intervalDays >= 1.0)

            val afterHard = SpacedRepetitionEngine.scheduleReview(card, ReviewRating.HARD, alg, nowMs)
            val firstGood = SpacedRepetitionEngine.scheduleReview(card, ReviewRating.GOOD, alg, nowMs)
            val firstEasy = SpacedRepetitionEngine.scheduleReview(card, ReviewRating.EASY, alg, nowMs)

            assertTrue(afterHard.intervalDays < firstGood.intervalDays)
            assertTrue(firstGood.intervalDays < firstEasy.intervalDays)
        }
    }

    @Test
    fun testPrioritySortingOrder() {
        val todayStart = SpacedRepetitionEngine.startOfDayMillis(nowMs)
        val deck = DeckEntity(id = 1L, name = "Test Deck")
        val decksMap = mapOf(1L to deck)

        val newCard = makeCard(1L, page = 1)
        val criticalCard = makeCard(2L, page = 2, importance = ImportanceLevel.CRITICAL)
        val overdueCard = makeCard(3L, page = 3).copy(
            reviewCount = 2,
            firstStudiedAt = todayStart - 5 * 86_400_000L,
            nextReviewAt = todayStart - 86_400_000L,
            memorizationStatus = MemorizationStatus.OVERDUE
        )

        val sorted = SpacedRepetitionEngine.sortByPriority(
            listOf(newCard, criticalCard, overdueCard),
            decksMap,
            nowMs
        )

        assertEquals(3L, sorted[0].id) // Overdue first
        assertEquals(2L, sorted[1].id) // Critical second
        assertEquals(1L, sorted[2].id) // New third
    }
}

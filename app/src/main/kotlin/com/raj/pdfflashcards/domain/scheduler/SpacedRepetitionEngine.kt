package com.raj.pdfflashcards.domain.scheduler

import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

object SpacedRepetitionEngine {

    private const val DAY_MS = 86_400_000L
    private const val MINUTE_MS = 60_000L

    // FSRS-4.5 standard default parameters (17 weights)
    private val fsrsW = doubleArrayOf(
        0.4072, 1.1829, 3.1262, 15.4722, // w0..w3: initial stability for Again, Hard, Good, Easy
        7.2102, 0.5316, 1.0651, 0.0234,  // w4..w7: difficulty init & update
        1.616,  0.1544, 1.0824, 1.9813,  // w8..w11: recall stability & fail stability
        0.0953, 0.2975, 2.2042, 0.2407,  // w12..w15: fail factors & hard penalty
        2.9466                           // w16: easy bonus
    )

    private const val TARGET_RETENTION = 0.90

    fun scheduleReview(
        card: FlashcardEntity,
        rating: ReviewRating,
        algorithm: SchedulerAlgorithm,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardEntity {
        val updated = when (algorithm) {
            SchedulerAlgorithm.FSRS -> scheduleFsrs(card, rating, nowMs)
            SchedulerAlgorithm.SM2 -> scheduleSm2(card, rating, nowMs)
        }
        val status = computeStatus(updated, nowMs)
        return updated.copy(memorizationStatus = status)
    }

    private fun scheduleFsrs(
        card: FlashcardEntity,
        rating: ReviewRating,
        nowMs: Long
    ): FlashcardEntity {
        val isFirstReview = card.reviewCount == 0
        val grade = rating.grade // 1..4
        val elapsedDays = if (card.lastReviewedAt != null && card.lastReviewedAt > 0L) {
            max(0.0, (nowMs - card.lastReviewedAt).toDouble() / DAY_MS.toDouble())
        } else {
            0.0
        }

        val newDifficulty: Double
        val newStability: Double
        val intervalDays: Double
        val nextReviewAt: Long

        if (isFirstReview) {
            newDifficulty = clampD(fsrsW[4] - exp(fsrsW[5] * (grade - 1)) + 1.0)
            val initS = when (rating) {
                ReviewRating.AGAIN -> fsrsW[0]
                ReviewRating.HARD -> fsrsW[1]
                ReviewRating.GOOD -> fsrsW[2]
                ReviewRating.EASY -> fsrsW[3]
            }
            newStability = max(0.1, initS)
            when (rating) {
                ReviewRating.AGAIN -> {
                    intervalDays = 10.0 / 1440.0 // 10 minutes same-day relearning
                    nextReviewAt = nowMs + 10 * MINUTE_MS
                }
                ReviewRating.HARD -> {
                    intervalDays = 0.5 // 12 hours
                    nextReviewAt = nowMs + 12 * 60 * MINUTE_MS
                }
                ReviewRating.GOOD -> {
                    intervalDays = max(1.0, min(3.0, newStability.roundToInt().toDouble()))
                    nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
                }
                ReviewRating.EASY -> {
                    intervalDays = max(4.0, newStability.roundToInt().toDouble().coerceAtMost(10.0))
                    nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
                }
            }
        } else {
            val prevD = card.difficulty.coerceIn(1.0, 10.0)
            val prevS = max(0.1, card.stability)
            val retrievability = (1.0 + elapsedDays / (9.0 * prevS)).pow(-1.0)

            val deltaD = -fsrsW[6] * (grade - 3)
            val meanRevertedD = fsrsW[7] * fsrsW[4] + (1.0 - fsrsW[7]) * (prevD + deltaD)
            newDifficulty = clampD(meanRevertedD)

            if (rating == ReviewRating.AGAIN) {
                val failS = fsrsW[11] *
                    newDifficulty.pow(-fsrsW[12]) *
                    ((prevS + 1.0).pow(fsrsW[13]) - 1.0) *
                    exp(fsrsW[14] * (1.0 - retrievability))
                newStability = max(0.1, min(prevS, failS))
                intervalDays = 10.0 / 1440.0
                nextReviewAt = nowMs + 10 * MINUTE_MS
            } else {
                val hardPenalty = if (rating == ReviewRating.HARD) fsrsW[15] else 1.0
                val easyBonus = if (rating == ReviewRating.EASY) fsrsW[16] else 1.0
                val gain = exp(fsrsW[8]) *
                    (11.0 - newDifficulty) *
                    prevS.pow(-fsrsW[9]) *
                    (exp(fsrsW[10] * (1.0 - retrievability)) - 1.0) *
                    hardPenalty *
                    easyBonus
                newStability = max(0.2, prevS * (1.0 + gain))

                // Optimal interval for 90% target retention: I = 9 * S * (1/R - 1) = S when R=0.9
                val rawInterval = 9.0 * newStability * (1.0 / TARGET_RETENTION - 1.0)
                val baseGood = max(1.0, card.intervalDays * 1.4).coerceAtLeast(rawInterval)
                intervalDays = when (rating) {
                    ReviewRating.HARD -> max(1.0, min(baseGood * 0.75, max(1.0, card.intervalDays * 1.2)))
                    ReviewRating.GOOD -> max(1.0, baseGood.roundToInt().toDouble())
                    ReviewRating.EASY -> max(baseGood + 1.0, (baseGood * 1.35).roundToInt().toDouble())
                    ReviewRating.AGAIN -> 10.0 / 1440.0
                }
                nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
            }
        }

        val isSuccess = rating != ReviewRating.AGAIN
        return card.copy(
            firstStudiedAt = card.firstStudiedAt ?: nowMs,
            lastReviewedAt = nowMs,
            nextReviewAt = nextReviewAt,
            reviewCount = card.reviewCount + 1,
            forgottenCount = card.forgottenCount + if (isSuccess) 0 else 1,
            successfulCount = card.successfulCount + if (isSuccess) 1 else 0,
            consecutiveSuccess = if (isSuccess) card.consecutiveSuccess + 1 else 0,
            difficulty = newDifficulty,
            stability = newStability,
            intervalDays = intervalDays
        )
    }

    private fun scheduleSm2(
        card: FlashcardEntity,
        rating: ReviewRating,
        nowMs: Long
    ): FlashcardEntity {
        val currentEase = if (card.reviewCount == 0) 2.5 else card.stability.coerceIn(1.3, 3.0)
        val q = when (rating) {
            ReviewRating.AGAIN -> 1
            ReviewRating.HARD -> 3
            ReviewRating.GOOD -> 4
            ReviewRating.EASY -> 5
        }
        val newEase = max(1.3, currentEase + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)))
        val prevInterval = max(0.0, card.intervalDays)
        val isSuccess = rating != ReviewRating.AGAIN
        val newConsecutive = if (isSuccess) card.consecutiveSuccess + 1 else 0

        val intervalDays: Double
        val nextReviewAt: Long

        when (rating) {
            ReviewRating.AGAIN -> {
                intervalDays = 10.0 / 1440.0
                nextReviewAt = nowMs + 10 * MINUTE_MS
            }
            ReviewRating.HARD -> {
                intervalDays = if (prevInterval < 1.0) 0.5 else max(1.0, (prevInterval * 1.2).roundToInt().toDouble())
                nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
            }
            ReviewRating.GOOD -> {
                intervalDays = when (newConsecutive) {
                    1 -> 1.0
                    2 -> 6.0
                    else -> max(1.0, (prevInterval * newEase).roundToInt().toDouble())
                }
                nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
            }
            ReviewRating.EASY -> {
                intervalDays = when (newConsecutive) {
                    1 -> 4.0
                    2 -> 9.0
                    else -> max(4.0, (prevInterval * newEase * 1.3).roundToInt().toDouble())
                }
                nextReviewAt = nowMs + (intervalDays * DAY_MS).toLong()
            }
        }

        val difficultyProxy = ((3.0 - newEase) / 1.7 * 9.0 + 1.0).coerceIn(1.0, 10.0)
        return card.copy(
            firstStudiedAt = card.firstStudiedAt ?: nowMs,
            lastReviewedAt = nowMs,
            nextReviewAt = nextReviewAt,
            reviewCount = card.reviewCount + 1,
            forgottenCount = card.forgottenCount + if (isSuccess) 0 else 1,
            successfulCount = card.successfulCount + if (isSuccess) 1 else 0,
            consecutiveSuccess = newConsecutive,
            difficulty = difficultyProxy,
            stability = newEase,
            intervalDays = intervalDays
        )
    }

    fun computeStatus(
        card: FlashcardEntity,
        nowMs: Long = System.currentTimeMillis()
    ): MemorizationStatus {
        if (card.isSuspended) return MemorizationStatus.SUSPENDED
        if (card.reviewCount == 0 && card.firstStudiedAt == null) return MemorizationStatus.NEW
        val todayStart = startOfDayMillis(nowMs)
        if (card.nextReviewAt in 1 until todayStart) return MemorizationStatus.OVERDUE
        if (card.forgottenCount >= 2 && card.consecutiveSuccess < 2) return MemorizationStatus.DIFFICULT
        if (card.intervalDays >= 21.0 && card.consecutiveSuccess >= 2) return MemorizationStatus.MATURE
        if (card.consecutiveSuccess >= 1 && card.intervalDays >= 1.0) return MemorizationStatus.REVIEW
        return MemorizationStatus.LEARNING
    }

    fun previewIntervals(
        card: FlashcardEntity,
        algorithm: SchedulerAlgorithm,
        nowMs: Long = System.currentTimeMillis()
    ): Map<ReviewRating, String> {
        return ReviewRating.entries.associateWith { rating ->
            val simulated = scheduleReview(card, rating, algorithm, nowMs)
            formatInterval(simulated.intervalDays)
        }
    }

    fun formatInterval(intervalDays: Double): String {
        val minutes = (intervalDays * 1440.0).roundToInt()
        return when {
            minutes < 60 -> "${max(1, minutes)}m"
            intervalDays < 1.0 -> "${max(1, (intervalDays * 24.0).roundToInt())}h"
            intervalDays < 30.0 -> "${max(1, intervalDays.roundToInt())}d"
            intervalDays < 365.0 -> "${(intervalDays / 30.0).roundToInt()}mo"
            else -> "${"%.1f".format(intervalDays / 365.0)}y"
        }
    }

    /**
     * Priority order:
     * 1. Overdue cards
     * 2. Critical importance cards
     * 3. Cards with target deadlines approaching (within 7 days)
     * 4. Frequently forgotten cards
     * 5. Difficult cards
     * 6. Cards due today
     * 7. New cards (in sourcePageNumber order)
     */
    fun priorityTier(
        card: FlashcardEntity,
        decksById: Map<Long, DeckEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val todayStart = startOfDayMillis(nowMs)
        val todayEnd = endOfDayMillis(nowMs)
        val todayEpochDay = epochDay(nowMs)
        val effectiveTarget = card.targetDateEpochDay ?: decksById[card.deckId]?.targetDateEpochDay

        if (card.nextReviewAt in 1 until todayStart) return 1 // Overdue
        if (card.importance == ImportanceLevel.CRITICAL && (card.nextReviewAt <= todayEnd || card.reviewCount == 0)) return 2
        if (effectiveTarget != null && (effectiveTarget - todayEpochDay) <= 7 && card.reviewCount == 0) return 3
        if (card.forgottenCount >= 2 && card.nextReviewAt <= todayEnd) return 4
        if (card.memorizationStatus == MemorizationStatus.DIFFICULT || card.difficulty >= 7.0) return 5
        if (card.nextReviewAt in todayStart..todayEnd) return 6
        return 7 // New or future
    }

    fun sortByPriority(
        cards: List<FlashcardEntity>,
        decksById: Map<Long, DeckEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<FlashcardEntity> {
        return cards.sortedWith(
            compareBy<FlashcardEntity>(
                { priorityTier(it, decksById, nowMs) },
                { -it.importance.level },
                { it.targetDateEpochDay ?: decksById[it.deckId]?.targetDateEpochDay ?: Long.MAX_VALUE },
                { it.sourcePageNumber },
                { it.id }
            )
        )
    }

    fun startOfDayMillis(nowMs: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return date.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun endOfDayMillis(nowMs: Long = System.currentTimeMillis()): Long {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
    }

    fun epochDay(nowMs: Long = System.currentTimeMillis()): Long {
        return Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }

    fun epochDayFromLocalDate(date: LocalDate): Long = date.toEpochDay()

    private fun clampD(d: Double): Double = d.coerceIn(1.0, 10.0)
}

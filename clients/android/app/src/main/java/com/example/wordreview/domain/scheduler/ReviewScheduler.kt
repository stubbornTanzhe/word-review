package com.example.wordreview.domain.scheduler

import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import com.example.wordreview.domain.model.ReviewRecord
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mirrors the server's `update_review` (see server/app.py) so the client can
 * predict the next due date for immediate UI feedback before the server
 * confirms. The server response remains authoritative; this is a client-side
 * shadow used only for optimistic display.
 */
@Singleton
class ReviewScheduler @Inject constructor() {

    fun applyRating(
        progress: ReviewProgress,
        rating: Rating,
        today: LocalDate,
        retryDone: Boolean = false,
    ): ReviewProgress {
        val currentStep = progress.step.coerceAtLeast(0)
        val nextStep: Int
        val nextStreak: Int
        val interval: Int
        val sameDayRetry: Boolean

        when (rating) {
            Rating.AGAIN -> {
                nextStep = 0
                nextStreak = 0
                interval = if (retryDone) 1 else 0
                sameDayRetry = !retryDone
            }
            Rating.HARD -> {
                nextStep = maxOf(1, minOf(currentStep, 1))
                nextStreak = 0
                interval = 1
                sameDayRetry = false
            }
            Rating.GOOD -> {
                nextStreak = progress.streak + 1
                nextStep = minOf(INTERVALS.size, maxOf(1, currentStep + 1))
                interval = intervalForStep(nextStep)
                sameDayRetry = false
            }
            Rating.EASY -> {
                nextStreak = progress.streak + 1
                nextStep = minOf(INTERVALS.size, maxOf(2, currentStep + 2))
                interval = intervalForStep(nextStep)
                sameDayRetry = false
            }
        }

        val nextDue = today.plusDays(interval.toLong())
        return progress.copy(
            box = nextStep,
            step = nextStep,
            streak = nextStreak,
            due = nextDue,
            lastReview = today,
            lastRating = rating,
            lastIntervalDays = interval,
            sameDayRetry = sameDayRetry,
            reviews = progress.reviews + ReviewRecord(
                time = today,
                rating = rating,
                retryDone = retryDone,
                intervalDays = interval,
                nextDue = nextDue,
            ),
        )
    }

    fun dueItems(
        items: List<ReviewItem>,
        today: LocalDate,
        limit: Int = 12,
    ): List<ReviewItem> = items
        .filter { it.progress.due <= today && !it.progress.archived }
        .sortedWith(
            compareBy(
                { it.progress.due },
                { strength(it.progress) },
                { it.no },
            )
        )
        .take(limit)

    private fun strength(progress: ReviewProgress): Int =
        progress.step * 10 + progress.streak

    private fun intervalForStep(step: Int): Int {
        if (step <= 0) return 0
        return INTERVALS[minOf(step - 1, INTERVALS.size - 1)]
    }

    companion object {
        val INTERVALS: List<Int> = listOf(1, 2, 4, 7, 15, 30, 60, 90)
    }
}

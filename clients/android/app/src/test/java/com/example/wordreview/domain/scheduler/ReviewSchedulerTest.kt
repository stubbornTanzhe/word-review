package com.example.wordreview.domain.scheduler

import com.example.wordreview.domain.model.Rating
import com.example.wordreview.domain.model.ReviewItem
import com.example.wordreview.domain.model.ReviewProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReviewSchedulerTest {
    private val scheduler = ReviewScheduler()
    private val today = LocalDate.of(2026, 6, 21)

    private fun freshProgress() = ReviewProgress(
        box = 0,
        step = 0,
        streak = 0,
        due = today,
        lastReview = null,
        lastRating = null,
        lastIntervalDays = 0,
        sameDayRetry = false,
        archived = false,
        reviews = emptyList(),
    )

    @Test
    fun good_fromStep0_advancesToStep1DueTomorrow() {
        val updated = scheduler.applyRating(freshProgress(), Rating.GOOD, today)
        assertEquals(1, updated.step)
        assertEquals(today.plusDays(1), updated.due)
        assertEquals(1, updated.streak)
        assertFalse(updated.sameDayRetry)
    }

    @Test
    fun easy_fromStep0_skipsToStep2DueIn2Days() {
        val updated = scheduler.applyRating(freshProgress(), Rating.EASY, today)
        assertEquals(2, updated.step)
        assertEquals(today.plusDays(2), updated.due)
    }

    @Test
    fun hard_movesToStep1DueTomorrow() {
        val updated = scheduler.applyRating(freshProgress().copy(step = 3), Rating.HARD, today)
        assertEquals(1, updated.step)
        assertEquals(today.plusDays(1), updated.due)
        assertEquals(0, updated.streak)
    }

    @Test
    fun again_withoutRetry_staysDueToday() {
        val updated = scheduler.applyRating(freshProgress(), Rating.AGAIN, today, retryDone = false)
        assertEquals(0, updated.step)
        assertEquals(today, updated.due)
        assertTrue(updated.sameDayRetry)
    }

    @Test
    fun again_withRetry_postponesToTomorrow() {
        val updated = scheduler.applyRating(freshProgress(), Rating.AGAIN, today, retryDone = true)
        assertEquals(0, updated.step)
        assertEquals(today.plusDays(1), updated.due)
        assertFalse(updated.sameDayRetry)
    }

    @Test
    fun good_clampsAtMaxStep() {
        val maxed = freshProgress().copy(step = 8)
        val updated = scheduler.applyRating(maxed, Rating.GOOD, today)
        assertEquals(8, updated.step)
        assertEquals(today.plusDays(90), updated.due)
    }

    @Test
    fun applyRating_appendsReviewRecord() {
        val updated = scheduler.applyRating(freshProgress(), Rating.GOOD, today)
        assertEquals(1, updated.reviews.size)
        val record = updated.reviews.first()
        assertEquals(Rating.GOOD, record.rating)
        assertEquals(1, record.intervalDays)
        assertEquals(today.plusDays(1), record.nextDue)
    }

    @Test
    fun dueItems_filtersAndSortsByDueDate() {
        val itemA = item("a", due = today.minusDays(1), no = 2)
        val itemB = item("b", due = today, no = 1)
        val itemC = item("c", due = today.plusDays(1), no = 3)
        val result = scheduler.dueItems(listOf(itemC, itemB, itemA), today)
        assertEquals(listOf("a", "b"), result.map { it.id })
    }

    @Test
    fun dueItems_excludesArchived() {
        val archived = item("x", due = today).copy(
            progress = item("x", due = today).progress.copy(archived = true),
        )
        val result = scheduler.dueItems(listOf(archived), today)
        assertTrue(result.isEmpty())
    }

    @Test
    fun dueItems_respectsLimit() {
        val items = (1..20).map { item("id$it", due = today, no = it) }
        val result = scheduler.dueItems(items, today, limit = 5)
        assertEquals(5, result.size)
    }

    private fun item(id: String, due: LocalDate, no: Int = 0): ReviewItem = ReviewItem(
        id = id,
        no = no,
        word = id,
        normalizedWord = id,
        question = "",
        storyAnswer = "",
        sceneHint = "",
        episode = "",
        speaker = "",
        page = null,
        sentence = "",
        scriptPdf = "",
        imagePath = null,
        sourceVocabPdf = "",
        needsReview = false,
        confidence = "",
        manual = false,
        userEdited = false,
        guide = emptyList(),
        contextLines = emptyList(),
        progress = freshProgress().copy(due = due),
    )
}

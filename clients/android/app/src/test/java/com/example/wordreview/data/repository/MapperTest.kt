package com.example.wordreview.data.repository

import com.example.wordreview.data.model.ItemDto
import com.example.wordreview.data.model.ItemProgressDto
import com.example.wordreview.data.model.SessionResponseDto
import com.example.wordreview.data.model.StateResponseDto
import com.example.wordreview.data.model.StatsDto
import com.example.wordreview.domain.model.Rating
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MapperTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun mapsMinimalItemDtoToDomain() {
        val dto = ItemDto(
            id = "abc",
            no = 1,
            word = "rainbow",
            confidence = "checked",
        )
        val domain = dto.toDomain()
        assertEquals("abc", domain.id)
        assertEquals("rainbow", domain.word)
        assertEquals("rainbow", domain.normalizedWord)
        assertEquals(Rating.GOOD, domain.progress.lastRating)
    }

    @Test
    fun progressDto_preservesAllFields() {
        val dto = ItemProgressDto(
            box = 2,
            step = 2,
            streak = 3,
            due = "2026-07-01",
            lastReview = "2026-06-21T10:00:00",
            lastRating = "good",
            lastIntervalDays = 4,
            sameDayRetry = false,
            reviews = emptyList(),
        )
        val domain = dto.toDomain()
        assertEquals(2, domain.box)
        assertEquals(LocalDate.of(2026, 7, 1), domain.due)
        assertEquals(LocalDate.of(2026, 6, 21), domain.lastReview)
        assertEquals(Rating.GOOD, domain.lastRating)
        assertEquals(4, domain.lastIntervalDays)
    }

    @Test
    fun stateResponse_roundTripsThroughMapper() {
        val raw = """
            {
              "today": "2026-06-21",
              "stats": {
                "total": 120, "due": 12, "new": 100, "learned": 5,
                "shaky": 2, "needs_review": 1, "sources": {"items": 120},
                "generated_at": "2026-06-21T14:07:42"
              },
              "items": [
                {
                  "id": "abc123",
                  "no": 1,
                  "word": "rainbow",
                  "normalized_word": "rainbow",
                  "question": "What is a rainbow?",
                  "story_answer": "彩虹",
                  "scene_hint": "A rainbow appears.",
                  "needs_review": false,
                  "confidence": "checked",
                  "source_vocab_pdf": "vocab.pdf",
                  "episode": "p2 The Rainbow",
                  "speaker": "Peppa",
                  "page": 3,
                  "sentence": "A rainbow!",
                  "script_pdf": "p2(full permission).pdf",
                  "image_path": "data/page_images/abc.png",
                  "progress": {
                    "box": 0, "step": 0, "streak": 0,
                    "due": "2026-06-21", "last_review": null,
                    "last_rating": null, "last_interval_days": 0,
                    "same_day_retry": false, "reviews": []
                  }
                }
              ]
            }
        """.trimIndent()
        val dto = json.decodeFromString(StateResponseDto.serializer(), raw)
        val domain = dto.toDomain()

        assertEquals(LocalDate.of(2026, 6, 21), domain.today)
        assertEquals(120, domain.stats.total)
        assertEquals(1, domain.items.size)
        val item = domain.items.first()
        assertEquals("rainbow", item.word)
        assertEquals("彩虹", item.storyAnswer)
        assertNull(item.progress.lastRating)
        assertFalse(item.progress.sameDayRetry)
    }

    @Test
    fun sessionResponse_includesLimitAndRemaining() {
        val raw = """
            {
              "today": "2026-06-21",
              "limit": 12,
              "items": [],
              "stats": {"total": 0, "due": 0, "new": 0, "learned": 0, "shaky": 0, "needs_review": 0},
              "remaining_due": 5,
              "next_due": "2026-06-22"
            }
        """.trimIndent()
        val dto = json.decodeFromString(SessionResponseDto.serializer(), raw)
        val domain = dto.toDomain()
        assertEquals(12, domain.limit)
        assertEquals(5, domain.remainingDue)
        assertEquals(LocalDate.of(2026, 6, 22), domain.nextDue)
        assertTrue(domain.items.isEmpty())
    }

    @Test
    fun confidenceString_isPreservedAsText() {
        val dto = ItemDto(id = "x", no = 1, word = "w", confidence = "needs_check")
        assertEquals("needs_check", dto.toDomain().confidence)
    }
}

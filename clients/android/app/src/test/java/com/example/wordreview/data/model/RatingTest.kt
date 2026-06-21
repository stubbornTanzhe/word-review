package com.example.wordreview.data.model

import com.example.wordreview.domain.model.Rating
import org.junit.Assert.assertEquals
import org.junit.Test

class RatingTest {
    @Test
    fun fromWire_acceptsKnownNames() {
        assertEquals(Rating.AGAIN, Rating.fromWire("again"))
        assertEquals(Rating.HARD, Rating.fromWire("hard"))
        assertEquals(Rating.GOOD, Rating.fromWire("good"))
        assertEquals(Rating.EASY, Rating.fromWire("easy"))
    }

    @Test
    fun fromWire_isCaseInsensitive() {
        assertEquals(Rating.AGAIN, Rating.fromWire("AGAIN"))
        assertEquals(Rating.GOOD, Rating.fromWire("Good"))
    }

    @Test
    fun fromWire_defaultsToGoodForUnknown() {
        assertEquals(Rating.GOOD, Rating.fromWire("unknown"))
        assertEquals(Rating.GOOD, Rating.fromWire(null))
    }

    @Test
    fun wireNames_areStable() {
        assertEquals("again", Rating.AGAIN.wireName)
        assertEquals("hard", Rating.HARD.wireName)
        assertEquals("good", Rating.GOOD.wireName)
        assertEquals("easy", Rating.EASY.wireName)
    }
}
